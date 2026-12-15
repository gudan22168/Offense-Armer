package com.cmcy.offense_armer;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;

final class CryoFluid {
    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES,Offense_armer.MODID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID,Offense_armer.MODID);
    static final DeferredHolder<FluidType,FluidType> TYPE = TYPES.register("liquid_nitrogen",
            () -> new FluidType(FluidType.Properties.create().density(808).temperature(77)
                    .descriptionId("fluid.offense_armer.liquid_nitrogen")));
    static final DeferredHolder<Fluid,BaseFlowingFluid.Source> LIQUID = FLUIDS.register("liquid_nitrogen",
            () -> new BaseFlowingFluid.Source(properties()));
    static final DeferredHolder<Fluid,BaseFlowingFluid.Flowing> FLOWING = FLUIDS.register("flowing_liquid_nitrogen",
            () -> new BaseFlowingFluid.Flowing(properties()));
    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(TYPE,LIQUID,FLOWING);
    }
}
