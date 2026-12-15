package com.cmcy.offense_armer;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Offense_armer.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<LabConsole>> LAB =
            MENUS.register("lab_console", () -> IMenuTypeExtension.create((id, inv, buf) ->
                    new LabConsole(id,inv,buf.readBlockPos(),buf.readBoolean())));

    public static final DeferredHolder<MenuType<?>, MenuType<TerminalMenu>> TERMINAL =
            MENUS.register("terminal", () -> IMenuTypeExtension.create((id, inventory, extra) ->
                    new TerminalMenu(id, inventory, null, extra != null && extra.isReadable() && extra.readBoolean())));

    public static final DeferredHolder<MenuType<?>, MenuType<NitrogenGeneratorMenu>> NITROGEN_GENERATOR =
            MENUS.register("nitrogen_generator", () -> IMenuTypeExtension.create(NitrogenGeneratorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<GeothermalPlantMenu>> GEOTHERMAL_PLANT =
            MENUS.register("geothermal_plant", () -> IMenuTypeExtension.create(GeothermalPlantMenu::new));
}
