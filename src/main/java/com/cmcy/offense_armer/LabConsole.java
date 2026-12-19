package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class LabConsole extends AbstractContainerMenu {
    final boolean puzzle;
    private final BlockPos pos;
    private final Inventory inventory;
    private final SimpleContainerData data=new SimpleContainerData(11);
    private int initial, selected;

    static void open(Player player, BlockPos p, boolean puzzle) {
        player.openMenu(new SimpleMenuProvider((id,inv,user) -> new LabConsole(id,inv,p,puzzle),
                Component.translatable(puzzle ? "lab.core" : "lab.manage")),buf -> {
            buf.writeBlockPos(p);
            buf.writeBoolean(puzzle);
        });
    }

    static int cross(int i) {
        int bits=1<<i;
        if (i%4>0) bits|=1<<(i-1);
        if (i%4<3) bits|=1<<(i+1);
        return (bits | (1<<(i+4)) | ((1<<i)>>>4)) & 65535;
    }

    LabConsole(int id, Inventory inv, BlockPos p, boolean puzzle) {
        super(ModMenus.LAB.get(),id);
        this.puzzle=puzzle;
        pos=p.immutable();
        inventory=inv;
        if (puzzle && !inv.player.level().isClientSide) {
            do {
                initial=0;
                int presses=0;
                while (Integer.bitCount(presses)<4) presses|=1<<inv.player.getRandom().nextInt(16);
                for (int i=0;i<16;i++) if ((presses&(1<<i))!=0) initial^=cross(i);
            } while (Integer.bitCount(initial)<5);
            data.set(0,initial);
        }
        addDataSlots(data);
        refresh();
    }

    int value(int i) { return data.get(i); }
    @Override public ItemStack quickMoveStack(Player p, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player user) {
        return user==inventory.player && !user.isSpectator() && user.isAlive()
                && user.level().hasChunkAt(pos) && user.canInteractWithBlock(pos,4)
                && user.level().getBlockState(pos).is(puzzle ? ModBlocks.CORE.get() : ModBlocks.COMPUTER.get());
    }

    private void refresh() {
        if (puzzle || !(inventory.player.level() instanceof ServerLevel l)
                || !l.hasChunkAt(pos) || !(l.getBlockEntity(pos) instanceof PodLinks links)) return;
        selected=Math.min(selected,Math.max(0,links.size()-1));
        data.set(0,selected);
        data.set(1,links.size());
        var location=links.position(selected);
        if (location!=null) {
            data.set(8,location.getX()-pos.getX());
            data.set(9,location.getY()-pos.getY());
            data.set(10,location.getZ()-pos.getZ());
        }
        var tank=links.get(selected);
        data.set(2,tank==null ? 0 : tank.occupant()==null ? 1 : 2);
        if (tank!=null) {
            data.set(3,tank.power().getEnergyStored());
            data.set(4,tank.liquid.getFluidAmount());
            data.set(5,tank.integrity);
            data.set(6,tank.timer<0 ? -1 : (tank.timer+19)/20);
            data.set(7,(tank.cooldown+19)/20);
        }
    }
    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(player.level() instanceof ServerLevel l) || !stillValid(player)) return false;
        if (puzzle) {
            if (button<0 || button>16) return false;
            if (button==16) { data.set(0,initial); data.set(1,0); }
            else {
                data.set(0,value(0)^cross(button));
                data.set(1,Math.min(999,value(1)+1));
                if (value(0)==0 && l.destroyBlock(pos,false)) {
                    l.playSound(null,pos,SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,1,1.2f);
                    player.displayClientMessage(Component.translatable("lab.open"),false);
                    player.closeContainer();
                }
            }
            return true;
        }
        if (!(l.getBlockEntity(pos) instanceof PodLinks links)) return false;
        if (button==0) links.connect(l);
        else if (links.size()==0) return false;
        else if (button==1 || button==2) selected=Math.floorMod(selected+(button==1 ? -1 : 1),links.size());
        else if (button>=3 && button<=7) {
            var tank=links.get(selected);
            if (tank==null || tank.occupant()==null) return false;
            tank.schedule(switch(button) { case 3 -> 10; case 4 -> 60; case 5 -> 300; case 6 -> -1; default -> 0; });
        } else return false;
        refresh();
        return true;
    }
}
