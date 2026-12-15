package com.cmcy.offense_armer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class LabScreen extends AbstractContainerScreen<LabConsole> {
    private static final int INK=0xff252e2b, PAPER=0xffebe6d5, GREEN=0xff285e51, AMBER=0xffffae42;
    private int hover;
    LabScreen(LabConsole menu, Inventory inv, Component title) {
        super(menu,inv,title);
        imageWidth=256;
        imageHeight=182;
    }
    private Component text(String name,Object... args) { return Component.translatable("lab."+name,args); }
    @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my) {
        int x=leftPos,y=topPos;
        g.fill(x-2,y-2,x+258,y+185,INK);
        g.fill(x,y,x+256,y+182,0xff968e80);
        g.fill(x,y,x+255,y+180,PAPER);
        g.fill(x+7,y+7,x+248,y+27,INK);
        g.fill(x+11,y+11,x+15,y+23,menu.puzzle ? AMBER : 0xff7dbfa2);
    }
    private boolean inside(int x,int y,int w,int h,int mx,int my) {
        return x<=mx && mx<x+w && y<=my && my<y+h;
    }
    private void key(GuiGraphics g,int i,Component label,int x,int y,int w,int mx,int my,boolean enabled) {
        boolean focus=enabled && inside(x,y,w,17,mx,my);
        if (focus) hover=i;
        g.fill(x,y,x+w,y+18,enabled ? INK : 0xffb9b6a8);
        g.fill(x,y,x+w,y+16,focus ? AMBER : enabled ? GREEN : 0xffd6d2c5);
        IndustrialUi.label(g,font,label,x+4,y+4,w-7,focus || !enabled ? INK : PAPER);
    }
    @Override protected void renderLabels(GuiGraphics g,int mouseX,int mouseY) {
        int mx=mouseX-leftPos,my=mouseY-topPos;
        hover=-1;
        g.drawString(font,title,22,13,PAPER,false);
        g.drawString(font,menu.puzzle ? "07 / LOCK" : "07 / CRYO",185,13,0xffacc2b4,false);
        if (menu.puzzle) {
            g.fill(12,35,142,165,INK);
            for (int i=0;i<16;i++) {
                int x=16+(i%4)*31,y=39+(i/4)*31;
                boolean lit=(menu.value(0)&(1<<i))!=0;
                boolean focus=inside(x,y,29,29,mx,my);
                if (focus) hover=i;
                g.fill(x,y,x+29,y+29,focus ? 0xffffffff : 0xff68736e);
                g.fill(x+2,y+2,x+27,y+27,lit ? AMBER : 0xff3d4944);
                g.fill(x+9,y+13,x+20,y+16,lit ? INK : 0xffa1aaa2);
                if (lit) g.fill(x+13,y+9,x+16,y+20,INK);
            }
            g.drawString(font,text("goal"),152,38,GREEN,false);
            g.drawWordWrap(font,text("rule"),152,57,92,INK);
            g.drawString(font,text("moves",menu.value(1)),152,121,INK,false);
            key(g,16,text("reset"),152,147,89,mx,my,true);
            return;
        }
        int count=menu.value(1),state=menu.value(2);
        key(g,1,Component.literal("<"),12,35,16,mx,my,count>1);
        key(g,2,Component.literal(">"),106,35,16,mx,my,count>1);
        g.drawString(font,(count==0 ? 0 : menu.value(0)+1)+" / "+count,39,40,INK,false);
        key(g,0,text("scan"),146,35,97,mx,my,true);
        if (state==0) g.drawWordWrap(font,text(count==0 ? "none" : "offline"),14,69,224,INK);
        else {
            String status=menu.value(3)<2 ? "off" : menu.value(4)==0 ? "dry" : state==2 ? "busy" : menu.value(7)>0 ? "cool" : "idle";
            g.drawString(font,text(status),14,62,status.equals("dry") ? 0xffaa3922 : GREEN,false);
            g.drawString(font,"XYZ   "+menu.value(8)+" / "+menu.value(9)+" / "+menu.value(10),131,62,INK,false);
            bar(g,77,menu.value(3),CryoTank.CAPACITY," FE",0xffb97b26);
            bar(g,91,menu.value(4),CryoTank.VOLUME," mB",0xff408e99);
            g.drawString(font,text("status",menu.value(5),menu.value(6)<0 ? "--" : menu.value(6)+"s"),14,108,INK,false);
        }
        for (int i=0;i<5;i++) key(g,3+i,text("time"+i),12+i*47,126,43,mx,my,state==2);
        IndustrialUi.label(g,font,text("card"),13,158,230,GREEN);
    }
    private void bar(GuiGraphics g,int y,int n,int cap,String unit,int c) {
        g.fill(14,y,123,y+8,0xffc4bcad);
        g.fill(14,y,14+109*n/cap,y+8,c);
        g.drawString(font,n+" / "+cap+unit,131,y,INK,false);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if (button==0 && hover>=0 && minecraft.gameMode!=null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,hover);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
}
