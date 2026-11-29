package me.visoxd.customhandmodel.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.visoxd.customhandmodel.config.ConfigManager;
import me.visoxd.customhandmodel.config.HandModelConfig;
import me.visoxd.customhandmodel.render.HandTransformHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow
    protected abstract void applyItemArmTransform(PoseStack poseStack, HumanoidArm arm, float equipProgress);

    @Shadow
    protected abstract void applyItemArmAttackTransform(PoseStack poseStack, HumanoidArm arm, float attackProgress);

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void customhandmodel$preSubmitArmWithItem(
            PlayerRenderState playerRenderState,
            FirstPersonHandsAndItemsRenderState handsRenderState,
            float tickDelta,
            float pitch,
            InteractionHand hand,
            float swingProgress,
            ItemStack heldItem,
            float equipProgress,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            CallbackInfo ci
    ) {
        HandModelConfig config = ConfigManager.get();
        if (config.animations.blockHitting && hand == InteractionHand.MAIN_HAND && heldItem.is(ItemTags.SWORDS)) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.keyUse.isDown() && mc.player != null) {
                ci.cancel();
                poseStack.pushPose();
                HandTransformHelper.applyTransforms(poseStack, config.offhand.affectItem, false);
                HumanoidArm arm = mc.player.getMainArm();
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                this.applyItemArmTransform(poseStack, arm, equipProgress);
                poseStack.translate((float) side * -0.14142136f, 0.08f, 0.14142136f);
                poseStack.rotateDegrees(Axis.XP, -102.25f);
                poseStack.rotateDegrees(Axis.YP, (float) side * 13.365f);
                poseStack.rotateDegrees(Axis.ZP, (float) side * 78.05f);
                handsRenderState.mainHandRenderState.submit(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
                return;
            }
        }

        poseStack.pushPose();
        boolean isOffhand = hand == InteractionHand.OFF_HAND;
        HandTransformHelper.applyTransforms(poseStack, config.offhand.affectItem, isOffhand);
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void customhandmodel$postSubmitArmWithItem(
            PlayerRenderState playerRenderState,
            FirstPersonHandsAndItemsRenderState handsRenderState,
            float tickDelta,
            float pitch,
            InteractionHand hand,
            float swingProgress,
            ItemStack heldItem,
            float equipProgress,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            CallbackInfo ci
    ) {
        poseStack.popPose();
    }

    @Inject(method = "renderPlayerArm", at = @At("HEAD"))
    private void customhandmodel$preRenderArm(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, float equipProgress, float swingProgress, HumanoidArm arm, PlayerRenderState playerRenderState, CallbackInfo ci) {
        poseStack.pushPose();
        boolean isOffhand = false;
        boolean hasItemInHand = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            isOffhand = arm != player.getMainArm();
            ItemStack handStack = isOffhand ? player.getOffhandItem() : player.getMainHandItem();
            hasItemInHand = !handStack.isEmpty();
        }

        HandModelConfig config = ConfigManager.get();
        boolean shouldApply = config.offhand.affectArm;
        if (config.position.onlyIfItem && !hasItemInHand) {
            shouldApply = false;
        }

        HandTransformHelper.applyTransforms(poseStack, shouldApply, isOffhand);
    }

    @Inject(method = "renderPlayerArm", at = @At("RETURN"))
    private void customhandmodel$postRenderArm(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, float equipProgress, float swingProgress, HumanoidArm arm, PlayerRenderState playerRenderState, CallbackInfo ci) {
        poseStack.popPose();
    }

    @Inject(method = "applyItemArmTransform", at = @At("HEAD"), cancellable = true)
    private void customhandmodel$onApplyEquipOffset(PoseStack poseStack, HumanoidArm humanoidArm, float f, CallbackInfo ci) {
        if (ConfigManager.get().offhand.cancelReEquip) {
            int i = humanoidArm == HumanoidArm.RIGHT ? 1 : -1;
            poseStack.translate((float) i * 0.56f, -0.52f, -0.72f);
            ci.cancel();
        }
    }

    @Inject(method = "applyEatTransform", at = @At(value = "INVOKE", target = "Ljava/lang/Math;pow(DD)D", shift = At.Shift.BEFORE), cancellable = true)
    private void customhandmodel$onDrink(PoseStack poseStack, float f, HumanoidArm humanoidArm, float g, int i, CallbackInfo ci) {
        if (ConfigManager.get().offhand.rotationlessDrink) {
            ci.cancel();
        }
    }

    @Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
    private void customhandmodel$overrideSwingDrift(float attackProgress, PoseStack poseStack, int handSide, HumanoidArm arm, CallbackInfo ci) {
        if (HandTransformHelper.applySwingDrift(poseStack, attackProgress, handSide)) {
            ci.cancel();
            this.applyItemArmAttackTransform(poseStack, arm, attackProgress);
        }
    }

    @Inject(method = "applyItemArmAttackTransform", at = @At("HEAD"), cancellable = true)
    private void customhandmodel$overrideSwingArc(PoseStack poseStack, HumanoidArm arm, float attackProgress, CallbackInfo ci) {
        if (HandTransformHelper.applySwingArc(poseStack, arm, attackProgress)) {
            ci.cancel();
        }
    }
}
