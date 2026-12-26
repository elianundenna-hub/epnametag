package de.epapst.nametag;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NametagMod implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("epnametag");

    private static volatile String ownEncoded = "";
    private Sync sync;
    private boolean openScreen;

    @Override
    public void onInitializeClient() {
        Styles.load();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(ClientCommands.literal("nametag").executes(context -> {
                    openScreen = true; // erst im naechsten Tick, sonst schliesst der Chat das Menue
                    return 1;
                })));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (openScreen) {
                openScreen = false;
                client.gui.setScreen(new NametagScreen());
            }
            var connection = client.getConnection();
            if (connection == null || !Styles.config.sync) {
                if (sync != null) {
                    sync.stop();
                    sync = null;
                    Styles.others.clear();
                }
                return;
            }
            ownEncoded = Styles.own.encode();
            if (sync == null) {
                sync = new Sync(Styles.config.broker, Styles.config.port, Styles.config.port != 1883,
                        Styles.ownId(), () -> ownEncoded, (id, text) -> {
                            NametagStyle style = NametagStyle.decode(text);
                            if (style == null) Styles.others.remove(id);
                            else Styles.others.put(id, style);
                        });
            }
            Set<UUID> players = new HashSet<>();
            for (PlayerInfo info : connection.getOnlinePlayers()) players.add(info.getProfile().id());
            sync.setPlayers(players);
        });
    }
}
