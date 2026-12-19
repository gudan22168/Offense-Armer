package com.cmcy.offense_armer;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** Client-only handbook. Its branches describe related topics, not hard progression gates. */
final class TerminalGuide {
    static final int STEP_X=82, STEP_Y=54, MAP_W=6*STEP_X, MAP_H=4*STEP_Y;
    private static final int PAPER=0xffede8d4, INK=0xff202923, MINT=0xffacdb9a;
    private static final int GOLD=0xffffbd5c, ICE=0xff8dd6ed, LIME=0xffb9da79;
    private record Entry(String key, ItemStack icon, String parent, int x, int y, int accent) {
        Entry(String key, ItemLike item, String parent, int column, double row, int accent) {
            this(key,new ItemStack(item),parent,41+column*STEP_X,23+(int)(row*STEP_Y),accent);
        }
        Component title() { return t("node."+key); }
        Component body() {
            return t("body."+key,ClientSetup.TOGGLE_ABILITY_KEY.getTranslatedKeyMessage(),
                    ClientSetup.BURST_KEY.getTranslatedKeyMessage());
        }
    }
    private final List<Entry> nodes=List.of(
            new Entry("start",ModItems.MEMORY_CARD.get(),null,0,1.5,GOLD),
            new Entry("armor",Items.IRON_CHESTPLATE,"start",1,0,LIME),
            new Entry("train",Items.EXPERIENCE_BOTTLE,"armor",2,0,LIME),
            new Entry("intercept",Items.SHIELD,"train",3,0,LIME),
            new Entry("cushion",Items.FEATHER,"intercept",4,0,LIME),
            new Entry("flight",Items.ELYTRA,"cushion",5,0,LIME),
            new Entry("lab",LabDecor.STRIPE.get(),"start",1,1.5,GOLD),
            new Entry("developer",ModItems.DEVELOPER.get(),"lab",2,1,GOLD),
            new Entry("serum",ModItems.SERUM.get(),"developer",3,1,GOLD),
            new Entry("archive",ModItems.COMPUTER.get(),"lab",2,2,GOLD),
            new Entry("pod",ModItems.POD.get(),"archive",3,2,ICE),
            new Entry("plant",ModItems.GEOTHERMAL_PLANT.get(),"start",1,3,ICE),
            new Entry("link",ModItems.POWER_LINKER.get(),"plant",2,3,ICE),
            new Entry("generator",ModItems.NITROGEN_GENERATOR.get(),"link",3,3,ICE),
            new Entry("gas",ModItems.NITROGEN_BOTTLE.get(),"generator",4,3,ICE),
            new Entry("liquid",ModItems.LIQUID_NITROGEN_BOTTLE.get(),"gas",5,3,ICE),
            new Entry("cool",ModItems.NITROGEN_GRENADE.get(),"liquid",5,2,ICE)
    );
    private final Map<String,Entry> topics=nodes.stream().collect(Collectors.toMap(Entry::key,Function.identity()));
    private int left,top,w,h,viewW,viewH;
    private double zoom,panX,panY,startX,startY,dragX,dragY;
    private int pressed=-1,detail=-1,firstLine,extraLines;
    private boolean dragging,moved;

    private static Component t(String key,Object... args) {
        return Component.translatable("terminal.offense_armer."+key,args);
    }
    void layout(int width,int height) {
        w=Math.min(576,width-12);
        h=Math.min(344,height-12);
        left=(width-w)/2;
        top=(height-h)/2;
        viewW=w-22;
        viewH=h-70;
        reset();
    }
    void reset() {
        zoom=Math.clamp(Math.min((double)viewW/MAP_W,(double)viewH/MAP_H),.72,1.1);
        panX=Math.max(0,(viewW-MAP_W*zoom)/2);
        panY=(viewH-MAP_H*zoom)/2;
        dragging=false;
    }
    private void clamp() {
        double dx=viewW-MAP_W*zoom,dy=viewH-MAP_H*zoom;
        panX=dx>=0 ? dx/2 : Math.clamp(panX,dx,0);
        panY=dy>=0 ? dy/2 : Math.clamp(panY,dy,0);
    }
    private void zoomAt(double x,double y,double steps) {
        double next=Math.clamp(zoom*Math.pow(1.15,steps),.55,2.25);
        panX=x-(x-panX)*next/zoom;
        panY=y-(y-panY)*next/zoom;
        zoom=next;
        clamp();
    }
    private int hit(double x,double y) {
        if (x<0 || x>=viewW || y<0 || y>=viewH) return -1;
        double u=(x-panX)/zoom,v=(y-panY)/zoom;
        for (int i=0;i<nodes.size();i++) {
            var n=nodes.get(i);
            if (Math.abs(v-n.y)<=14 && Math.abs(u-n.x)<=14 ||
                    v>=n.y+14 && v<n.y+30 && Math.abs(u-n.x)<=38) return i;
        }
        return -1;
    }

