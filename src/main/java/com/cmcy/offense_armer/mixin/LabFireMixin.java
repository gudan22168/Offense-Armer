package com.cmcy.offense_armer.mixin;

import com.cmcy.offense_armer.LabProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
abstract class LabFireMixin {
    // Vanilla fire replaces its neighbour directly, bypassing the block break event.
    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
    private void offenseArmer$protectRoom(Level level, BlockPos pos, int chance, RandomSource random,
                                         int age, Direction face, CallbackInfo ci) {
        if (LabProtection.locked(level,pos)) ci.cancel();
    }
}
