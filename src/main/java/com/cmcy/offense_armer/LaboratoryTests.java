package com.cmcy.offense_armer;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Offense_armer.MODID)
@PrefixGameTestTemplate(false)
public class LaboratoryTests {
    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, name);
    }

    private static void craft(GameTestHelper t, Item result, int count, int width, Item... items) {
        var input = CraftingInput.of(width, items.length / width, Arrays.stream(items).map(ItemStack::new).toList());
        var level = t.getLevel();
        var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        t.assertTrue(found.isPresent(), "Missing recipe " + result);
        var output = found.get().value().assemble(input, level.registryAccess());
        t.assertTrue(output.is(result) && output.getCount() == count, "Bad result " + output);
    }

    @GameTest(template = "test_empty")
    public static void labCrafting(GameTestHelper t) {
        var a = Items.AIR;
        var n = Items.IRON_NUGGET;
        var w = LabDecor.WALL.get().asItem();
        craft(t, w, 16, 3, a,n,a, n,Items.CALCITE,n, a,n,a);
        craft(t, LabDecor.COLUMN.get().asItem(), 1, 1, w,w);
        craft(t, LabDecor.LAMP.get().asItem(), 1, 2, w,Items.GLOWSTONE,w,a);
        craft(t, LabDecor.DOOR.get().asItem(), 3, 2, w,w,w,w,w,w);
        var level = t.getLevel();
        var cuts = level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING,
                new SingleRecipeInput(new ItemStack(w)), level);
        for (var block : List.of(LabDecor.PANEL, LabDecor.STRIPE, LabDecor.BASE, LabDecor.VENT, LabDecor.RIB,
                LabDecor.RAIL, LabDecor.FLOOR, LabDecor.STAIRS, LabDecor.SLAB)) {
            t.assertTrue(cuts.stream().anyMatch(c -> c.value().getResultItem(level.registryAccess())
                    .is(block.get().asItem())), "Missing cut " + block.getId());
        }
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void laboratoryWorldgen(GameTestHelper t) {
        var l = t.getLevel();
        var key = id("abandoned_lab");
        var registry = l.registryAccess();
        var structure = registry.registryOrThrow(Registries.STRUCTURE).get(key);
        var set = registry.registryOrThrow(Registries.STRUCTURE_SET).get(key);
        t.assertTrue(structure != null && set != null && !set.structures().isEmpty(), "Missing worldgen");
        var source = l.getChunkSource();
        var gen = source.getGenerator();
        var start = structure.generate(registry, gen, gen.getBiomeSource(), source.randomState(),
                l.getStructureManager(), l.getSeed(), new ChunkPos(0, 0), 0, l, biome -> true);
        t.assertTrue(start.isValid() && start.getPieces().size() == 1, "Jigsaw returned no building");
        var bounds = start.getPieces().getFirst().getBoundingBox();
        t.assertTrue(bounds.getXSpan() * bounds.getZSpan() == 43 * 35, "Bad footprint");
        t.succeed();
    }

    // 模板含 3 层地基，GameTest 的结构方块再占 1 层。
    private static BlockPos lab(int x, int y, int z) {
        return new BlockPos(x, y + 4, z);
    }

    @GameTest(template = "abandoned_lab", timeoutTicks = 100)
    public static void exploreLab(GameTestHelper t) {
        t.runAtTickTime(4, () -> {
            t.assertBlockPresent(ModBlocks.DEVELOPER.get(), lab(6,8,12));
            t.assertBlockPresent(ModBlocks.COMPUTER.get(), lab(39,8,8));
            t.assertBlockPresent(LabDecor.STAIRS.get(), lab(21,6,26));
            t.assertBlockPresent(Blocks.WHITE_CONCRETE, lab(8,3,4));
            t.assertBlockPresent(Blocks.LIGHT_BLUE_BED, lab(12,1,22));
            // Keep both return aisles clear all the way back to the second floor hall.
            for (int x : new int[]{17, 18, 24, 25}) {
                for (int z = 20; z <= 27; ++z) {
                    for (int y = 7; y <= 8; ++y) {
                        t.assertTrue(t.getBlockState(lab(x,y,z)).isAir(), "Blocked stair landing");
                    }
                }
            }
            var door = lab(12,1,14);
            t.assertBlockPresent(LabDecor.DOOR.get(), door.above());
            t.useBlock(door);
            t.assertTrue(t.getBlockState(door.above()).getValue(BlockStateProperties.OPEN), "Door did not swing");
            t.useBlock(lab(33,8,28));
            t.assertTrue(t.getBlockState(lab(33,8,29)).getValue(BlockStateProperties.LIT), "Control lamp");
            for (int x : new int[]{28,31,34,37}) {
                for (int z : new int[]{5,10}) {
                    for (var pos : BlockPos.betweenClosed(lab(x,7,z),lab(x+1,9,z+1))) {
                        t.assertTrue(t.getBlockState(pos).isAir(), "Occupied cryostasis bay " + pos);
                    }
                }
            }
            var chest = (ChestBlockEntity)t.getBlockEntity(lab(39,7,12));
            t.assertTrue(chest.getLootTable() != null && chest.getLootTable().location().equals(id("chests/lab_cryogenic")),
                    "Missing cryogenic loot");
            var computer = lab(39,8,8);
            for (int i = 0; i < 2; i++) {
                var player = new FakePlayer(t.getLevel(), new GameProfile(UUID.randomUUID(), "LabReader" + i));
                var stack = new ItemStack(ModItems.MEMORY_CARD.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                t.useBlock(computer, player);
                t.useBlock(computer, player);
                t.assertTrue(MemoryCardItem.data(stack) == DevelopmentProgress.DARK_MAY && stack.getCount() == 1,
                        "Failed repeatable download");
                t.assertTrue(player.getData(ModAttachments.NITROGEN_ABILITY.get()).getLevel() == 0, "Shared level");
            }
            t.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public static void laboratoryLoot(GameTestHelper t) {
        var level = t.getLevel();
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.CHEST);
        for (String room : List.of("cinema","dorm","equipment","cryogenic","reception","archive","supplies")) {
            var key = ResourceKey.create(Registries.LOOT_TABLE, id("chests/lab_" + room));
            var table = level.getServer().reloadableRegistries().getLootTable(key);
            int notes = 0;
            boolean grenade = false;
            for (int i = 1; i <= 150; i++) {
                var drops = table.getRandomItems(params, 1000003L * i);
                t.assertTrue(!drops.isEmpty(), "Empty table: " + room);
                if (room.equals("archive") || room.equals("reception")) {
                    t.assertTrue(drops.stream().anyMatch(s -> s.is(ModItems.MEMORY_CARD.get())), "No blank card");
                }
                if (room.equals("cryogenic")) {
                    t.assertTrue(drops.stream().anyMatch(s -> s.is(ModItems.LIQUID_NITROGEN_BOTTLE.get())), "No liquid");
                }
                grenade |= drops.stream().anyMatch(s -> s.is(ModItems.NITROGEN_GRENADE.get()));
                for (var stack : drops) {
                    if (stack.is(Items.WRITTEN_BOOK)) {
                        var book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
                        t.assertTrue(book != null && !book.pages().isEmpty(), "Blank rare note");
                        notes++;
                    }
                }
            }
            if (room.equals("dorm") || room.equals("cinema")) t.assertTrue(notes > 0 && notes < 25, "Note rarity");
            if (room.equals("equipment")) t.assertTrue(grenade, "No grenade drops");
        }
        t.succeed();
    }
}
