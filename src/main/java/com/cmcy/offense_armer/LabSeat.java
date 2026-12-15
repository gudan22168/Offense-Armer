package com.cmcy.offense_armer;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Keep the actual occupant as a passenger. Vanilla handles synchronisation and saving. */
public final class LabSeat extends Entity {
    static final DeferredHolder<EntityType<?>, EntityType<LabSeat>> TYPE =
            NitrogenGrenade.TYPES.register("lab_seat", () -> EntityType.Builder.<LabSeat>of(
                    LabSeat::new, MobCategory.MISC).sized(.12f,.12f).clientTrackingRange(6)
                    .updateInterval(10).noSummon().build("offense_armer:lab_seat"));

    static void register(net.neoforged.bus.api.IEventBus bus) {
        NitrogenGrenade.TYPES.register(bus);
    }

    LabSeat(EntityType<? extends LabSeat> type, Level l) {
        super(type,l);
        noPhysics = true;
        setNoGravity(true);
    }

    static LabSeat at(Level l, BlockPos p) {
        for (var seat : l.getEntitiesOfClass(LabSeat.class,new AABB(p))) {
            if (seat.blockPosition().equals(p) && seat.isAlive()) return seat;
        }
        return null;
    }

    static boolean mount(Level l, BlockPos p, LivingEntity who, Direction facing) {
        if (who.isPassenger() || who.isVehicle() || who.isSpectator() || !who.isAlive() || at(l,p)!=null) return false;
        var seat = new LabSeat(TYPE.get(),l);
        seat.moveTo(Vec3.atBottomCenterOf(p).add(0,.2,0),facing.toYRot(),0);
        if (!l.addFreshEntity(seat)) return false;
        if (!who.startRiding(seat)) {
            seat.discard();
            return false;
        }
        seat.positionRider(who);
        if (who instanceof Mob mob && !mob.isNoAi()) {
            seat.restoreAI = true;
            mob.setNoAi(true);
            mob.getNavigation().stop();
            mob.setYRot(facing.toYRot());
            mob.setYBodyRot(facing.toYRot());
            mob.setYHeadRot(facing.toYRot());
        }
        return true;
    }

    private boolean restoreAI;
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {}
    @Override protected void addAdditionalSaveData(CompoundTag n) { n.putBoolean("RestoreAI",restoreAI); }
    @Override protected void readAdditionalSaveData(CompoundTag n) { restoreAI = n.getBoolean("RestoreAI"); }
    @Override public boolean shouldRiderSit() { return level().getBlockState(blockPosition()).is(LabDecor.CHAIR.get()); }

    @Override protected void positionRider(Entity rider, MoveFunction move) {
        if (hasPassenger(rider)) move.accept(rider,getX(),getY()+(shouldRiderSit() ? .05 : -.02),getZ());
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Direction front = Direction.fromYRot(getYRot());
        for (int distance=1; distance<=3; distance++) {
            for (var d : new Direction[]{front,front.getClockWise(),front.getCounterClockWise(),front.getOpposite()}) {
                var p = blockPosition().relative(d,distance);
                if (!level().hasChunkAt(p)) continue;
                Vec3 safe = DismountHelper.findSafeDismountLocation(passenger.getType(),level(),p,true);
                if (safe!=null && !level().getBlockState(p).is(ModBlocks.POD.get())) return safe;
            }
        }
        return position();
    }

    @Override protected void removePassenger(Entity rider) {
        super.removePassenger(rider);
        if (!level().isClientSide && getRemovalReason()!=RemovalReason.UNLOADED_TO_CHUNK) {
            if (restoreAI && rider instanceof Mob mob) mob.setNoAi(false);
            restoreAI = false;
            if (level().getBlockEntity(blockPosition()) instanceof CryoTank tank) tank.afterExit();
        }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (!isVehicle() || (!shouldRiderSit() && !(level().getBlockEntity(blockPosition()) instanceof CryoTank))) {
            ejectPassengers();
            discard();
        }
    }
}
