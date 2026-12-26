package de.epapst.nametag.mixin;

import de.epapst.nametag.NameDecorator;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tab-Liste. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void epnametag$name(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(NameDecorator.player(cir.getReturnValue(),
                info.getProfile().id(), info.getProfile().name()));
    }
}
