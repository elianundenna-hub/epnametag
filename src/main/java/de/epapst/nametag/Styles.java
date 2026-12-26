package de.epapst.nametag;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Eigener Style (gespeichert) und die Styles anderer Spieler (nur im Speicher). */
public final class Styles {
    private Styles() {}

    public static final class Config {
        public String style = "";
        public boolean sync = true;
        public boolean showOwnTag = true;
        public String broker = "broker.emqx.io";
        public int port = 8883;
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("epnametag.json");
    public static Config config = new Config();
    public static NametagStyle own = new NametagStyle();
    public static final Map<UUID, NametagStyle> others = new ConcurrentHashMap<>();

    /** Jeder Spieler bekommt eine Nummer 0-255, die in der Text-Markierung steckt. */
    private static final List<UUID> slots = new ArrayList<>();

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Config loaded = new Gson().fromJson(Files.readString(FILE), Config.class);
                if (loaded != null) config = loaded;
                NametagStyle style = NametagStyle.decode(config.style);
                if (style != null) own = style;
            }
        } catch (IOException | RuntimeException e) {
            NametagMod.LOGGER.warn("Konnte Einstellungen nicht laden", e);
        }
    }

    public static void save() {
        config.style = own.encode();
        try {
            Files.writeString(FILE, new Gson().toJson(config));
        } catch (IOException e) {
            NametagMod.LOGGER.warn("Konnte Einstellungen nicht speichern", e);
        }
    }

    public static UUID ownId() {
        return Minecraft.getInstance().getGameProfile().id();
    }

    /** @return der aktive Style oder null, wenn der Spieler normal angezeigt werden soll */
    public static NametagStyle of(UUID id) {
        NametagStyle style = id.equals(ownId()) ? own : others.get(id);
        return style != null && style.enabled ? style : null;
    }

    public static synchronized int slot(UUID id) {
        int i = slots.indexOf(id);
        if (i >= 0) return i;
        if (slots.size() >= 256) slots.clear();
        slots.add(id);
        return slots.size() - 1;
    }

    public static synchronized UUID bySlot(int slot) {
        return slot < slots.size() ? slots.get(slot) : null;
    }
}
