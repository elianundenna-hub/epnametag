package de.epapst.nametag;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Das Menue hinter /nametag. */
public final class NametagScreen extends Screen {
    private static final String[] PRESET_NAMES = {"Pink-Rot", "Lila", "Gold", "Ozean"};
    private static final int[][] PRESETS = {
        {0xFF55FF, 0xFF5555}, {0xAA44FF, 0xDD77FF}, {0xFFAA00, 0xFFFF88}, {0x2255FF, 0x55FFEE}
    };

    private String hint = "Maximal 3 Effekte";

    public NametagScreen() {
        super(Component.literal("Nametag Style"));
    }

    @Override
    protected void init() {
        NametagStyle style = Styles.own;
        int left = width / 2 - 154;
        Effect[] effects = Effect.values();
        for (int i = 0; i < effects.length; i++) {
            Effect effect = effects[i];
            addRenderableWidget(Button.builder(label(effect), button -> {
                if (style.toggle(effect)) hint = style.effects.size() + " von 3 Effekten";
                else hint = "Nur 3 gleichzeitig - erst einen abwählen!";
                button.setMessage(label(effect));
            }).bounds(left + (i % 4) * 78, 46 + (i / 4) * 22, 74, 20).build());
        }

        for (int i = 0; i < 3; i++) {
            int index = i;
            EditBox box = new EditBox(font, left + 64 + i * 82, 138, 74, 18, Component.literal("Farbe " + (i + 1)));
            box.setMaxLength(7);
            box.setValue(i < style.colors.size() ? String.format("#%06X", style.colors.get(i)) : "");
            box.setResponder(value -> setColor(index, value));
            addRenderableWidget(box);
        }

        for (int i = 0; i < PRESETS.length; i++) {
            int[] preset = PRESETS[i];
            addRenderableWidget(Button.builder(Component.literal(PRESET_NAMES[i]), button -> {
                style.colors.clear();
                for (int color : preset) style.colors.add(color);
                rebuildWidgets();
            }).bounds(left + i * 78, 162, 74, 20).build());
        }

        addRenderableWidget(Button.builder(onOff("Style", style.enabled), button -> {
            style.enabled = !style.enabled;
            button.setMessage(onOff("Style", style.enabled));
        }).bounds(left, 188, 100, 20).build());
        addRenderableWidget(Button.builder(onOff("Teilen", Styles.config.sync), button -> {
            Styles.config.sync = !Styles.config.sync;
            button.setMessage(onOff("Teilen", Styles.config.sync));
        }).bounds(left + 104, 188, 100, 20).build());
        addRenderableWidget(Button.builder(onOff("Tag in F5", Styles.config.showOwnTag), button -> {
            Styles.config.showOwnTag = !Styles.config.showOwnTag;
            button.setMessage(onOff("Tag in F5", Styles.config.showOwnTag));
        }).bounds(left + 208, 188, 100, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Fertig"), button -> onClose())
                .bounds(width / 2 - 60, 214, 120, 20).build());
    }

    private static Component label(Effect effect) {
        String name = effect.name().charAt(0) + effect.name().substring(1).toLowerCase(java.util.Locale.ROOT);
        return Component.literal(Styles.own.effects.contains(effect) ? "§a✔ " + name : name);
    }

    private static Component onOff(String name, boolean on) {
        return Component.literal(name + (on ? ": §aAn" : ": §cAus"));
    }

    private void setColor(int index, String value) {
        String hex = value.startsWith("#") ? value.substring(1) : value;
        var colors = Styles.own.colors;
        if (hex.isEmpty()) {
            if (index < colors.size() && colors.size() > 1) colors.remove(index);
        } else if (hex.matches("[0-9a-fA-F]{6}")) {
            int color = Integer.parseInt(hex, 16);
            if (index < colors.size()) colors.set(index, color);
            else colors.add(color);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        String name = minecraft.getGameProfile().name();
        Component preview = NameDecorator.player(Component.literal(name), Styles.ownId(), name);
        graphics.pose().pushMatrix();
        graphics.pose().translate(width / 2f - font.width(preview), 8f);
        graphics.pose().scale(2f, 2f);
        graphics.text(font, preview, 0, 0, 0xFFFFFFFF, true);
        graphics.pose().popMatrix();
        graphics.text(font, Component.literal(hint), width / 2 - font.width(hint) / 2, 33, 0xFFAAAAAA, true);
        graphics.text(font, Component.literal("Farben:"), width / 2 - 154, 143, 0xFFFFFFFF, true);
    }

    @Override
    public void removed() {
        Styles.save();
        super.removed();
    }
}
