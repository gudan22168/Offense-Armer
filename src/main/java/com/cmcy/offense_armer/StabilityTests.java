package com.cmcy.offense_armer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Offense_armer.MODID)
@PrefixGameTestTemplate(false)
public class StabilityTests {
    private static final BlockPos CENTER = new BlockPos(3, 2, 3);

    @GameTest(template = "test_empty")
    public static void flightSkipsTeleport(GameTestHelper test) {
        var ability = new NitrogenAbility(5, 100, true);
        var start = new Vec3(1, 70, 2);
        test.assertTrue(ability.updateFlightPosition(start).equals(Vec3.ZERO), "Unexpected launch movement");
        test.assertTrue(ability.updateTrailPosition(start).equals(Vec3.ZERO), "Stale trail");
        var end = start.add(40, 0, 0);
        test.assertTrue(ability.updateFlightPosition(end).equals(Vec3.ZERO), "Teleport triggered burst");
        test.assertTrue(ability.updateTrailPosition(end).equals(Vec3.ZERO), "Teleport left a trail");
        var step = new Vec3(0, -1, 0.5);
        test.assertTrue(ability.updateFlightPosition(end.add(step)).equals(step), "Flight direction lost");
        test.assertTrue(ability.updateTrailPosition(end.add(step)).equals(step), "Trail direction lost");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void plantRemovalAndRodChange(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absolutePos(CENTER);
        var block = ModBlocks.GEOTHERMAL_PLANT.get();
        var state = block.defaultBlockState();
        test.setBlock(CENTER, state);
        block.setPlacedBy(level, origin, state, null, ItemStack.EMPTY);
        GeothermalPlantBlockEntity plant = test.getBlockEntity(CENTER);
        plant.tryInsertRod(new ItemStack(ModItems.HEAT_ROD.get()));
        GeothermalPlantBlock.setRodState(level, origin, true);
        test.assertTrue(level.getBlockEntity(origin) == plant, "Rod update replaced the plant");
        test.assertItemEntityNotPresent(ModItems.HEAT_ROD.get());
        level.destroyBlock(origin.south().east(), true);
        for (BlockPos pos : BlockPos.betweenClosed(CENTER, CENTER.south().east())) {
            test.assertBlockPresent(Blocks.AIR, pos);
        }
        test.assertItemEntityCountIs(block.asItem(), CENTER, 2.5, 1);
        test.assertItemEntityCountIs(ModItems.HEAT_ROD.get(), CENTER, 2.5, 1);
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void generatorMenuInvalidation(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absolutePos(CENTER);
        var block = ModBlocks.NITROGEN_GENERATOR.get();
        var state = block.defaultBlockState().setValue(NitrogenGeneratorBlock.FACING, Direction.NORTH);
        test.setBlock(CENTER, state);
        block.setPlacedBy(level, origin, state, null, ItemStack.EMPTY);
        NitrogenGeneratorBlockEntity machine = test.getBlockEntity(CENTER.east());
        var user = test.makeMockPlayer(GameType.SURVIVAL);
        user.setPos(origin.getCenter());
        var menu = new NitrogenGeneratorMenu(1, user.getInventory(), machine);
        test.assertTrue(menu.stillValid(user), "Nearby machine rejected its own menu");
        menu.getSlot(0).set(new ItemStack(ModItems.CARBON_SIEVE.get()));
        user.setPos(origin.east(16).getCenter());
        test.assertTrue(!menu.stillValid(user), "Distant menu is still valid");
        user.setPos(origin.getCenter());
        level.destroyBlock(origin, true);
        test.assertTrue(!menu.stillValid(user), "Removed machine accepted a stale menu");
        test.assertBlockPresent(Blocks.AIR, CENTER.east());
        test.assertItemEntityCountIs(ModItems.CARBON_SIEVE.get(), CENTER, 2.5, 1);
        test.assertItemEntityCountIs(block.asItem(), CENTER, 2.5, 1);
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void plantAccessAndReplacement(GameTestHelper test) {
        var block = ModBlocks.GEOTHERMAL_PLANT.get();
        test.setBlock(CENTER, block);
        GeothermalPlantBlockEntity plant = test.getBlockEntity(CENTER);
        var user = test.makeMockPlayer(GameType.SURVIVAL);
        user.setPos(test.absolutePos(CENTER).getCenter());
        plant.setOwner(user);
        var menu = new GeothermalPlantMenu(1, user.getInventory(), plant);
        test.assertTrue(menu.stillValid(user), "Owner denied");
        var other = test.makeMockPlayer(GameType.SURVIVAL);
        test.assertTrue(!plant.canManage(other), "Non-owner allowed");
        var saved = plant.saveWithoutMetadata(test.getLevel().registryAccess());
        plant.setOwner(other);
        plant.loadWithComponents(saved, test.getLevel().registryAccess());
        test.assertTrue(plant.canManage(user) && !plant.canManage(other), "Owner changed after reload");
        test.setBlock(CENTER, Blocks.AIR);
        test.setBlock(CENTER, block);
        test.assertTrue(!menu.stillValid(user), "Stale menu matched a new plant");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void linkerSelectsMaster(GameTestHelper test) {
        var block = ModBlocks.GEOTHERMAL_PLANT.get();
        var origin = test.absolutePos(CENTER);
        var user = test.makeMockPlayer(GameType.SURVIVAL);
        test.setBlock(CENTER, block);
        block.setPlacedBy(test.getLevel(), origin, block.defaultBlockState(), user, ItemStack.EMPTY);
        var linker = new ItemStack(ModItems.POWER_LINKER.get());
        user.setItemInHand(InteractionHand.MAIN_HAND, linker);
        test.useBlock(CENTER.east(), user);
        test.assertTrue(origin.equals(PowerLinkerItem.getSelectedPlant(linker, test.getLevel())),
                "Linker did not select the master");
        test.assertTrue(PowerLinkerItem.getSelectedPlant(linker, test.getLevel().getServer().getLevel(
                net.minecraft.world.level.Level.NETHER)) == null, "Linker crossed dimensions");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void lastRodUseStopsScan(GameTestHelper test) {
        test.setBlock(CENTER, ModBlocks.GEOTHERMAL_PLANT.get());
        GeothermalPlantBlockEntity plant = test.getBlockEntity(CENTER);
        var rod = new ItemStack(ModItems.HEAT_ROD.get());
        rod.setDamageValue(rod.getMaxDamage() - 1);
        plant.tryInsertRod(rod);
        test.setBlock(CENTER.below().west(), Blocks.LAVA);
        test.setBlock(CENTER.below().east(), Blocks.LAVA);
        int previousRadius = Config.geoRadius;
        try {
            Config.geoRadius = 1;
            plant.scanAndExtract(test.getLevel(), test.absolutePos(CENTER));
        } finally {
            Config.geoRadius = previousRadius;
        }
        test.assertTrue(plant.getInventory().isEmpty(), "Rod did not break");
        test.assertTrue(plant.getData().get(2) == 1, "Mined after rod broke");
        test.assertTrue(plant.getData().get(5) == Config.geoBurnTicks, "Incorrect fuel credit");
        test.assertBlockPresent(Blocks.LAVA, CENTER.below().east());
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void hoveringDoesNotBreakTerrain(GameTestHelper test) {
        var user = FakePlayerFactory.getMinecraft(test.getLevel());
        var previous = user.position();
        var abilities = user.getAbilities();
        boolean flying = abilities.flying;
        boolean shifting = user.isShiftKeyDown();
        boolean mayfly = abilities.mayfly;
        float speed = abilities.getFlyingSpeed();
        var ability = new NitrogenAbility(5, 100, true);
        try {
            ability.setBursting(true);
            abilities.flying = true;
            abilities.mayfly = true;
            user.setPos(test.absolutePos(CENTER).getCenter());
            test.setBlock(CENTER.below(), Blocks.STONE);
            FlightController.handleFlight(user, ability);
            FlightController.handleFlight(user, ability);
            test.assertBlockPresent(Blocks.STONE, CENTER.below());
            user.setPos(user.position().add(0.015, -0.01, 0.02));
            FlightController.handleFlight(user, ability);
            test.assertBlockPresent(Blocks.STONE, CENTER.below());
            user.setShiftKeyDown(true);
            FlightController.handleFlight(user, ability);
            test.assertBlockPresent(Blocks.STONE, CENTER.below());
            user.setPos(user.position().add(0, 0, 0.2));
            FlightController.handleFlight(user, ability);
            test.assertBlockPresent(Blocks.STONE, CENTER.below());
            user.setPos(user.position().add(0, -0.15, 0));
            FlightController.handleFlight(user, ability);
            test.assertBlockPresent(Blocks.AIR, CENTER.below());
            test.assertTrue(!ability.isGliding(), "Drilling triggered glide");
            user.setShiftKeyDown(false);
            test.setBlock(CENTER.below(), Blocks.STONE);
            var forward = net.minecraft.world.phys.Vec3.directionFromRotation(0, user.getYRot()).scale(0.1);
            user.setPos(user.position().add(forward));
            FlightController.handleFlight(user, ability);
            test.assertBlockPresent(Blocks.AIR, CENTER.below());
            test.assertTrue(ability.isGliding(), "No glide moving forward");
            FlightController.handleFlight(user, ability);
            test.assertTrue(!ability.isGliding(), "Hovered in glide");
            test.succeed();
        } finally {
            FlightController.cleanupFlight(user, ability);
            user.setPos(previous);
            abilities.flying = flying;
            user.setShiftKeyDown(shifting);
            abilities.mayfly = mayfly;
            abilities.setFlyingSpeed(speed);
        }
    }

    @GameTest(template = "test_empty")
    public static void burstPreservesMachines(GameTestHelper test) {
        var user = FakePlayerFactory.getMinecraft(test.getLevel());
        var previous = user.position();
        try {
            user.setPos(test.absolutePos(CENTER).getCenter());
            test.setBlock(CENTER, Blocks.STONE);
            test.setBlock(CENTER.north(), Blocks.CHEST);
            test.setBlock(CENTER.east(), ModBlocks.GEOTHERMAL_PLANT.get());
            var plant = test.getBlockEntity(CENTER.east());
            FlightController.breakBlocksInPath(user);
            test.assertBlockPresent(Blocks.AIR, CENTER);
            test.assertBlockPresent(Blocks.CHEST, CENTER.north());
            test.assertTrue(test.getBlockEntity(CENTER.east()) == plant, "Plant was destroyed");
            test.succeed();
        } finally {
            user.setPos(previous);
        }
    }

    @GameTest(template = "test_empty")
    public static void cryoPreservesWaterloggedBlocks(GameTestHelper test) {
        var user = FakePlayerFactory.getMinecraft(test.getLevel());
        var previous = user.position();
        try {
            user.setPos(test.absolutePos(CENTER).getCenter());
            test.setBlock(CENTER, Blocks.WATER);
            test.setBlock(CENTER.east(), Blocks.OAK_SLAB.defaultBlockState()
                    .setValue(BlockStateProperties.WATERLOGGED, true));
            test.setBlock(CENTER.west(), Blocks.CHEST.defaultBlockState()
                    .setValue(BlockStateProperties.WATERLOGGED, true));
            var chest = test.getBlockEntity(CENTER.west());
            AbilityEffects.applyCryoField(user);
            test.assertBlockPresent(Blocks.FROSTED_ICE, CENTER);
            test.assertBlockPresent(Blocks.OAK_SLAB, CENTER.east());
            test.assertTrue(chest == test.getBlockEntity(CENTER.west()), "Chest was replaced");
            test.succeed();
        } finally {
            user.setPos(previous);
        }
    }
}
