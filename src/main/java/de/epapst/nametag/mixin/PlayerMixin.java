package de.epapst.nametag.mixin;

import de.epapst.nametag.NameDecorator;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Name ueber dem Kopf. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void epnametag$name(CallbackInfoReturnable<Component> cir) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) {
            cir.setReturnValue(NameDecorator.player(cir.getReturnValue(), self.getUUID(), self.getGameProfile().name()));
        }
    }
}
