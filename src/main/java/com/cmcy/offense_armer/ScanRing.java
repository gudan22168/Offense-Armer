package com.cmcy.offense_armer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Two half collars, each with an independent light bank. Local -Z faces the door. */
final class ScanRing {
    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID,"block/"+name));
    }
    private static final ModelResourceLocation HATCH=model("induction_hatch");
    private static final ModelResourceLocation[] ARC={model("scanner_wave"),model("scanner_wave_hub"),
            model("scanner_neural"),model("scanner_neural_hub")};

    static void register(ModelEvent.RegisterAdditional e) {
        e.register(HATCH);
        for (var arc:ARC) e.register(arc);
    }

    private static void draw(BlockRenderDispatcher blocks,PoseStack pose,MultiBufferSource buffers,
                             ModelResourceLocation id,int light,RenderType sheet) {
        var model=Minecraft.getInstance().getModelManager().getModel(id);
        blocks.getModelRenderer().renderModel(pose.last(),buffers.getBuffer(sheet),null,model,1,1,1,light,OverlayTexture.NO_OVERLAY);
    }

    static void door(BlockRenderDispatcher blocks,PoseStack pose,MultiBufferSource buffers,int light) {
        draw(blocks,pose,buffers,HATCH,light,Sheets.translucentCullBlockSheet());
    }

    static void render(BlockRenderDispatcher blocks,CryoTank tank,PoseStack pose,MultiBufferSource buffers,float partial,int light) {
        var state=tank.development;
        long tick=tank.getLevel().getGameTime();
        float t=(tick%240)+partial;
        float deploy=Mth.clamp(((tick-state.deployed)+partial)/25,0,1);
        deploy=deploy*deploy*(3-2*deploy);
        boolean scanning=state.started>=0;
        float scan=scanning ? Mth.clamp(((tick-state.started)+partial)/PodDevelopment.DURATION,0,1) : 0;
        float phase=scan*Mth.TWO_PI*2;
        float idle=2.34f+.045f*Mth.sin(t*Mth.TWO_PI/80);
        float y=scanning ? 1.32f+1.02f*Mth.cos(phase) : idle;
        float radius=1.14f+.035f*Mth.sin(t*Mth.TWO_PI/60);
        pose.pushPose();
        pose.translate(0,Mth.lerp(deploy,2.96f,y)-.17f,0);
        pose.mulPose(Axis.YP.rotationDegrees(65*(1-deploy)+ (scanning ? 10*Mth.sin(phase) : 3*Mth.sin(t*Mth.TWO_PI/120))));
        float scale=.55f+.45f*deploy;
        pose.scale(scale,scale,scale);
        for (int i=0;i<16;i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees((i+.5f)*22.5f));
            pose.translate(-.5,-.5,-radius-.5);
            // Positive local X is on the left when the viewer faces the chamber.
            var id=ARC[(i>=8 ? 0 : 2)+(i%4==1 || i%4==2 ? 1 : 0)];
            int pulse=scanning && Math.floorMod(i-(int)(scan*48),8)<2 ? LightTexture.FULL_BRIGHT : light;
            draw(blocks,pose,buffers,id,pulse,Sheets.cutoutBlockSheet());
            pose.popPose();
        }
        pose.popPose();
    }
}
