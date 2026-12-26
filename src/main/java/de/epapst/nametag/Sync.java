package de.epapst.nametag;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Kleiner MQTT-Client: tauscht Styles ueber einen oeffentlichen Broker aus,
 * dadurch braucht der Minecraft-Server nichts installiert zu haben.
 */
public final class Sync implements Runnable {
    private static final String PREFIX = "epnametag/v1/";

    private final String host;
    private final int port;
    private final boolean tls;
    private final UUID self;
    private final Supplier<String> ownStyle;
    private final BiConsumer<UUID, String> received;
    private volatile Set<UUID> wanted = Set.of();
    private volatile boolean running = true;
    private final Thread thread;

    public Sync(String host, int port, boolean tls, UUID self, Supplier<String> ownStyle,
            BiConsumer<UUID, String> received) {
        this.host = host;
        this.port = port;
        this.tls = tls;
        this.self = self;
        this.ownStyle = ownStyle;
        this.received = received;
        thread = new Thread(this, "epnametag-sync");
        thread.setDaemon(true);
        thread.start();
    }

    public void setPlayers(Set<UUID> players) {
        wanted = Set.copyOf(players);
    }

    public void stop() {
        running = false;
    }

    @Override
    public void run() {
        long wait = 2000;
        while (running) {
            try (Socket socket = open()) {
                session(socket);
                wait = 2000;
            } catch (IOException | RuntimeException e) {
                System.err.println("[EP Nametag] Sync-Verbindung: " + e);
                for (long slept = 0; slept < wait && running; slept += 200) {
                    try {
                        Thread.sleep(200);
                    } catch (InterruptedException interrupted) {
                        return;
                    }
                }
                wait = Math.min(wait * 2, 60_000);
            }
        }
    }

    private Socket open() throws IOException {
        Socket plain = new Socket();
        plain.connect(new InetSocketAddress(host, port), 8000);
        plain.setSoTimeout(8000);
        if (!tls) return plain;
        SSLSocket secure = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                .createSocket(plain, host, port, true);
        SSLParameters parameters = secure.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        secure.setSSLParameters(parameters);
        secure.startHandshake();
        return secure;
    }

    private void session(Socket socket) throws IOException {
        DataInputStream in = new DataInputStream(socket.getInputStream());
        OutputStream out = socket.getOutputStream();

        ByteArrayOutputStream connect = new ByteArrayOutputStream();
        string(connect, "MQTT");
        connect.write(4);    // Version 3.1.1
        connect.write(2);    // saubere Sitzung
        connect.write(0);
        connect.write(60);   // Keep-Alive 60 s
        string(connect, "epn" + UUID.randomUUID().toString().replace("-", "").substring(0, 18));
        send(out, 0x10, connect.toByteArray());
        int type = in.readUnsignedByte();
        byte[] ack = body(in);
        if (type != 0x20 || ack.length < 2 || ack[1] != 0) throw new IOException("Broker lehnt ab");

        Set<UUID> subscribed = new HashSet<>();
        String published = null;
        long lastPing = System.currentTimeMillis();
        long lastReply = lastPing;
        int packetId = 1;
        while (running) {
            String mine = ownStyle.get();
            if (!mine.equals(published)) {
                ByteArrayOutputStream publish = new ByteArrayOutputStream();
                string(publish, PREFIX + self);
                publish.write(mine.getBytes(StandardCharsets.UTF_8));
                send(out, 0x31, publish.toByteArray()); // retained
                published = mine;
            }
            for (UUID id : wanted) {
                if (!id.equals(self) && subscribed.add(id)) {
                    ByteArrayOutputStream subscribe = new ByteArrayOutputStream();
                    packetId = packetId % 65535 + 1;
                    subscribe.write(packetId >> 8);
                    subscribe.write(packetId & 255);
                    string(subscribe, PREFIX + id);
                    subscribe.write(0);
                    send(out, 0x82, subscribe.toByteArray());
                }
            }
            long time = System.currentTimeMillis();
            if (time - lastPing > 25_000) {
                send(out, 0xC0, new byte[0]);
                lastPing = time;
            }
            if (time - lastReply > 80_000) throw new IOException("Broker antwortet nicht");

            int header;
            socket.setSoTimeout(500);
            try {
                header = in.read();
            } catch (SocketTimeoutException idle) {
                continue;
            }
            if (header < 0) throw new IOException("Verbindung geschlossen");
            socket.setSoTimeout(8000);
            byte[] data = body(in);
            lastReply = System.currentTimeMillis();
            if ((header & 0xF0) == 0x30 && data.length >= 2) {
                int topicLength = (data[0] & 255) << 8 | (data[1] & 255);
                if (2 + topicLength > data.length) continue;
                String topic = new String(data, 2, topicLength, StandardCharsets.UTF_8);
                String payload = new String(data, 2 + topicLength, data.length - 2 - topicLength, StandardCharsets.UTF_8);
                if (topic.startsWith(PREFIX)) {
                    try {
                        received.accept(UUID.fromString(topic.substring(PREFIX.length())), payload);
                    } catch (IllegalArgumentException ignored) {
                        // fremde Daten im Topic
                    }
                }
            }
        }
        send(out, 0xE0, new byte[0]);
    }

    private static void string(ByteArrayOutputStream out, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        out.write(bytes.length >> 8);
        out.write(bytes.length & 255);
        out.writeBytes(bytes);
    }

    private static void send(OutputStream out, int header, byte[] body) throws IOException {
        ByteArrayOutputStream packet = new ByteArrayOutputStream();
        packet.write(header);
        int length = body.length;
        do {
            int digit = length % 128;
            length /= 128;
            packet.write(length > 0 ? digit | 128 : digit);
        } while (length > 0);
        packet.write(body);
        out.write(packet.toByteArray());
        out.flush();
    }

    private static byte[] body(DataInputStream in) throws IOException {
        int length = 0;
        for (int shift = 0; shift < 28; shift += 7) {
            int digit = in.readUnsignedByte();
            length |= (digit & 127) << shift;
            if ((digit & 128) == 0) {
                if (length > 65536) throw new IOException("Paket zu gross");
                byte[] data = new byte[length];
                in.readFully(data);
                return data;
            }
        }
        throw new IOException("Ungueltiges Paket");
    }
}
