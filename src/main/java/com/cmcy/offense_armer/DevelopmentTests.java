package com.cmcy.offense_armer;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.cmcy.offense_armer.DevelopmentProgress.Skill;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Offense_armer.MODID)
@PrefixGameTestTemplate(false)
public class DevelopmentTests {
    private static FakePlayer player(GameTestHelper test) {
        var user = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "CardTest"));
        user.setPos(test.absolutePos(new BlockPos(2, 2, 2)).getCenter());
        return user;
    }

    @GameTest(template = "test_empty")
    public static void legacyProgress(GameTestHelper test) {
        CompoundTag old = new CompoundTag();
        old.putInt("level", 5);
        old.putFloat("nitrogen", 58.25f);
        old.putBoolean("active", true);
        var first = NitrogenAbility.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        var second = NitrogenAbility.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        test.assertTrue(first.getLevel() == 5 && first.getNitrogen() == 58.25f && first.isActive(), "Save changed");
        first.progress().readArchive(1);
        first.progress().practice(Skill.GUARD, 1, null);
        test.assertTrue(second.progress().mastery() == 0 && second.progress().archives() == 0, "Shared defaults");
        var saved = NitrogenAbility.CODEC.encodeStart(NbtOps.INSTANCE, first).getOrThrow();
        var copy = NitrogenAbility.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        test.assertTrue(copy.progress().mastery() == 9 && copy.progress().archives() == 1
                && copy.progress().skills() == Skill.GUARD.flag, "Lost training or archive");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void milestoneChat(GameTestHelper test) {
        var messages=new java.util.ArrayList<String>();
        var user=new FakePlayer(test.getLevel(),new GameProfile(UUID.randomUUID(),"TrainingChat")) {
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component text) {
                messages.add(text.getString());
            }
        };
        var ability = new NitrogenAbility(2,80,true);
        ability.setActive(true);
        user.setGameMode(GameType.SURVIVAL);
        messages.clear();
        AbilityTraining.award(user,ability,Skill.GUARD,UUID.randomUUID());
        test.assertTrue(messages.isEmpty(),"Lower-level skill triggered an alert");
        AbilityTraining.award(user,ability,Skill.INTERCEPT,UUID.randomUUID());
        test.assertTrue(messages.size()==1,"First completion missing");
        long now=user.level().getGameTime();
        for (int i=0;i<10;i++) {
            ability.progress().practice(Skill.INTERCEPT,now-700,UUID.randomUUID());
            AbilityTraining.award(user,ability,Skill.INTERCEPT,UUID.randomUUID());
        }
        test.assertTrue(ability.progress().mastery()==100 && messages.size()==2,"Unexpected repeat or missing max alert");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void currentStageOnly(GameTestHelper test) {
        test.assertTrue(Skill.current(0)==null && Skill.current(5)==null, "Training outside active levels");
        for (var skill : Skill.values()) {
            test.assertTrue(Skill.current(skill.level)==skill,"Incorrect stage assignment");
        }
        var p=new DevelopmentProgress();
        p.travel(13.5);
        p.travel(14);
        test.assertTrue(p.flightBlocks()==27,"Flight counter");
        p.resetStage();
        test.assertTrue(p.flightBlocks()==0,"Old counter");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void trainingGates(GameTestHelper test) {
        var ability = new NitrogenAbility(0, 80, false);
        test.assertTrue(ability.tryDevelop(1) && !ability.tryDevelop(2) && !ability.tryDevelop(3), "Skipped gate");
        var progress = ability.progress();
        progress.readArchive(1);
        UUID source = UUID.randomUUID();
        test.assertTrue(progress.practice(Skill.GUARD, 1, source) == 9
                && progress.practice(Skill.GUARD, 70, UUID.randomUUID()) == 0
                && progress.practice(Skill.GUARD, 90, source) == 0
                && progress.practice(Skill.GUARD, 90, UUID.randomUUID()) == 2, "Repeat scoring");
        for (int t = 700; t < 30000; t += 600) progress.practice(Skill.GUARD, t, source);
        test.assertTrue(progress.mastery() == 100 && ability.efficiencyPercent() == 10, "Mastery cap");
        ability.setActive(true);
        ability.settleTick(false);
        test.assertTrue(Math.abs(ability.getNitrogen() - 79.91f) < 0.0001, "Wrong upkeep");
        test.assertTrue(ability.tryDevelop(2) && !ability.tryDevelop(3) && progress.mastery() == 0
                && progress.skills() == 0 && progress.archives() == 1, "Wrong reset");
        for (int t = 0; t < 20000; t += 600) progress.practice(Skill.INTERCEPT, t, source);
        test.assertTrue(ability.tryDevelop(3) && ability.tryDevelop(4) && ability.tryDevelop(5)
                && !ability.tryDevelop(6), "Unexpected late-game gate");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void guardAndInterception(GameTestHelper test) {
        var user = player(test);
        var ability = user.getData(ModAttachments.NITROGEN_ABILITY.get());
        ability.setLevel(2);
        ability.setNitrogen(85);
        var enemy = test.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(4, 2, 4));
        var hit = new LivingIncomingDamageEvent(user, new DamageContainer(user.damageSources().mobAttack(enemy), 2));
        CombatHandler.onDamage(hit);
        test.assertTrue(ability.progress().mastery() == 0, "Inactive armor trained");
        ability.setActive(true);
        for (int i = 0; i < 40; i++) ability.settleTick(false);
        test.assertTrue(ability.progress().mastery() == 0, "Idle training");
        CombatHandler.onDamage(hit);
        test.assertTrue(ability.progress().mastery() == 9, "Missing guard");
        var projectile = new Snowball(test.getLevel(), enemy);
        CombatHandler.onProjectileImpact(new ProjectileImpactEvent(projectile, new EntityHitResult(user)));
        test.assertTrue(projectile.isRemoved() && ability.progress().mastery() == 20, "Missing interception");
        var own = new Snowball(test.getLevel(), user);
        CombatHandler.onProjectileImpact(new ProjectileImpactEvent(own, new EntityHitResult(user)));
        test.assertTrue(ability.progress().mastery() == 20, "Self-training");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void movementTraining(GameTestHelper test) {
        var user = player(test);
        var ability = user.getData(ModAttachments.NITROGEN_ABILITY.get());
        ability.setLevel(4);
        ability.setNitrogen(85);
        ability.setActive(true);
        var fall = user.damageSources().fall();
        CombatHandler.onDamage(new LivingIncomingDamageEvent(user, new DamageContainer(fall, 1)));
        test.assertTrue(ability.progress().mastery() == 0, "Small fall");
        CombatHandler.onDamage(new LivingIncomingDamageEvent(user, new DamageContainer(fall, 4)));
        test.assertTrue(ability.progress().mastery() == 10, "No cushion");
        user.getAbilities().flying = true;
        FlightController.handleFlight(user, ability);
        for (int i = 0; i < 48; i++) {
            user.setPos(user.position().add(0, 1, 0));
            FlightController.handleFlight(user, ability);
        }
        test.assertTrue(ability.progress().mastery() == 19, "No travel");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void cardOwnership(GameTestHelper test) {
        var first = player(test);
        var other = player(test);
        var a = first.getData(ModAttachments.NITROGEN_ABILITY.get());
        a.setLevel(4);
        a.progress().practice(Skill.CUSHION, 1, null);
        var stack = new ItemStack(ModItems.MEMORY_CARD.get());
        first.setItemInHand(InteractionHand.OFF_HAND, stack);
        var menu = new TerminalMenu(1, first.getInventory(), InteractionHand.OFF_HAND);
        test.assertTrue(menu.level() == 4 && !menu.clickMenuButton(first, TerminalMenu.READ), "Read empty card");
        test.assertTrue(MemoryCardItem.writeDarkMay(stack) && !MemoryCardItem.writeDarkMay(stack), "Overwrote card");
        test.assertTrue(!menu.clickMenuButton(other, TerminalMenu.READ)
                && !menu.clickMenuButton(first, 42) && menu.clickMenuButton(first, TerminalMenu.READ), "Owner check");
        var registry = test.getLevel().registryAccess();
        var copy = ItemStack.parseOptional(registry, (CompoundTag) stack.save(registry));
        test.assertTrue(copy.hasCraftingRemainingItem() && MemoryCardItem.data(copy.getCraftingRemainingItem()) == 1,
                "Lost blueprint on disk or crafting");
        first.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        test.assertTrue(!menu.stillValid(first) && !menu.clickMenuButton(first, TerminalMenu.READ), "Stale card");
        other.setItemInHand(InteractionHand.MAIN_HAND, copy);
        var shared = new TerminalMenu(2, other.getInventory(), InteractionHand.MAIN_HAND);
        test.assertTrue(shared.research() == 1 && shared.level() == 0 && shared.mastery() == 0
                && shared.archives() == 0 && a.progress().archives() == 1, "Card transferred private progress");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void noPotionBypass(GameTestHelper test) {
        var user = player(test);
        var ability = user.getData(ModAttachments.NITROGEN_ABILITY.get());
        ability.setLevel(1);
        for (int tick = 0; tick < 20000; tick += 600) ability.progress().practice(Skill.GUARD, tick, null);
        test.assertTrue(ability.progress().mastery() == 100, "Training setup failed");
        var stack = new ItemStack(ModItems.ABILITY_POTION_2.get());
        user.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(test.getLevel(), user, InteractionHand.MAIN_HAND);
        test.assertTrue(ability.getLevel() == 1 && stack.getCount() == 1, "Bypass or lost potion");
        test.assertTrue(!MemoryCardItem.writeDarkMay(new ItemStack(Items.PAPER)), "Non-card accepted");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void creativeDeveloperOnly(GameTestHelper test) {
        for (int i = 1; i <= 5; i++) {
            var id = ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "ability_potion_" + i);
            var unlock = id.withPrefix("recipes/misc/");
            test.assertTrue(test.getLevel().getRecipeManager().byKey(id).isEmpty(), "Potion recipe present");
            test.assertTrue(test.getLevel().getServer().getAdvancements().get(unlock) == null, "Orphaned recipe unlock");
        }
        var user = player(test);
        user.setGameMode(GameType.CREATIVE);
        var stack = new ItemStack(ModItems.ABILITY_POTION_5.get());
        user.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(test.getLevel(), user, InteractionHand.MAIN_HAND);
        var ability = user.getData(ModAttachments.NITROGEN_ABILITY.get());
        test.assertTrue(ability.getLevel() == 5 && ability.getNitrogen() == ability.getMaxNitrogen()
                && stack.getCount() == 1, "Creative level shortcut failed");
        test.succeed();
    }
}
