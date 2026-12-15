package com.cmcy.offense_armer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Offense_armer.MODID)
@PrefixGameTestTemplate(false)
public class IndustryTests {
    private static final BlockPos PLANT = new BlockPos(1, 2, 2);
    private static final BlockPos GENERATOR = new BlockPos(4, 2, 2);

    private static GeothermalPlantBlockEntity plant(GameTestHelper test) {
        var block = ModBlocks.GEOTHERMAL_PLANT.get();
        test.setBlock(PLANT, block);
        block.setPlacedBy(test.getLevel(), test.absolutePos(PLANT), block.defaultBlockState(), null, ItemStack.EMPTY);
        return test.getBlockEntity(PLANT);
    }

    private static NitrogenGeneratorBlockEntity generator(GameTestHelper test, BlockPos pos) {
        var block = ModBlocks.NITROGEN_GENERATOR.get();
        test.setBlock(pos, block);
        block.setPlacedBy(test.getLevel(), test.absolutePos(pos), block.defaultBlockState(), null, ItemStack.EMPTY);
        return test.getBlockEntity(pos.east());
    }

    private static void craft(GameTestHelper test, Item output, Item... grid) {
        var level = test.getLevel();
        var id = BuiltInRegistries.ITEM.getKey(output);
        var input = CraftingInput.of(3, 3, java.util.Arrays.stream(grid).map(ItemStack::new).toList());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        test.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input, level.registryAccess()).is(output),
                "Cannot craft " + id);
        var advancement = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "recipes/misc/" + id.getPath());
        test.assertTrue(level.getServer().getAdvancements().get(advancement) != null, "Missing unlock " + id);
    }

    private static double heightAt(VoxelShape shape, double x, double z) {
        // VoxelShape.max 按轴循环取其余两个坐标，Y 轴对应 Z、X。
        return shape.max(Direction.Axis.Y, z, x);
    }

    @GameTest(template = "test_empty")
    public static void rodFitsAllFourCorners(GameTestHelper test) {
        plant(test);
        var master = test.absolutePos(PLANT);
        var level = test.getLevel();
        for (boolean installed : new boolean[]{false, true, false}) {
            GeothermalPlantBlock.setRodState(level, master, installed);
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    BlockPos pos = master.offset(x, 0, z);
                    var state = level.getBlockState(pos);
                    var shape = state.getCollisionShape(level, pos);
                    double u = x == 0 ? 0.95 : 0.05;
                    double v = z == 0 ? 0.95 : 0.05;
                    test.assertTrue(heightAt(shape, u, v) == (installed ? 1 : 6.5 / 16),
                            "Rod height mismatch at " + pos);
                    test.assertTrue(heightAt(shape, 1-u, 1-v) == 12.5 / 16,
                            "Heat exchanger mismatch at " + pos);
                }
            }
        }
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void generatorOutlineRotates(GameTestHelper test) {
        var block = ModBlocks.NITROGEN_GENERATOR.get();
        var level = test.getLevel();
        var pos = test.absolutePos(GENERATOR);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var state = block.defaultBlockState().setValue(NitrogenGeneratorBlock.FACING, facing);
            double x = 0.5 + facing.getStepX() * 0.35;
            double z = 0.5 + facing.getStepZ() * 0.35;
            var tanks = state.getShape(level, pos);
            var cabinet = state.setValue(NitrogenGeneratorBlock.PART, NitrogenGeneratorBlock.Part.RIGHT)
                    .getShape(level, pos);
            test.assertTrue(heightAt(tanks, x, z) == 5.5 / 16
                    && heightAt(tanks, 1-x, 1-z) == 12.0 / 16
                    && heightAt(cabinet, x, z) == 1, "Generator orientation " + facing);
        }
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void survivalRecipes(GameTestHelper test) {
        craft(test, ModItems.MEMORY_CARD.get(), Items.IRON_NUGGET, Items.COPPER_INGOT, Items.AIR,
                Items.PAPER, Items.REDSTONE, Items.AIR, Items.AIR, Items.AIR, Items.AIR);
        craft(test, ModItems.NITROGEN_GRENADE.get(), Items.GUNPOWDER, Items.AIR, Items.AIR,
                Items.AIR, Items.AIR, Items.AIR, Items.AIR, Items.AIR, ModItems.LIQUID_NITROGEN_BOTTLE.get());
        var iron = Items.IRON_INGOT;
        var copper = Items.COPPER_INGOT;
        var nugget = Items.IRON_NUGGET;
        craft(test, ModItems.GEOTHERMAL_PLANT.get(), iron, copper, iron, Items.REDSTONE, Items.BLAST_FURNACE,
                Items.REDSTONE, Items.BRICKS, Items.BRICKS, Items.BRICKS);
        craft(test, ModItems.NITROGEN_GENERATOR.get(), iron, Items.GLASS, iron, Items.PISTON, Items.HOPPER,
                Items.PISTON, copper, Items.REDSTONE, copper);
        craft(test, ModItems.CARBON_SIEVE.get(), nugget, nugget, nugget, Items.CHARCOAL, Items.CHARCOAL,
                Items.CHARCOAL, nugget, nugget, nugget);
        craft(test, ModItems.HEAT_ROD.get(), Items.AIR, Items.MAGMA_CREAM, Items.AIR, copper,
                Items.LIGHTNING_ROD, copper, Items.AIR, iron, Items.AIR);
        craft(test, ModItems.POWER_LINKER.get(), Items.AIR, Items.AIR, Items.QUARTZ, Items.AIR, copper,
                Items.AIR, Items.REDSTONE, Items.AIR, Items.AIR);
        test.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 190)
    public static void lavaToBottle(GameTestHelper test) {
        var plant = plant(test);
        var generator = generator(test, GENERATOR);
        var user = test.makeMockPlayer(GameType.SURVIVAL);
        user.setPos(test.absolutePos(PLANT.east(2)).getCenter());
        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        test.useBlock(PLANT.south(), user);
        test.assertTrue(user.getMainHandItem().is(Items.BUCKET), "Missing empty bucket");
        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POWER_LINKER.get()));
        test.useBlock(PLANT.east(), user);
        user.setShiftKeyDown(true);
        test.useBlock(GENERATOR, user);
        user.setShiftKeyDown(false);
        test.assertTrue(plant.getLinks().equals(List.of(generator.getBlockPos())), "Link did not resolve master");
        generator.getInventory().setItem(0, new ItemStack(ModItems.CARBON_SIEVE.get()));
        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 2));
        test.useBlock(GENERATOR, user);
        test.assertTrue(user.getMainHandItem().getCount() == 2, "Empty machine consumed glass");
        test.runAtTickTime(145, () -> {
            int previous = generator.getNitrogen();
            test.assertTrue(previous >= 600 && generator.getAir() > 0, "Production did not start: " + previous);
            test.useBlock(GENERATOR, user);
            test.assertTrue(user.getMainHandItem().getCount() == 1 && user.getInventory().contains(
                    new ItemStack(ModItems.LIQUID_NITROGEN_BOTTLE.get())), "Bottle exchange failed");
            test.assertTrue(generator.getNitrogen() == previous - 600, "Incorrect amount bottled");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public static void compressionAndPersistence(GameTestHelper test) {
        var machine = generator(test, GENERATOR);
        var sieve = new ItemStack(ModItems.CARBON_SIEVE.get());
        machine.getInventory().setItem(0, sieve);
        machine.getEnergyStorage().receiveEnergy(1000, false);
        machine.process(false);
        test.assertTrue(machine.getAir() == 0 && machine.getEnergy() == 1000 && sieve.getDamageValue() == 0,
                "Blocked intake consumed resources");
        machine.process(true);
        test.assertTrue(machine.getAir() == 400 && machine.getNitrogen() == 50 && machine.getEnergy() == 950,
                "First separation incorrect");
        var registries = test.getLevel().registryAccess();
        var saved = machine.saveWithoutMetadata(registries);
        machine.process(true);
        machine.loadWithComponents(saved, registries);
        test.assertTrue(machine.getAir() == 400 && machine.getInventory().getItem(0).getDamageValue() == 1,
                "Air or filter lost on reload");
        for (int i = 0; i < 5; i++) {
            machine.process(false);
        }
        test.assertTrue(machine.getAir() == 0 && machine.getEnergy() == 910 && machine.getNitrogen() == 250,
                "Buffered production incorrect");
        machine.getData().set(2, 9999);
        machine.process(true);
        test.assertTrue(machine.getEnergy() == 910 && machine.getInventory().getItem(0).getDamageValue() == 5,
                "Near-full machine wasted a cycle");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void preciseGeneration(GameTestHelper test) {
        var machine = plant(test);
        var registries = test.getLevel().registryAccess();
        int energy = Config.geoEnergyPerLava, duration = Config.geoBurnTicks, threshold = Config.geoFuelThreshold;
        try {
            Config.geoFuelThreshold = 0;
            Config.geoBurnTicks = 400;
            for (int amount : new int[]{100, 8100, 8000}) {
                Config.geoEnergyPerLava = amount;
                test.assertTrue(machine.addLavaBucket() && !machine.addLavaBucket(), "Refill limit");
                for (int tick = 0; tick < 400; tick++) {
                    machine.generate();
                    if (tick == 66) {
                        var saved = machine.saveWithoutMetadata(registries);
                        machine.generate();
                        machine.loadWithComponents(saved, registries);
                    }
                }
                test.assertTrue(machine.getEnergyStorage().extractEnergy(Integer.MAX_VALUE, false) == amount,
                        "Fuel value changed: " + amount);
            }
            Config.geoBurnTicks = 1;
            Config.geoEnergyPerLava = 123456;
            machine.addLavaBucket();
            machine.generate();
            machine.loadWithComponents(machine.saveWithoutMetadata(registries), registries);
            test.assertTrue(machine.getEnergyStorage().extractEnergy(Integer.MAX_VALUE, false) == 100000, "Storage limit");
            machine.generate();
            test.assertTrue(machine.getEnergyStorage().getEnergyStored() == 23456, "Lost pending FE");
        } finally {
            Config.geoEnergyPerLava = energy;
            Config.geoBurnTicks = duration;
            Config.geoFuelThreshold = threshold;
        }
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void wirelessBudgetAndInvalidation(GameTestHelper test) {
        var station = plant(test);
        var a = generator(test, GENERATOR);
        var b = generator(test, GENERATOR.south(2));
        var router = new WirelessEnergy();
        var targets = new ArrayList<>(List.of(a.getBlockPos(), b.getBlockPos()));
        var level = test.getLevel();
        for (int i = 0; i < 10; i++) {
            test.assertTrue(router.distribute(level, station.getBlockPos(), targets, 1) == 1, "Exceeded small budget");
        }
        test.assertTrue(a.getEnergy() == 5 && b.getEnergy() == 5, "Unequal rotation");
        b.getEnergyStorage().receiveEnergy(10000, false);
        targets.add(test.absolutePos(GENERATOR.above()));
        test.assertTrue(router.distribute(level, station.getBlockPos(), targets, 50) == 50 && a.getEnergy() == 55,
                "Inactive targets reserved energy");
        test.setBlock(GENERATOR, Blocks.AIR);
        test.assertTrue(router.distribute(level, station.getBlockPos(), targets, 50) == 0, "Removed device accepted power");
        var rebuilt = generator(test, GENERATOR);
        test.assertTrue(router.distribute(level, station.getBlockPos(), targets, 9) == 9 && rebuilt.getEnergy() == 9,
                "Stale capability after replacement");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void pageSelectionAndLiveCharge(GameTestHelper test) {
        var station = plant(test);
        var machine = generator(test, GENERATOR);
        for (int i = 0; i < 4; i++) {
            station.addLink(test.absolutePos(PLANT.south(3).east(i)));
        }
        station.addLink(machine.getBlockPos());
        var user = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = new GeothermalPlantMenu(2, user.getInventory(), station);
        test.assertTrue(menu.readPage().links().size() == 4, "Incorrect first page");
        menu.requestPage(Integer.MAX_VALUE);
        var second = menu.readPage();
        test.assertTrue(second.page() == 1 && second.links().size() == 1 && second.links().getFirst().energy() == 0,
                "Device five missing");
        machine.getEnergyStorage().receiveEnergy(456, false);
        test.assertTrue(menu.readPage().links().getFirst().energy() == 456, "Stale charge");
        station.removeLink(machine.getBlockPos());
        test.assertTrue(menu.readPage().page() == 0 && menu.readPage().total() == 4, "Page did not shrink");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void deepScanAndFlowingLava(GameTestHelper test) {
        var level = test.getLevel();
        var station = plant(test);
        station.tryInsertRod(new ItemStack(ModItems.HEAT_ROD.get()));
        var scanner = new LavaScanner();
        var flowing = Blocks.LAVA.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 3);
        test.setBlock(PLANT.below(), flowing);
        test.setBlock(PLANT.east().below(), Blocks.LAVA);
        var high = station.getBlockPos().atY(level.getMaxBuildHeight() - 1);
        int found = scanner.scan(level, high, station);
        test.assertTrue(found == 1 && test.getBlockState(PLANT.below()) == flowing, "Wrong lava type extracted");
        test.assertBlockPresent(Blocks.AIR, PLANT.east().below());
        test.assertTrue(scanner.lastReads() <= LavaScanner.BLOCK_LIMIT, "Scan budget exceeded");
        test.assertTrue(scanner.lastReads() < 8 * (high.getY() - level.getMinBuildHeight()), "Empty sections not skipped");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void bottleReturnsGlass(GameTestHelper test) {
        var user = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "BottleTest"));
        var ability = user.getData(ModAttachments.NITROGEN_ABILITY.get());
        ability.setLevel(1);
        var stack = new ItemStack(ModItems.LIQUID_NITROGEN_BOTTLE.get());
        user.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var result = stack.use(test.getLevel(), user, InteractionHand.MAIN_HAND);
        test.assertTrue(result.getObject().is(Items.GLASS_BOTTLE) && ability.getNitrogen() == 30,
                "Bottle return or refill failed");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void optionalEnergyCube(GameTestHelper test) {
        var station = plant(test);
        var level = test.getLevel();
        var router = new WirelessEnergy();
        var pos = test.absolutePos(GENERATOR);
        if (MekanismCompat.isLoaded()) {
            var cube = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanism:basic_energy_cube"));
            test.setBlock(GENERATOR, cube);
            // setBlock 不执行 BlockItem 的组件初始化。还原物品自带的默认输入面配置。
            var entity = test.getBlockEntity(GENERATOR);
            entity.applyComponentsFromItemStack(new ItemStack(cube));
            entity.setChanged();
            var storage = EnergyHelper.findAny(level, pos);
            test.assertTrue(storage != null, "No FE capability on energy cube");
            int before = storage.getEnergyStored();
            int sent = router.distribute(level, station.getBlockPos(), List.of(pos), 100);
            test.assertTrue(sent > 0 && sent <= 100 && storage.getEnergyStored() - before == sent,
                    "Energy cube accounting mismatch: " + sent);
        } else {
            test.setBlock(GENERATOR, Blocks.STONE);
            test.assertTrue(router.distribute(level, station.getBlockPos(), List.of(pos), 100) == 0,
                    "Non-device accepted power");
        }
        test.succeed();
    }
}
