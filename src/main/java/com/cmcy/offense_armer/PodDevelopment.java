package com.cmcy.offense_armer;

import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import static com.cmcy.offense_armer.DeveloperHead.*;

/** A dose belongs to the tank. A scan belongs to a single uninterrupted ride. */
final class PodDevelopment {
    static final int DURATION=160, FE_PER_TICK=20;
    private final CryoTank tank;
    private UUID operator;
    private int elapsed;
    private boolean charged;
    long deployed, started=-1;

    PodDevelopment(CryoTank tank) { this.tank=tank; }
    boolean charged() { return charged; }

    void convert(boolean enabled) {
        var l=tank.getLevel();
        var base=tank.getBlockPos();
        if (tank.occupant()!=null) tank.release(false);
        tank.afterExit();
        tank.cooldown=0;
        charged=false;
        deployed=l.getGameTime();
        for (int i=0;i<3;i++) {
            var p=base.above(i);
            var s=l.getBlockState(p);
            if (s.is(ModBlocks.POD.get()) && s.getValue(CryoPod.PART)==i)
                l.setBlock(p,s.setValue(CryoPod.DEVELOP,enabled),3);
        }
        l.invalidateCapabilities(base);
        tank.refreshChamber();
    }

    private String blocked() {
        if (tank.occupant()!=null) return "busy";
        if (!tank.liquid.isEmpty()) return tank.liquid.getFluidAmount()<CryoTank.BOTTLE ? "residue" : "drain";
        if (tank.power().getEnergyStored()<FE_PER_TICK) return "power";
        return null;
    }

    void status(Player player) {
        String reason=blocked();
        hint(player,reason!=null ? reason : charged ? "ready" : "serum");
    }

    void use(Player player,InteractionHand hand) {
        if (!tank.developer() || player.isSpectator()) return;
        ItemStack stack=player.getItemInHand(hand);
        if (tank.occupant()!=null) { hint(player,"busy"); return; }
        if (stack.is(Items.GLASS_BOTTLE) && (!tank.liquid.isEmpty() || charged)) {
            if (charged) {
                charged=false;
                player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(ModItems.SERUM.get())));
            } else {
                // Never round partial pipe contents up to a full bottle.
                boolean full=tank.liquid.getFluidAmount()>=CryoTank.BOTTLE;
                tank.liquid.drain(CryoTank.BOTTLE,FluidAction.EXECUTE);
                if (full) player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(ModItems.LIQUID_NITROGEN_BOTTLE.get())));
            }
            sound(tank.getLevel(),tank.getBlockPos(),SoundEvents.BOTTLE_FILL,1);
        } else if (stack.is(ModItems.SERUM.get()) && !charged && blocked()==null) {
            charged=true;
            player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(Items.GLASS_BOTTLE)));
            sound(tank.getLevel(),tank.getBlockPos(),SoundEvents.BOTTLE_EMPTY,1);
        } else { status(player); return; }
        tank.refreshChamber();
        status(player);
    }

    void start(Player player) {
        if (!tank.developer() || !player.isAlive() || player.isSpectator()) return;
        if (!charged || blocked()!=null) { status(player); return; }
        if (player.getData(ModAttachments.NITROGEN_ABILITY.get()).getLevel()!=0) {
            hint(player,"level"); return;
        }
        var l=tank.getLevel();
        if (!LabSeat.mount(l,tank.getBlockPos(),player,tank.getBlockState().getValue(HorizontalDirectionalBlock.FACING))) return;
        var front=tank.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        player.lookAt(EntityAnchorArgument.Anchor.EYES,player.getEyePosition().relative(front,4));
        player.setYBodyRot(front.toYRot());
        operator=player.getUUID();
        elapsed=0;
        started=l.getGameTime();
        tank.setClosed(true);
        sound(l,tank.getBlockPos(),SoundEvents.BEACON_ACTIVATE,.75f);
    }

    void abort() {
        operator=null;
        elapsed=0;
        started=-1;
    }

    void tick(LivingEntity living) {
        var l=tank.getLevel();
        var pos=tank.getBlockPos();
        var head=l.getBlockState(pos.above(3));
        if (!head.is(ModBlocks.DEVELOPER.get()) || head.getValue(STAGE)!=3) { convert(false); return; }
        if (living==null) {
            if (operator!=null || tank.closed()) tank.afterExit();
            return;
        }
        if (!(living instanceof ServerPlayer player) || !player.getUUID().equals(operator) || !charged ||
                !player.isAlive() || player.isSpectator() || !tank.liquid.isEmpty() || !tank.spend(FE_PER_TICK)) {
            tank.release(false);
            return;
        }
        ++elapsed;
        if (elapsed==40 || elapsed==120) sound(l,pos,SoundEvents.BEACON_POWER_SELECT,elapsed==40 ? 1.2f : 1.55f);
        if (elapsed<DURATION) return;
        var ability=player.getData(ModAttachments.NITROGEN_ABILITY.get());
        if (!ability.tryDevelop(1)) { tank.release(false); return; }
        charged=false;
        ability.setNitrogen(ability.getMaxNitrogen());
        tank.release(false);
        FlightController.reconcile(player,ability);
        ModNetwork.syncToClient(player,ability);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.offense_armer.level_up",1),false);
        sound(l,pos,SoundEvents.BEACON_DEACTIVATE,1.45f);
    }

    void save(CompoundTag n,boolean client) {
        n.putBoolean("Serum",charged);
        n.putLong("Deployed",deployed);
        if (client) n.putLong("Scan",started);
    }

    void load(CompoundTag n,boolean client) {
        abort();
        charged=n.getBoolean("Serum");
        deployed=n.getLong("Deployed");
        if (client && n.contains("Scan")) started=n.getLong("Scan");
    }
}
