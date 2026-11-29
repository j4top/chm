package me.visoxd.customhandmodel.mixin;

import me.visoxd.customhandmodel.config.ConfigManager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerMixin {
    @Inject(method = "getItemSwapScale", at = @At("HEAD"), cancellable = true)
    private void customhandmodel$cancelReEquip(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (ConfigManager.get().offhand.cancelReEquip) {
            cir.setReturnValue(1.0f);
        }
    }
}
