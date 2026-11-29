package me.visoxd.customhandmodel.mixin;

import me.visoxd.customhandmodel.config.ConfigManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "getModifiedSwingDuration", at = @At("RETURN"), cancellable = true)
    private void customhandmodel$modifySwingDuration(SwingAnimation swingAnimation, CallbackInfoReturnable<Integer> cir) {
        if (!((Object) this instanceof LocalPlayer)) {
            return;
        }
        float speed = ConfigManager.get().animations.swingSpeed;
        boolean constant = ConfigManager.get().animations.constantSwingSpeed;
        if (speed == 1.0f && !constant) {
            return;
        }
        int originalDuration = cir.getReturnValue();
        int baseDuration = constant ? 6 : originalDuration;
        int customDuration = Math.max(1, Math.round((float) baseDuration / speed));
        cir.setReturnValue(customDuration);
    }
}
