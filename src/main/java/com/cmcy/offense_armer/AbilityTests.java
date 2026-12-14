package com.cmcy.offense_armer;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Offense_armer.MODID)
@PrefixGameTestTemplate(false)
public class AbilityTests {
    private static final BlockPos CENTER = new BlockPos(3, 2, 3);

    private static FakePlayer player(GameTestHelper test) {
        var user = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "ArmorTest"));
        user.setPos(test.absolutePos(CENTER).getCenter());
        return user;
    }

    @GameTest(template = "test_empty")
    public static void flightEndsOnDowngrade(GameTestHelper test) {
        var user = player(test);
        var ability = new NitrogenAbility(5, 100, true);
        user.getAbilities().setFlyingSpeed(0.075f);
        FlightController.reconcile(user, ability);
        test.assertTrue(user.mayFly(), "No flight granted");
        user.getAbilities().flying = true;
        ability.setBursting(true);
        FlightController.handleFlight(user, ability);
        test.assertTrue(user.getAbilities().getFlyingSpeed() == (float) Config.burstFlightSpeed, "Burst speed");
        ability.setLevel(3);
        FlightController.reconcile(user, ability);
        test.assertTrue(!user.mayFly() && !user.getAbilities().flying && !ability.isBursting(), "Flight left active");
        test.assertTrue(user.getAbilities().getFlyingSpeed() == 0.075f, "Lost original speed");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void otherFlightRemains(GameTestHelper test) {
        var user = player(test);
        var flight = user.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        var external = new AttributeModifier(ResourceLocation.fromNamespaceAndPath("test", "other_flight"),
                1.0, AttributeModifier.Operation.ADD_VALUE);
        flight.addTransientModifier(external);
        var ability = new NitrogenAbility(5, 100, true);
        user.getAbilities().flying = true;
        FlightController.reconcile(user, ability);
        user.getAbilities().setFlyingSpeed(0.08f);
        ability.setActive(false);
        FlightController.reconcile(user, ability);
        test.assertTrue(user.mayFly() && user.getAbilities().flying && flight.hasModifier(external.id()),
                "Other flight source was revoked");
        test.assertTrue(user.getAbilities().getFlyingSpeed() == 0.08f, "Other speed overwritten");
        flight.removeModifier(external.id());
        test.assertTrue(!user.mayFly(), "Armor flight leaked");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void refillAndConsumption(GameTestHelper test) {
        test.setBlock(CENTER, ModBlocks.NITROGEN_GENERATOR.get().defaultBlockState()
                .setValue(NitrogenGeneratorBlock.PART, NitrogenGeneratorBlock.Part.RIGHT));
        NitrogenGeneratorBlockEntity be = test.getBlockEntity(CENTER);
        be.getData().set(2, 23);
        var ability = new NitrogenAbility();
        test.assertTrue(!be.refill(ability) && ability.refillBudget(10, 50) == 0, "Lv0 drained a machine");
        ability.setLevel(5);
        test.assertTrue(be.refill(ability) && be.getNitrogen() == 0 && ability.getNitrogen() == 1.15f, "Partial refill");
        ability.setNitrogen(99f);
        test.assertTrue(ability.refillBudget(10, 50) == 10, "Over-drain near full");
        be.getData().set(2, 5);
        ability.setNitrogen(99.99f);
        test.assertTrue(be.refill(ability) && be.getNitrogen() == 4 && ability.getNitrogen() == 100f, "Free top-up");
        ability.setActive(true);
        ability.setBursting(true);
        ability.settleTick(true);
        test.assertTrue(Math.abs(ability.getNitrogen() - 99.82f) < 0.0001, "Burst settlement");
        ability.setNitrogen(0.12f);
        ability.settleTick(true);
        test.assertTrue(ability.getNitrogen() == 0, "Negative nitrogen");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void privateHudAndShell(GameTestHelper test) {
        var a = new NitrogenAbility(5, 100, true);
        var b = new NitrogenAbility(4, 100, false);
        a.sync.record(a, 1);
        b.sync.record(b, 1);
        test.assertTrue(!a.sync.shouldSend(a, 21), "Unchanged HUD sent again");
        a.consumeNitrogen(1);
        test.assertTrue(!a.sync.shouldSend(a, 2) && a.sync.shouldSend(a, 5), "HUD throttle");
        test.assertTrue(!a.sync.shellChanged(a), "Private numbers caused an observer update");
        a.setActive(false);
        test.assertTrue(a.sync.shouldSend(a, 2) && a.sync.shellChanged(a) && !b.sync.shellChanged(b), "Toggle delayed");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void chemicalTransferLimit(GameTestHelper test) {
        var user = player(test);
        var ability = new NitrogenAbility(5, 100, true);
        for (int i = 0; i < 10; i++) {
            ability.settleTick(false);
        }
        long surplus = ability.takeSurplusMb();
        if (!MekanismCompat.isLoaded()) {
            test.assertTrue(surplus == 0 && MekanismCompat.drainNitrogen(user, 10) == 0, "Missing Mekanism");
        } else {
            test.assertTrue(surplus == 2 && ability.takeSurplusMb() == 0, "Incorrect overflow conversion");
            var tank = BuiltInRegistries.ITEM.get(ResourceLocation.parse("mekanism:basic_chemical_tank"));
            var first = new ItemStack(tank);
            var second = new ItemStack(tank);
            user.getInventory().setItem(0, first);
            MekanismCompat.reverseCharge(user, 3);
            user.getInventory().setItem(0, second);
            MekanismCompat.reverseCharge(user, 9);
            user.getInventory().setItem(0, first);
            user.getInventory().setItem(1, second);
            test.assertTrue(MekanismCompat.drainNitrogen(user, 10) == 10, "Two tanks exceeded budget");
            test.assertTrue(MekanismCompat.drainNitrogen(user, 10) == 2, "Incorrect gas left in tanks");
            MekanismCompat.reverseCharge(user, 7);
            test.assertTrue(MekanismCompat.drainNitrogen(user, 20) == 7, "Reverse charge duplicated gas");
        }
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void fireAndZombieProtection(GameTestHelper test) {
        var burning = test.spawnWithNoFreeWill(EntityType.CREEPER, CENTER);
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, CENTER.east());
        burning.setRemainingFireTicks(60);
        zombie.setNoGravity(true);
        test.setBlock(CENTER.east().above(2), Blocks.STONE);
        for (var mob : java.util.List.of(burning, zombie)) {
            mob.addEffect(new MobEffectInstance(FreezingEffect.FREEZING, 60));
        }
        test.runAtTickTime(10, () -> {
            test.assertTrue(burning.isOnFire() && burning.getTicksFrozen() == 0, "Fire did not prevent freezing");
            test.assertTrue(!zombie.isOnFire() && zombie.getTicksFrozen() == 0, "Zombie was frozen");
            burning.clearFire();
        });
        test.runAtTickTime(20, () -> {
            test.assertTrue(burning.getTicksFrozen() > 0, "Fire removed the entire effect");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 280)
    public static void freezingAndThaw(GameTestHelper test) {
        test.setBlock(CENTER.below(), Blocks.STONE);
        var mob = test.spawnWithNoFreeWill(EntityType.CREEPER, CENTER);
        float health = mob.getHealth();
        mob.addEffect(new MobEffectInstance(FreezingEffect.FREEZING, 180));
        test.runAtTickTime(60, () -> {
            test.assertTrue(mob.getTicksFrozen() >= 58 && mob.getTicksFrozen() <= 61, "Unexpected cold buildup: " + mob.getTicksFrozen());
            test.assertTrue(mob.getHealth() == health, "Frost damage too early");
        });
        test.runAtTickTime(170, () -> {
            test.assertTrue(mob.isFullyFrozen(), "Never reached full freeze");
            test.assertTrue(mob.getHealth() == health - 1, "Frost damage missing or doubled: " + mob.getHealth());
        });
        test.runAtTickTime(210, () -> test.assertTrue(mob.getTicksFrozen() > 0 && !mob.isFullyFrozen(), "No gradual thaw"));
        test.runAtTickTime(255, () -> {
            test.assertTrue(mob.getTicksFrozen() == 0, "Freeze remained after thaw");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public static void fieldRespectsProtection(GameTestHelper test) {
        var user = player(test);
        var mob = test.spawnWithNoFreeWill(EntityType.CREEPER, CENTER);
        var passive = test.spawnWithNoFreeWill(EntityType.COW, CENTER.west());
        var protectedMob = test.spawnWithNoFreeWill(EntityType.CREEPER, CENTER.east());
        protectedMob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        AbilityEffects.applyCryoField(user);
        AbilityEffects.applyCryoField(user);
        test.assertTrue(!passive.hasEffect(FreezingEffect.FREEZING), "Passive animal was affected");
        test.assertTrue(protectedMob.hasEffect(FreezingEffect.FREEZING), "Leather removed the effect");
        test.runAtTickTime(7, () -> {
            test.assertTrue(protectedMob.getTicksFrozen() == 0, "Leather failed");
            test.assertTrue(mob.getTicksFrozen() > 0 && mob.getTicksFrozen() <= 8, "Overlapping fields stacked");
            test.succeed();
        });
    }
}
