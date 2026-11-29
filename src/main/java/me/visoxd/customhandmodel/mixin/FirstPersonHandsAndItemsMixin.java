package me.visoxd.customhandmodel.mixin;

import me.visoxd.customhandmodel.config.ConfigManager;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FirstPersonHandsAndItems.class)
public abstract class FirstPersonHandsAndItemsMixin {
    @Redirect(method = "tick(Lnet/minecraft/client/player/LocalPlayer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
    private float customhandmodel$suppressSwingBobbing(LocalPlayer player, float partialTick) {
        if (ConfigManager.get().animations.suppressBobbing) {
            return 1.0f;
        }
        return player.getItemSwapScale(partialTick);
    }
}
