package com.cmcy.offense_armer;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.energy.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class CryoTank extends BlockEntity {
    static final int CAPACITY=16000, VOLUME=4000, BOTTLE=250;
    private final class Battery extends EnergyStorage {
        Battery() { super(CAPACITY,500,0); }
        @Override public int receiveEnergy(int n, boolean simulate) {
            int used=super.receiveEnergy(Math.max(0,n),simulate);
            if (!simulate && used>0) setChanged();
            return used;
        }
        void restore(int n) { energy=Math.clamp(n,0,CAPACITY); }
        boolean spend(int cost) { if (energy<cost) return false; energy-=cost; return true; }
    }
    private final Battery battery=new Battery();
    IEnergyStorage power() { return battery; }
    final PodDevelopment development=new PodDevelopment(this);
    boolean developer() { return getBlockState().getValue(CryoPod.DEVELOP); }
    boolean closed() { return closed; }
    boolean spend(int cost) {
        if (!battery.spend(cost)) return false;
        setChanged();
        return true;
    }
    final FluidTank liquid=new FluidTank(VOLUME,f -> f.is(CryoFluid.LIQUID.get())) {
        @Override public int fill(FluidStack fluid,FluidAction action) {
            return developer() ? 0 : super.fill(fluid,action);
        }
        @Override protected void onContentsChanged() {
            setChanged();
            if (closed && level!=null && !level.isClientSide) syncChamber();
        }
    };
    int integrity=100, timer=-1, cooldown;
    private int running, emptyTicks;
    private boolean closed;
    private LabSeat seat;
    float slide=1, previousSlide=1;
    private float fill, previousFill;
    private int lastVisual=-1;

    // Keep the real fluid handler and the visual chamber separate. Only 64 fill steps go over the wire.
    int visualLevel() {
        if (developer() && development.charged()) return closed ? 64 : 9;
        return closed ? Math.ceilDiv(liquid.getFluidAmount()*64,VOLUME) : 0;
    }

    float chamberFill(float partial) {
        return previousFill + (fill-previousFill)*partial;
    }

    CryoTank(BlockPos p, BlockState s) { super(ModBlocks.POD_BE.get(),p,s); }

    boolean fillBottle() {
        if (liquid.getSpace()<BOTTLE) return false;
        return liquid.fill(new FluidStack(CryoFluid.LIQUID.get(),BOTTLE),FluidAction.EXECUTE)==BOTTLE;
    }

    void status(Player user) {
        user.displayClientMessage(Component.translatable("lab.pod.info",battery.getEnergyStored(),
                liquid.getFluidAmount(),integrity),true);
    }

    LivingEntity occupant() {
        if (seat==null || seat.isRemoved()) seat=LabSeat.at(level,worldPosition);
        return seat!=null && seat.getFirstPassenger() instanceof LivingEntity living ? living : null;
    }

    boolean enter(LivingEntity living) {
        if (developer() || cooldown>0 || battery.getEnergyStored()<2 || liquid.isEmpty() || integrity<=0 || occupant()!=null
                || !LabSeat.mount(level,worldPosition,living,getBlockState().getValue(CryoPod.FACING))) return false;
        seat=LabSeat.at(level,worldPosition);
        setClosed(true);
        return true;
    }

    void schedule(int seconds) {
        if (developer() || seconds>=0 && occupant()==null) return;
        timer=seconds<0 ? -1 : seconds*20;
        setChanged();
    }

    void afterExit() {
        development.abort();
        timer=-1;
        emptyTicks=0;
        cooldown=100;
        running=0;
        setClosed(false);
        setChanged();
    }

    void release(boolean chill) {
        var living=occupant();
        if (living!=null) {
            living.stopRiding();
            if (chill) living.addEffect(new MobEffectInstance(FreezingEffect.FREEZING,80,FreezingEffect.FIELD));
        }
        afterExit();
    }

    void refreshChamber() {
        setChanged();
        lastVisual=-1;
        syncChamber();
    }

    void setClosed(boolean value) {
        if (value==closed) return;
        closed=value;
        setChanged();
        lastVisual=-1; // Opening an empty pod must also be sent.
        syncChamber();
    }

    private void syncChamber() {
        int next=visualLevel();
        if (lastVisual==next) return;
        lastVisual=next;
        var s=level.getBlockState(worldPosition);
        if (s.is(ModBlocks.POD.get())) level.sendBlockUpdated(worldPosition,s,s,2);
    }

    private int targetVisual;
    void animate() {
        previousSlide=slide;
        slide=Math.clamp(slide+(closed ? -.07f : .07f),0f,1f);
        previousFill=fill;
        float target=closed && slide<.55f ? targetVisual/64f : development.charged() ? 9f/64 : 0;
        fill+=Math.clamp(target-fill,-.125f,developer() ? .025f : .05f);
    }

    void tick() {
        if (level.isClientSide) {
            animate();
            return;
        }
        if (cooldown>0) { cooldown--; setChanged(); }
        // Empty machines poll at 4 Hz and do not waste the reserve before discovery.
        if (!closed && (level.getGameTime()+worldPosition.asLong())%5!=0) return;
        boolean powered=battery.getEnergyStored()>=2;
        var s=getBlockState();
        if (s.getValue(CryoPod.LIT)!=powered) {
            for (int i=0;i<3;i++) {
                var p=worldPosition.above(i);
                var st=level.getBlockState(p);
                if (st.is(ModBlocks.POD.get()) && st.getValue(CryoPod.PART)==i)
                    level.setBlock(p,st.setValue(CryoPod.LIT,powered),2);
            }
        }
        var who=occupant();
        if (developer()) { development.tick(who); return; }
        if (who==null) {
            if (closed && ++emptyTicks<40) return; // Entity chunks can finish loading after block ticks begin.
            if (closed) afterExit();
            if (!powered || cooldown>0 || liquid.isEmpty()) return;
            var near=new AABB(worldPosition.relative(s.getValue(CryoPod.FACING))).inflate(.65,.35,.65);
            for (Mob mob : level.getEntitiesOfClass(Mob.class,near)) {
                if (!(mob instanceof WaterAnimal) && mob.getBbWidth()<EntityType.BOAT.getWidth()
                        && level.clip(new net.minecraft.world.level.ClipContext(mob.getEyePosition(),
                            net.minecraft.world.phys.Vec3.atCenterOf(worldPosition.relative(s.getValue(CryoPod.FACING))),
                            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                            mob)).getType()==net.minecraft.world.phys.HitResult.Type.MISS
                        && enter(mob)) break;
            }
            return;
        }
        emptyTicks=0;
        if (!powered || timer==0) { release(true); return; }
        setClosed(true);
        battery.spend(2);
        if (timer>0 && --timer==0) { release(true); return; }
        if (++running%20==0) {
            if (!liquid.isEmpty()) liquid.drain(1,FluidAction.EXECUTE);
            else if (who instanceof Enemy || who instanceof NeutralMob n && n.isAngry()) {
                integrity-=5;
                if (integrity<=0) {
                    release(true);
                    level.destroyBlock(worldPosition,false);
                    return;
                }
            } else { release(true); return; }
        }
        setChanged();
    }

    @Override protected void saveAdditional(CompoundTag n, HolderLookup.Provider lookup) {
        super.saveAdditional(n,lookup);
        development.save(n,false);
        n.putInt("Energy",battery.getEnergyStored());
        n.putInt("Liquid",liquid.getFluidAmount());
        n.putInt("Health",integrity);
        n.putInt("Timer",timer);
        n.putInt("Cooldown",cooldown);
        n.putInt("Running",running);
        n.putBoolean("Closed",closed);
    }
    @Override protected void loadAdditional(CompoundTag n, HolderLookup.Provider lookup) {
        super.loadAdditional(n,lookup);
        development.load(n,n.contains("Chamber"));
        if (n.contains("Chamber")) {
            closed=n.getBoolean("Closed");
            targetVisual=Math.clamp(n.getInt("Chamber"),0,64);
            return;
        }
        battery.restore(n.getInt("Energy"));
        int amount=Math.clamp(n.getInt("Liquid"),0,VOLUME);
        liquid.setFluid(amount==0 ? FluidStack.EMPTY : new FluidStack(CryoFluid.LIQUID.get(),amount));
        integrity=n.contains("Health") ? Math.clamp(n.getInt("Health"),1,100) : 100;
        timer=n.contains("Timer") ? Math.clamp(n.getInt("Timer"),-1,12000) : -1;
        cooldown=Math.clamp(n.getInt("Cooldown"),0,100);
        running=n.getInt("Running");
        closed=n.getBoolean("Closed");
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        var n=new CompoundTag();
        n.putBoolean("Closed",closed);
        development.save(n,true);
        n.putInt("Chamber",visualLevel());
        return n;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
