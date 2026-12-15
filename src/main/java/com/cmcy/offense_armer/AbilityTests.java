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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.InteractionHand;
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
        a.consumeNitrogen(0.01f);
        test.assertTrue(a.sync.shouldSend(a, 2), "First drop from full was delayed");
        a.sync.record(a, 2);
        a.consumeNitrogen(1);
        test.assertTrue(!a.sync.shouldSend(a, 3) && a.sync.shouldSend(a, 6), "HUD throttle");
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
            test.assertTrue(mob.getTicksFrozen() >= 20 && mob.getTicksFrozen() <= 32, "Overlapping fields stacked");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 160)
    public static void fieldSlowsAndReleases(GameTestHelper test) {
        var user = player(test);
        test.setBlock(CENTER.below(), Blocks.STONE);
        test.setBlock(CENTER.above(2), Blocks.STONE);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, CENTER);
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        double normal = speed.getValue();
        var edge = test.spawnWithNoFreeWill(EntityType.CREEPER, CENTER.west());
        edge.setNoGravity(true);
        edge.setPos(user.position().add(0, 0, Config.cryoRadius + 0.05));
        AbilityEffects.applyCryoField(user);
        test.assertTrue(!edge.hasEffect(FreezingEffect.FREEZING), "Field exceeded configured radius");
        edge.setPos(user.position().add(0, 0, Config.cryoRadius - 0.05));
        AbilityEffects.applyCryoField(user);
        test.assertTrue(edge.hasEffect(FreezingEffect.FREEZING), "Field shorter than configured radius");
        edge.discard();
        test.assertTrue(Math.abs(speed.getValue() / normal - 0.55) < 0.001, "Field did not slow immediately");
        for (int t = 10; t <= 30; t += 10) {
            test.runAtTickTime(t, () -> AbilityEffects.applyCryoField(user));
        }
        test.runAtTickTime(38, () -> test.assertTrue(mob.isFullyFrozen(), "Field failed to freeze a zombie"));
        test.runAtTickTime(125, () -> {
            test.assertTrue(!mob.hasEffect(FreezingEffect.FREEZING) && mob.getTicksFrozen() == 0
                    && Math.abs(speed.getValue() - normal) < 0.0001, "Field left a speed modifier");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 120)
    public static void grenadeHitsGround(GameTestHelper test) {
        var user = player(test);
        // 模板是 7×5×7，留出半径外对照组的空间，避免它卡进外围屏障。
        BlockPos impact = CENTER.north().west();
        test.setBlock(impact.below(), Blocks.STONE);
        user.setPos(test.absolutePos(impact).getCenter());
        user.setXRot(90);
        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NITROGEN_GRENADE.get(), 2));
        var near = test.spawnWithNoFreeWill(EntityType.CREEPER, impact.east(2));
        var far = test.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(6, 2, 6));
        var pet = test.spawnWithNoFreeWill(EntityType.WOLF, CENTER.west(2));
        pet.setNoGravity(true);
        pet.setOwnerUUID(user.getUUID());
        pet.setTame(true, true);
        near.setNoGravity(true);
        far.setNoGravity(true);
        var speed = near.getAttribute(Attributes.MOVEMENT_SPEED);
        double normal = speed.getValue();
        ModItems.NITROGEN_GRENADE.get().use(test.getLevel(), user, InteractionHand.MAIN_HAND);
        test.assertTrue(user.getCooldowns().isOnCooldown(ModItems.NITROGEN_GRENADE.get()), "No cooldown");
        ModItems.NITROGEN_GRENADE.get().use(test.getLevel(), user, InteractionHand.MAIN_HAND);
        test.assertTrue(user.getMainHandItem().getCount() == 1, "Second throw during cooldown");
        float petHealth = pet.getHealth();
        float farHealth = far.getHealth();
        test.runAtTickTime(6, () -> {
            var effect = near.getEffect(FreezingEffect.FREEZING);
            test.assertTrue(effect != null && effect.getAmplifier() == FreezingEffect.SPLASH
                    && effect.getDuration() > 70, "Missing splash effect");
            test.assertTrue(near.getHealth() == near.getMaxHealth() - 4, "Wrong splash damage");
            test.assertTrue(far.getHealth() == farHealth && pet.getHealth() == petHealth,
                    "Unexpected health change: far " + farHealth + " -> " + far.getHealth()
                    + ", pet " + petHealth + " -> " + pet.getHealth() + ", sources "
                    + far.getLastDamageSource() + ", " + pet.getLastDamageSource());
            test.assertTrue(!far.hasEffect(FreezingEffect.FREEZING), "Splash exceeded its radius");
            test.assertTrue(!pet.hasEffect(FreezingEffect.FREEZING), "Splash hit owner's wolf");
            AbilityEffects.applyCryoField(user);
            test.assertTrue(speed.getValue() <= 0.351 * normal, "Field overwrote stronger splash");
            test.assertBlockPresent(Blocks.STONE, impact.below());
        });
        test.runAtTickTime(25, () -> test.assertTrue(near.isFullyFrozen(), "No flash freeze"));
        test.runAtTickTime(88, () -> {
            test.assertTrue(!near.hasEffect(FreezingEffect.FREEZING), "Splash did not expire");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public static void grenadeHitsEntity(GameTestHelper test) {
        var user = player(test);
        var mob = test.spawnWithNoFreeWill(EntityType.CREEPER, CENTER.north(2));
        mob.setNoGravity(true);
        var grenade = new NitrogenGrenade(test.getLevel(), user);
        grenade.setPos(user.position().add(0, 0.3, 0));
        grenade.setDeltaMovement(0, 0, -1);
        test.getLevel().addFreshEntity(grenade);
        test.runAtTickTime(5, () -> {
            test.assertTrue(grenade.isRemoved() && mob.hasEffect(FreezingEffect.FREEZING), "Missed entity collision");
            test.assertTrue(mob.getHealth() == mob.getMaxHealth() - 4, "Wrong direct hit damage");
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        });
        test.runAtTickTime(9, () -> {
            var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            test.assertTrue(speed.getValue() >= speed.getBaseValue() * 0.85, "Leather did not suppress chill");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public static void splashReturnsToField(GameTestHelper test) {
        var user = player(test);
        var mob = test.spawnWithNoFreeWill(EntityType.CREEPER, CENTER);
        mob.setNoGravity(true);
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        double normal = speed.getValue();
        mob.addEffect(new MobEffectInstance(FreezingEffect.FREEZING, 5, FreezingEffect.SPLASH));
        AbilityEffects.applyCryoField(user);
        test.assertTrue(Math.abs(speed.getValue() / normal - 0.35) < 0.001, "Weak refresh reduced splash");
        test.runAtTickTime(9, () -> {
            var current = mob.getEffect(FreezingEffect.FREEZING);
            test.assertTrue(current != null && current.getAmplifier() == FreezingEffect.FIELD,
                    "Field missing after splash");
            test.assertTrue(Math.abs(speed.getValue() / normal - 0.55) < 0.001, "Wrong speed after splash");
            mob.removeEffect(FreezingEffect.FREEZING);
            test.assertTrue(Math.abs(speed.getValue() - normal) < 0.0001, "Cleansing left a modifier");
            test.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public static void gaugeEndpoints(GameTestHelper test) {
        test.assertTrue(NitrogenGauge.pixels(100, 100, 100) == 96, "Not full");
        test.assertTrue(NitrogenGauge.pixels(100, 99.99f, 100) == 95, "Invisible first drop");
        test.assertTrue(NitrogenGauge.pixels(50, 50, 100) == 48, "Half mark");
        test.assertTrue(NitrogenGauge.pixels(0, 0.001f, 300) == 1, "Hidden last drop");
        test.assertTrue(NitrogenGauge.pixels(0.1f, 0, 100) == 0, "Phantom nitrogen");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void burstPoseAndSync(GameTestHelper test) {
        var pose = new BurstPose();
        pose.set(true, 5);
        test.assertTrue(pose.amount(5, 0) == 0 && pose.amount(7, 0) == 0.5f, "Glide transition");
        pose.set(true, 7);
        test.assertTrue(pose.amount(9, 0) == 1, "Repeated packet restarted pose");
        pose.set(false, 9);
        test.assertTrue(pose.amount(13, 0) == 0, "Pose never cleared");
        var ability = new NitrogenAbility(5, 80, true);
        ability.sync.record(ability, 1);
        ability.setBursting(true);
        ability.setGliding(true);
        test.assertTrue(ability.sync.shellChanged(ability), "Missing remote glide");
        ability.sync.record(ability, 2);
        ability.setBursting(false);
        test.assertTrue(!ability.isGliding() && ability.sync.shellChanged(ability), "Missing glide exit");
        test.succeed();
    }
}
