package com.cmcy.offense_armer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

/** Fluid inside the glass. Dimensions use the same 1/16-block grid as the shell model. */
final class ChamberRenderer {
    private static final float LEFT=2.28f, RIGHT=13.72f, FRONT=.42f, BACK=11.4f, BASE=3.12f;
    private static final int SIDE=0x4b55dace, EDGE=0xb9b6fff1, SURFACE=0x8376f4de;

    static void render(CryoTank tank, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float amount=tank.chamberFill(partial);
        if (amount<=0 || tank.getLevel()==null) return;
        boolean serum=tank.developer();
        int tint=serum ? 0x55ff2037 : SIDE;
        int surface=serum ? 0xbdff4350 : SURFACE;
        int rim=serum ? 0xf5ff9e94 : EDGE;
        var fluid=IClientFluidTypeExtensions.of(CryoFluid.TYPE.get());
        var sprite=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(fluid.getStillTexture());
        var out=buffers.getBuffer(Sheets.translucentCullBlockSheet());
        float time=(tank.getLevel().getGameTime()%1200L+partial)+(tank.getBlockPos().asLong() & 255);
        float top=BASE+amount*34.2f;
        float wave=Mth.sin(time*(Mth.TWO_PI/60f))*Math.min(.105f,amount*2);
        float a=top+wave, b=top-wave;
        pose.pushPose();
        pose.translate(-.5,-.17,-.5);
        pose.scale(1f/16,1f/16,1f/16);
        var m=pose.last();
        // Four side walls face outward. The glass and the moving water never share a plane.
        wall(out,m,sprite,light,LEFT,FRONT,RIGHT,FRONT,BASE,a,b,0,-1,tint);
        wall(out,m,sprite,light,RIGHT,BACK,LEFT,BACK,BASE,b,a,0,1,tint);
        wall(out,m,sprite,light,LEFT,BACK,LEFT,FRONT,BASE,a,a,-1,0,tint);
        wall(out,m,sprite,light,RIGHT,FRONT,RIGHT,BACK,BASE,b,b,1,0,tint);
        // The subject sees the inside of the liquid through the front window as the level rises.
        if (serum) wall(out,m,sprite,light,RIGHT,FRONT,LEFT,FRONT,BASE,b,a,0,1,0x35ff3440);
        vertex(out,m,light,LEFT,a,FRONT,sprite.getU0(),sprite.getV0(),0,1,0,surface);
        vertex(out,m,light,LEFT,a,BACK,sprite.getU0(),sprite.getV1(),0,1,0,surface);
        vertex(out,m,light,RIGHT,b,BACK,sprite.getU1(),sprite.getV1(),0,1,0,surface);
        vertex(out,m,light,RIGHT,b,FRONT,sprite.getU1(),sprite.getV0(),0,1,0,surface);
        if (amount>.012f)
            wall(out,m,sprite,light,LEFT,FRONT-.05f,RIGHT,FRONT-.05f,top-.24f,a,b,0,-1,rim);
        // Keep the bubbles on either side so that the occupant's face stays readable.
        for (int i=0;i<9 && amount>.045f;i++) {
            float phase=Mth.frac(time/(40+10*(i%3)) + i*.379f);
            float y=BASE+.05f+phase*(top-BASE-.9f);
            float x=(i%2==0 ? 3.5f : 12.5f)+.55f*Mth.sin(phase*10+i*4);
            float r=.12f+.052f*(i%3);
            wall(out,m,sprite,light,x-r,FRONT-.10f,x+r,FRONT-.10f,y,y+2*r,y+2*r,0,-1,serum ? 0xdcffd6c1 : 0xacdeffff);
        }
        pose.popPose();
    }

    private static void wall(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite s, int light,
                             float x0,float z0,float x1,float z1,float lo,float y0,float y1,int nx,int nz,int color) {
        vertex(out,pose,light,x0,lo,z0,s.getU0(),s.getV1(),nx,0,nz,color);
        vertex(out,pose,light,x0,y0,z0,s.getU0(),s.getV0(),nx,0,nz,color);
        vertex(out,pose,light,x1,y1,z1,s.getU1(),s.getV0(),nx,0,nz,color);
        vertex(out,pose,light,x1,lo,z1,s.getU1(),s.getV1(),nx,0,nz,color);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, int light, float x,float y,float z,
                               float u,float v,int nx,int ny,int nz,int color) {
        out.addVertex(pose,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose,nx,ny,nz);
    }
}