    private static void bevel(GuiGraphics g,int x,int y,int width,int height,int light,int body,int dark) {
        g.fill(x,y,x+width,y+height,dark);
        g.fill(x,y,x+width-1,y+height-1,light);
        g.fill(x+1,y+1,x+width-1,y+height-1,body);
    }
    private static void line(GuiGraphics g,int x,int y,int x2,int y2,int color,int r) {
        g.fill(Math.min(x,x2)-r,Math.min(y,y2)-r,Math.max(x,x2)+1+r,Math.max(y,y2)+1+r,color);
    }
    private void tree(GuiGraphics g,Font font,int hover) {
        g.pose().pushPose();
        g.pose().translate(panX,panY,0);
        g.pose().scale((float)zoom,(float)zoom,1);
        for (int pass=1;pass>=0;pass--) {
            for (var n:nodes) {
                if (n.parent==null) continue;
                var p=topics.get(n.parent);
                int mid=(p.x+n.x)/2;
                int c=pass==1 ? 0xff141b19 : 0xffd5c7a4;
                line(g,p.x,p.y,mid,p.y,c,pass);
                line(g,mid,p.y,mid,n.y,c,pass);
                line(g,mid,n.y,n.x,n.y,c,pass);
            }
        }
        for (int i=0;i<nodes.size();i++) {
            var n=nodes.get(i);
            int x=n.x,y=n.y;
            int accent=hover==i ? 0xffffffff : n.accent;
            g.fill(x-14,y-14,x+14,y+14,0xff121914);
            bevel(g,x-13,y-13,26,26,0xfffff8e6,accent,0xff615c50);
            bevel(g,x-10,y-10,20,20,0xff554f45,hover==i ? 0xffe2cc8b : 0xffa7a699,0xffeceadb);
            g.renderItem(n.icon,x-8,y-8);
            var label=n.title();
            int sw=Math.min(70,font.width(label));
            g.fill(x-sw/2-3,y+15,x-sw/2+sw+3,y+28,hover==i ? 0xff835227 : 0xe5131d1a);
            IndustrialUi.label(g,font,label,x-sw/2,y+17,70,hover==i ? 0xffffffff : 0xfff3efd9);
        }
        g.pose().popPose();
    }

    private void page(GuiGraphics g,Font font) {
        var n=nodes.get(detail);
        int margin=Math.max(14,(viewW-380)/2);
        int width=viewW-2*margin;
        bevel(g,margin,9,26,26,0xfff9ebce,n.accent,0xff1b271e);
        g.renderItem(n.icon,margin+5,14);
        IndustrialUi.label(g,font,n.title(),margin+36,17,width-38,n.accent);
        g.fill(margin,40,viewW-margin,41,0xff78867b);
        var lines=font.split(n.body(),width-9);
        int visible=Math.max(1,(viewH-53)/13);
        extraLines=Math.max(0,lines.size()-visible);
        firstLine=Math.min(firstLine,extraLines);
        for (int j=0;j<visible && j+firstLine<lines.size();j++)
            g.drawString(font,lines.get(j+firstLine),margin,49+j*13,PAPER,false);
        if (extraLines>0) {
            int y=48+(viewH-64)*firstLine/extraLines;
            g.fill(viewW-margin-3,48,viewW-margin,viewH-5,INK);
            g.fill(viewW-margin-3,y,viewW-margin,y+10,n.accent);
        }
    }

