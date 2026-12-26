package de.epapst.nametag.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.epapst.nametag.GlyphEffects;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Jeder Text im Spiel laeuft hier Buchstabe fuer Buchstabe durch. */
@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public abstract class FontMixin {
    @ModifyVariable(
            method = "accept(ILnet/minecraft/network/chat/Style;Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;)Z",
            at = @At("HEAD"), argsOnly = true)
    private BakedGlyph epnametag$effects(BakedGlyph glyph, @Local(argsOnly = true) Style style) {
        return GlyphEffects.wrap(glyph, style);
    }
}
