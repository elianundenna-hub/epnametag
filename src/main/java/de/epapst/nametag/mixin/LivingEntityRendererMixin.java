package de.epapst.nametag.mixin;

import de.epapst.nametag.Styles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zeigt den eigenen Nametag in der F5-Ansicht. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void epnametag$own(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = Minecraft.getInstance();
        if (Styles.config.showOwnTag && entity == client.player && !entity.isInvisible()
                && !client.options.getCameraType().isFirstPerson() && client.gui.screen() == null) {
            cir.setReturnValue(true);
        }
    }
}
