package com.cmcy.offense_armer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.phys.AABB;

final class HatchRenderer implements BlockEntityRenderer<CryoTank> {
    private final BlockRenderDispatcher blocks;
    HatchRenderer(BlockEntityRendererProvider.Context ctx) { blocks=ctx.getBlockRenderDispatcher(); }
    @Override public AABB getRenderBoundingBox(CryoTank t) { return new AABB(t.getBlockPos()).expandTowards(0,3,0).inflate(t.developer() ? 1 : 0,0,t.developer() ? 1 : 0); }
    @Override public void render(CryoTank t,float partial,PoseStack pose,MultiBufferSource buffer,int light,int overlay) {
        var state=t.getBlockState();
        if (!state.is(ModBlocks.POD.get())) return;
        float slide=t.previousSlide+(t.slide-t.previousSlide)*partial;
        slide=slide*slide*(3-2*slide);
        pose.pushPose();
        pose.translate(.5,.17,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-state.getValue(CryoPod.FACING).toYRot()));
        if (t.developer()) ScanRing.render(blocks,t,pose,buffer,partial,light);
        ChamberRenderer.render(t,partial,pose,buffer,light);
        // Two rigid panes ride in separate tracks. The lower pane catches the upper half way.
        for (int i=0;i<2;i++) {
            pose.pushPose();
            float height=i==0 ? slide*1.65f : 1.10f+Math.max(0,slide*1.65f-1.10f);
            // Both panes run outside the faceplate, even when stacked at the top.
            pose.translate(-.5,height,-.5-(i==0 ? 3.25 : 2.0)/16.0);
            pose.scale(1,1.10f,1);
            if (t.developer()) ScanRing.door(blocks,pose,buffer,light);
            else blocks.renderSingleBlock(ModBlocks.HATCH.get().defaultBlockState(),pose,buffer,light,overlay);
            pose.popPose();
        }
        pose.popPose();
    }
}
