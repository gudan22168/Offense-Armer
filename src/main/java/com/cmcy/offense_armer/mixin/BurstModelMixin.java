package com.cmcy.offense_armer.mixin;

import com.cmcy.offense_armer.BurstPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class BurstModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void offenseArmer$streamline(LivingEntity entity, float swing, float amount, float age,
                                         float yaw, float pitch, CallbackInfo ci) {
        // 第一人称渲染单手时原版传入 age = 0。
        if (age == 0 || !(entity instanceof AbstractClientPlayer player)) return;
        float blend = BurstPose.blend(player, Mth.clamp(age - player.tickCount, 0f, 1f));
        if (blend <= 0) return;
        var model = (PlayerModel<?>)(Object)this;
        model.head.xRot = Mth.lerp(blend, model.head.xRot, -0.98f + Mth.clamp(pitch, -45, 45) * 0.008f);
        model.hat.copyFrom(model.head);
        if (!player.isUsingItem() && !player.swinging) {
            model.leftArm.xRot = Mth.lerp(blend, model.leftArm.xRot, 0.18f);
            model.rightArm.xRot = Mth.lerp(blend, model.rightArm.xRot, 0.18f);
            model.leftArm.zRot = Mth.lerp(blend, model.leftArm.zRot, -0.24f);
            model.rightArm.zRot = Mth.lerp(blend, model.rightArm.zRot, 0.24f);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightSleeve.copyFrom(model.rightArm);
        }
        model.leftLeg.xRot = Mth.lerp(blend, model.leftLeg.xRot, 0.055f);
        model.rightLeg.xRot = Mth.lerp(blend, model.rightLeg.xRot, -0.055f);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }
}
