package de.epapst.nametag;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/** Die Einstellungen eines Spielers. Wird als kurzer Text gespeichert und geteilt. */
public final class NametagStyle {
    public static final int MAX_EFFECTS = 3;

    public boolean enabled = true;
    public final EnumSet<Effect> effects = EnumSet.noneOf(Effect.class);
    public final List<Integer> colors = new ArrayList<>(List.of(0xFF55FF, 0xFF5555));

    /** @return false, wenn schon 3 Effekte aktiv sind */
    public boolean toggle(Effect effect) {
        if (effects.remove(effect)) return true;
        if (effects.size() >= MAX_EFFECTS) return false;
        effects.add(effect);
        return true;
    }

    public String encode() {
        StringBuilder out = new StringBuilder(enabled ? "1;" : "0;");
        for (int i = 0; i < colors.size(); i++) {
            if (i > 0) out.append(',');
            out.append(String.format("%06x", colors.get(i)));
        }
        out.append(';');
        boolean first = true;
        for (Effect e : effects) {
            if (!first) out.append(',');
            out.append(e.name().toLowerCase(Locale.ROOT));
            first = false;
        }
        return out.toString();
    }

    /** @return null bei ungueltigen Daten (kommt auch aus dem Netz, also streng pruefen) */
    public static NametagStyle decode(String text) {
        if (text == null || text.length() > 200) return null;
        String[] parts = text.split(";", -1);
        if (parts.length != 3) return null;
        NametagStyle style = new NametagStyle();
        style.enabled = parts[0].equals("1");
        style.colors.clear();
        for (String c : parts[1].split(",")) {
            if (!c.matches("[0-9a-fA-F]{6}") || style.colors.size() >= 3) return null;
            style.colors.add(Integer.parseInt(c, 16));
        }
        for (String name : parts[2].split(",")) {
            for (Effect e : Effect.values()) {
                if (e.name().equalsIgnoreCase(name) && style.effects.size() < MAX_EFFECTS) style.effects.add(e);
            }
        }
        return style;
    }
}
