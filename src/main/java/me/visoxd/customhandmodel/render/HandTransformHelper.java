package me.visoxd.customhandmodel.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.visoxd.customhandmodel.config.ConfigManager;
import me.visoxd.customhandmodel.config.HandModelConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public final class HandTransformHelper {
    private static final float PI = (float) Math.PI;
    private static final float TWO_PI = (float) (Math.PI * 2);

    private HandTransformHelper() {}

    /**
     * Applies position, rotation, and scaling transforms to PoseStack.
     * Skips no-op matrix transformations for maximum render efficiency.
     */
    public static void applyTransforms(PoseStack poseStack, boolean enabled, boolean isOffhand) {
        if (!enabled) {
            return;
        }

        HandModelConfig config = ConfigManager.get();

        float x;
        float y;
        float z;
        float rx;
        float ry;
        float rz;
        float scale;

        if (isOffhand) {
            if (config.offhand.mirrorMainHand) {
                // Mirror main hand: flip X offset, keep Y and Z, mirror Y and Z rotation angles
                x = -(float) config.position.xOffset * 0.01f;
                y = (float) config.position.yOffset * 0.01f;
                z = (float) config.position.zOffset * 0.01f;
                rx = config.position.rotX;
                ry = -config.position.rotY;
                rz = -config.position.rotZ;
                scale = config.offhand.offScale;
            } else {
                // Independent offhand offsets and rotations
                x = (float) config.offhand.offX * 0.01f;
                y = (float) config.offhand.offY * 0.01f;
                z = (float) config.offhand.offZ * 0.01f;
                rx = config.offhand.offRotX;
                ry = config.offhand.offRotY;
                rz = config.offhand.offRotZ;
                scale = config.offhand.offScale;
            }
        } else {
            x = (float) config.position.xOffset * 0.01f;
            y = (float) config.position.yOffset * 0.01f;
            z = (float) config.position.zOffset * 0.01f;
            rx = config.position.rotX;
            ry = config.position.rotY;
            rz = config.position.rotZ;
            scale = config.position.scale;
        }

        if (x != 0.0f || y != 0.0f || z != 0.0f) {
            poseStack.translate(x, y, z);
        }

        if (rx != 0.0f) {
            poseStack.rotateDegrees(Axis.XP, rx);
        }
        if (ry != 0.0f) {
            poseStack.rotateDegrees(Axis.YP, ry);
        }
        if (rz != 0.0f) {
            poseStack.rotateDegrees(Axis.ZP, rz);
        }

        if (scale != 1.0f) {
            poseStack.scale(scale, scale, scale);
        }
    }

    /**
     * Applies custom swing drift displacement.
     * Returns true if custom drift was applied.
     */
    public static boolean applySwingDrift(PoseStack poseStack, float attackProgress, int handSide) {
        HandModelConfig config = ConfigManager.get();
        int driftX = config.animations.swingDriftX;
        int driftY = config.animations.swingDriftY;
        int driftZ = config.animations.swingDriftZ;

        if (driftX == 0 && driftY == 0 && driftZ == 0) {
            return false;
        }

        float sqrtAttack = Mth.sqrt(attackProgress);
        float dx = ((float) driftX * 0.01f) * Mth.sin(sqrtAttack * PI);
        float dy = ((float) driftY * 0.01f) * Mth.sin(sqrtAttack * TWO_PI);
        float dz = ((float) driftZ * 0.01f) * Mth.sin(attackProgress * PI);

        poseStack.translate((float) handSide * dx, dy, dz);
        return true;
    }

    /**
     * Applies custom swing arc rotation.
     * Returns true if custom arc was applied.
     */
    public static boolean applySwingArc(PoseStack poseStack, HumanoidArm arm, float attackProgress) {
        HandModelConfig config = ConfigManager.get();
        int arcX = config.animations.swingArcX;
        int arcY = config.animations.swingArcY;
        int arcZ = config.animations.swingArcZ;
        boolean counterRot = config.offhand.swingCounterRotation;

        if (arcX == 0 && arcY == 0 && arcZ == 0 && !counterRot) {
            return false;
        }

        int armSide = arm == HumanoidArm.RIGHT ? 1 : -1;
        float lateSwingCurve = Mth.sin(attackProgress * attackProgress * PI);
        float midSwingCurve = Mth.sin(Mth.sqrt(attackProgress) * PI);
        float preY = counterRot ? 45.0f : 0.0f;

        poseStack.rotateDegrees(Axis.YP, (float) armSide * (preY + lateSwingCurve * (float) arcY));
        poseStack.rotateDegrees(Axis.ZP, (float) armSide * midSwingCurve * (float) arcZ);
        poseStack.rotateDegrees(Axis.XP, midSwingCurve * (float) arcX);

        if (counterRot) {
            poseStack.rotateDegrees(Axis.YP, (float) armSide * -preY);
        }

        return true;
    }
}
