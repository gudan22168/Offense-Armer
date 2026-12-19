package com.cmcy.offense_armer.mixin;

import com.cmcy.offense_armer.BurstPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class BurstRendererMixin {
    // 在原版身体朝向变换之后，绕躯干中心前倾。模型、持物与装甲层使用同一矩阵。
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("RETURN"))
    private void offenseArmer$glide(AbstractClientPlayer player, PoseStack pose, float age, float yaw,
                                    float partial, float scale, CallbackInfo ci) {
        float scan=com.cmcy.offense_armer.LabSeat.scanPose(player,partial);
        if (scan>0) {
            pose.translate(0,.91f,0);
            pose.mulPose(Axis.XP.rotationDegrees(6*scan));
            pose.translate(0,-.91f,0);
            return;
        }
        float blend = BurstPose.blend(player, partial);
        if (blend <= 0) return;
        float tilt = 78 + Mth.clamp(player.getViewXRot(partial), -35, 35) * 0.55f;
        pose.translate(0, 0.9f, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-tilt * blend));
        pose.translate(0, -0.9f, 0);
    }
}
