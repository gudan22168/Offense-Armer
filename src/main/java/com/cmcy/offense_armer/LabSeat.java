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
        if (l.getBlockEntity(p) instanceof CryoTank) {
            seat.suppress(who);
            if (who instanceof Mob mob) {
                mob.setYRot(facing.toYRot());
                mob.setYBodyRot(facing.toYRot());
                mob.setYHeadRot(facing.toYRot());
            }
        }
        return true;
    }

    // These flags belong to this ride, not the tank. Save the original state alongside the passenger.
    private boolean captured, restoreAI, restoreVoice;
    private void suppress(Entity rider) {
        if (rider instanceof Player || !(rider instanceof LivingEntity)) return;
        if (!captured) {
            // A 7D seat may already have disabled AI, with RestoreAI stored on the seat.
            restoreAI |= rider instanceof Mob mob && !mob.isNoAi();
            restoreVoice = !rider.isSilent();
            captured = true;
        }
        if (!rider.isSilent()) rider.setSilent(true);
        if (rider instanceof Mob mob) {
            if (!mob.isNoAi()) mob.setNoAi(true);
            if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
        }
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {}
    @Override protected void addAdditionalSaveData(CompoundTag n) {
        n.putBoolean("Captured",captured);
        n.putBoolean("RestoreAI",restoreAI);
        n.putBoolean("RestoreVoice",restoreVoice);
    }
    @Override protected void readAdditionalSaveData(CompoundTag n) {
        captured=n.getBoolean("Captured");
        restoreAI=n.getBoolean("RestoreAI");
        restoreVoice=n.getBoolean("RestoreVoice");
    }
    public static float scanPose(LivingEntity rider,float partial) {
        if (rider.getVehicle() instanceof LabSeat seat &&
                seat.level().getBlockEntity(seat.blockPosition()) instanceof CryoTank tank && tank.developer()
                && tank.development.started>=0) {
            float ticks=(seat.level().getGameTime()-tank.development.started)+partial;
            return Math.clamp(Math.min(ticks,PodDevelopment.DURATION-ticks)/14,0f,1f);
        }
        return 0;
    }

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
            if (!(rider instanceof Player)) {
                if (captured) rider.setSilent(!restoreVoice);
                if ((captured || restoreAI) && rider instanceof Mob mob) mob.setNoAi(!restoreAI);
            }
            captured = restoreAI = restoreVoice = false;
            if (level().getBlockEntity(blockPosition()) instanceof CryoTank tank) tank.afterExit();
        }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        boolean pod = level().getBlockEntity(blockPosition()) instanceof CryoTank;
        if (!isVehicle() || (!pod && !shouldRiderSit())) {
            ejectPassengers();
            discard();
        } else if (pod) {
            // A mob can change its flags after spawning, or arrive from a saved passenger list.
            suppress(getFirstPassenger());
        }
    }
}
