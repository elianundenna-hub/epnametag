package de.epapst.nametag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Markiert Spielernamen in einem Text. Die Markierung steckt in der Schattenfarbe
 * (Alpha = 1, also unsichtbar): Slot, Buchstaben-Nummer, Namenslaenge.
 * Animiert wird erst beim Zeichnen (FontMixin), deshalb laeuft es auch im alten Chat weiter.
 */
public final class NameDecorator {
    private NameDecorator() {}

    private record Run(Style style, String text) {}

    public static Component player(Component text, UUID id, String name) {
        if (Styles.of(id) == null) return text;
        return mark(text, name, id);
    }

    public static Component chat(Component text) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return text;
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            text = player(text, info.getProfile().id(), info.getProfile().name());
        }
        return text;
    }

    private static Component mark(Component text, String name, UUID id) {
        List<Run> runs = new ArrayList<>();
        StringBuilder flat = new StringBuilder();
        text.visit((style, part) -> {
            runs.add(new Run(style, part));
            flat.append(part);
            return Optional.empty();
        }, Style.EMPTY);

        int[] letter = new int[flat.length()]; // 0 = kein Name, sonst Position + 1
        boolean found = false;
        for (int at = flat.indexOf(name); at >= 0 && !name.isEmpty(); at = flat.indexOf(name, at + 1)) {
            boolean startOk = at == 0 || !isNameChar(flat.charAt(at - 1))
                    || (at >= 2 && flat.charAt(at - 2) == '\u00a7');
            int end = at + name.length();
            if (startOk && (end == flat.length() || !isNameChar(flat.charAt(end)))) {
                for (int i = 0; i < name.length(); i++) letter[at + i] = i + 1;
                found = true;
            }
        }
        if (!found) return text;

        int slot = Styles.slot(id);
        MutableComponent out = Component.empty();
        int pos = 0;
        for (Run run : runs) {
            int plainStart = 0;
            for (int i = 0; i < run.text.length(); i++) {
                if (letter[pos + i] == 0) continue;
                if (i > plainStart) out.append(Component.literal(run.text.substring(plainStart, i)).setStyle(run.style));
                int marker = 0x01000000 | slot << 16 | (letter[pos + i] - 1) << 8 | name.length();
                out.append(Component.literal(run.text.substring(i, i + 1)).setStyle(run.style.withShadowColor(marker)));
                plainStart = i + 1;
            }
            if (plainStart < run.text.length()) {
                out.append(Component.literal(run.text.substring(plainStart)).setStyle(run.style));
            }
            pos += run.text.length();
        }
        return out;
    }

    private static boolean isNameChar(char c) {
        return c == '_' || (c < 128 && Character.isLetterOrDigit(c));
    }
}