    void render(GuiGraphics g,Font f,int mx,int my) {
        g.pose().pushPose();
        g.pose().translate(left,top,0);
        int x=mx-left,y=my-top;
        g.fill(-2,-2,w+2,h+2,0xff191d19);
        bevel(g,0,0,w,h,0xfffff9e4,0xffd1cfc2,0xff777c70);
        g.fill(8,7,w-8,h-34,0xff1b241e);
        g.fill(10,9,w-10,29,0xff334c3d);
        g.fill(15,13,18,25,GOLD);
        IndustrialUi.label(g,f,t("page.3"),24,15,69,PAPER);
        if (detail<0) {
            IndustrialUi.label(g,f,t("navigate"),100,15,w-206,MINT);
            g.drawString(f,(int)Math.round(zoom*100)+"%",w-91,15,PAPER,false);
        }
        boolean hot=x>=w-61 && x<w-13 && y>=11 && y<28;
        bevel(g,w-61,11,48,16,PAPER,hot ? GOLD : 0xffbed5a3,0xff1c2b24);
        IndustrialUi.center(g,f,t(detail<0 ? "reset" : "back"),w-37,15,INK);
        g.pose().translate(11,32,0);
        g.enableScissor(left+11,top+32,left+11+viewW,top+32+viewH);
        g.fill(0,0,viewW,viewH,0xff303a35);
        if (detail<0) {
            int pitch=Math.max(8,(int)(16*zoom));
            for(int i=Math.floorMod((int)panX,pitch);i<viewW;i+=pitch) g.fill(i,0,i+1,viewH,0xff38443e);
            for(int i=Math.floorMod((int)panY,pitch);i<viewH;i+=pitch) g.fill(0,i,viewW,i+1,0xff38443e);
            tree(g,f,hit(x-11,y-32));
        } else page(g,f);
        g.disableScissor();
        g.pose().translate(-11,-32,0);
        for (int i=0;i<5;i++) {
            int a=(w-240)/2+48*i;
            boolean over=x>=a && x<a+44 && y>=h-28 && y<h-9;
            bevel(g,a,h-28,44,19,0xfff7f5de,i==3 ? 0xff376357 : over ? GOLD : PAPER,0xff777c70);
            IndustrialUi.center(g,f,t("tab."+i),a+22,h-23,i==3 ? PAPER : INK);
        }
        g.pose().popPose();
    }

    boolean back() {
        if (detail<0) return false;
        detail=-1;
        firstLine=0;
        return true;
    }
    int click(double mx,double my,int button) {
        double x=mx-left,y=my-top;
        if (button==1) { back(); return 3; }
        if (button!=0) return 3;
        for (int i=0;i<5;i++) {
            int a=(w-240)/2+48*i;
            if (x>=a && x<a+44 && y>=h-28 && y<h-9) { back();return i; }
        }
        if (x>=w-61 && x<w-13 && y>=11 && y<28) { if (!back()) reset();return 3; }
        x-=11;y-=32;
        if (detail<0 && x>=0 && x<viewW && y>=0 && y<viewH) {
            dragging=true;
            moved=false;
            startX=x; startY=y; dragX=panX; dragY=panY;
            pressed=hit(x,y);
        }
        return 3;
    }
    void drag(double mx,double my) {
        if (!dragging) return;
        double dx=mx-left-11-startX,dy=my-top-32-startY;
        if (dx*dx+dy*dy>9) moved=true;
        if (moved) { panX=dragX+dx; panY=dragY+dy; clamp(); }
    }
    void release(double mx,double my) {
        if (dragging && !moved && pressed>=0 && pressed==hit(mx-left-11,my-top-32))
            detail=pressed;
        dragging=false;
    }
    void wheel(double mx,double my,double steps) {
        dragging=false;
        if (detail>=0) { firstLine=Math.clamp(firstLine+(steps>0 ? -2 : 2),0,extraLines);return; }
        double x=mx-left-11,y=my-top-32;
        if (x>=0 && x<viewW && y>=0 && y<viewH) zoomAt(x,y,steps);
    }
}
