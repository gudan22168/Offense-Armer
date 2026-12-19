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
        // The standard four-layer GameTest world cannot hold a 13-block basement.
        var settings = new net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings(
                java.util.Optional.empty(),l.getBiome(BlockPos.ZERO),List.of());
        settings.getLayersInfo().add(new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(80,Blocks.STONE));
        settings.updateLayers();
        var gen = new net.minecraft.world.level.levelgen.FlatLevelSource(settings);
        var start = structure.generate(registry, gen, gen.getBiomeSource(), source.randomState(),
                l.getStructureManager(), l.getSeed(), new ChunkPos(0, 0), 0, l, biome -> true);
        t.assertTrue(start.isValid() && start.getPieces().size() == 1, "Jigsaw returned no building");
        var piece = (net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece)start.getPieces().getFirst();
        var bounds = piece.getBoundingBox();
        t.assertTrue(piece.getGroundLevelDelta()==13 && bounds.minY()+13==l.getMinBuildHeight()+80,"Basement used as grade");
        t.assertTrue(bounds.getXSpan() * bounds.getZSpan() == 43 * 35, "Bad footprint");
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void labTerrain(GameTestHelper t) {
        t.assertTrue(LabProtection.supportDepth(17,1)==6 && LabProtection.supportDepth(16,2)==6
                && LabProtection.supportDepth(6,0)==2 && LabProtection.supportDepth(7,9)==14,"Foundation outline");
        int[] heights=new int[25];
        Arrays.fill(heights,72);
        heights[0]=69;
        heights[24]=74;
        t.assertTrue(LaboratoryStructure.grade(heights)==72,"Uneven ground shifted the entire building");
        heights[12]=59;
        t.assertTrue(LaboratoryStructure.grade(heights)==Integer.MIN_VALUE,"Deep ravine accepted");
        heights[12]=72;
        heights[2]=69;
        t.assertTrue(LaboratoryStructure.grade(heights)==Integer.MIN_VALUE,"Suspended main entrance");
        var level=t.getLevel();
        var ground=t.absolutePos(new BlockPos(1,0,1));
        level.setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(ground.above(),Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(ground.above(2),Blocks.AIR.defaultBlockState());
        LaboratoryStructure.support(level,ground.above(6),2,15);
        t.assertTrue(level.getBlockState(ground.above()).is(Blocks.STONE)
                && level.getBlockState(ground.above(2)).is(Blocks.STONE),"Foundation suspended over water");
        level.setBlockAndUpdate(ground.above(),Blocks.AIR.defaultBlockState());
        LaboratoryStructure.support(level,ground.above(12),7,9);
        t.assertTrue(level.isEmptyBlock(ground.above()),"Backfill invaded cryostasis room");
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void railTransitions(GameTestHelper t) {
        var p=new BlockPos(1,1,1);
        var upper=p.south().above();
        var rail=LabDecor.RAIL.get().defaultBlockState();
        t.setBlock(upper.below(),LabDecor.WALL.get());
        t.setBlock(upper,rail);
        t.setBlock(p,rail);
        var joined=t.getBlockState(upper);
        t.assertTrue(joined.getValue(LabRail.SLOPE)==LabRail.Slope.NORTH,"No downhill handrail");
        t.assertTrue(joined.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90)
                .getValue(LabRail.SLOPE)==LabRail.Slope.EAST,"Handrail orientation");
        t.setBlock(p,Blocks.AIR);
        t.assertTrue(t.getBlockState(upper).getValue(LabRail.SLOPE)==LabRail.Slope.FLAT,"Orphan span");
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void labDrySites(GameTestHelper t) {
        var l=t.getLevel();
        var registry=l.registryAccess();
        var lab=registry.registryOrThrow(Registries.STRUCTURE).get(id("abandoned_lab"));
        var settings=new net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings(
                java.util.Optional.empty(),l.getBiome(BlockPos.ZERO),List.of());
        settings.getLayersInfo().add(new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(80,Blocks.STONE));
        settings.getLayersInfo().add(new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(2,Blocks.WATER));
        settings.updateLayers();
        var water=new net.minecraft.world.level.levelgen.FlatLevelSource(settings);
        var start=lab.generate(registry,water,water.getBiomeSource(),l.getChunkSource().randomState(),
                l.getStructureManager(),l.getSeed(),new ChunkPos(0,0),0,l,b -> true);
        t.assertTrue(!start.isValid(),"Lake should reject the site");
        t.succeed();
    }

    // 模板含 13 格地下空间，GameTest 的结构方块再占 1 层。
    private static BlockPos lab(int x, int y, int z) {
        return new BlockPos(x, y + 14, z);
    }

    @GameTest(template = "abandoned_lab", timeoutTicks = 100)
    public static void exploreLab(GameTestHelper t) {
        t.runAtTickTime(4, () -> {
            t.assertBlockPresent(ModBlocks.DEVELOPER.get(), lab(6,8,12));
            t.assertBlockPresent(ModBlocks.COMPUTER.get(), lab(7,-10,12));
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
            t.assertBlockPresent(LabDecor.CHAIR.get(),lab(5,1,7));
            t.assertBlockPresent(LabDecor.CHAIR.get(),lab(30,7,7));
            t.assertBlockPresent(Blocks.SMOOTH_QUARTZ,lab(0,-4,14));
            for (int x=8;x<34;x++) {
                var left=t.getBlockState(lab(x,-5,7));
                var right=t.getBlockState(lab(x+1,-5,7));
                t.assertTrue(left.getValue(BlockStateProperties.EAST) && right.getValue(BlockStateProperties.WEST),
                        "Gap opposite stairwell at x="+x);
            }
            var oldPost=lab(19,-5,7);
            var oldWorld=t.absolutePos(oldPost);
            t.getLevel().setBlock(oldWorld,t.getBlockState(oldPost).setValue(BlockStateProperties.EAST,false),18);
            LabRail.repair(t.getLevel(),oldWorld);
            t.assertTrue(t.getBlockState(oldPost).getValue(BlockStateProperties.EAST),"7C rail not repaired");
            for (int x : new int[]{8,34}) {
                for (int z : new int[]{7,19}) {
                    var corner=t.getBlockState(lab(x,-5,z));
                    t.assertTrue(corner.getValue(x==8 ? BlockStateProperties.EAST : BlockStateProperties.WEST)
                            && corner.getValue(z==7 ? BlockStateProperties.SOUTH : BlockStateProperties.NORTH),"Open gallery corner");
                }
            }
            for (int x : new int[]{19,23}) {
                var landing=t.getBlockState(lab(x,-5,19));
                t.assertTrue(landing.getValue(BlockStateProperties.NORTH) &&
                        !landing.getValue(x==19 ? BlockStateProperties.EAST : BlockStateProperties.WEST),"Rail across stair mouth");
                for (int i=0;i<5;i++) {
                    t.assertTrue(t.getBlockState(lab(x,-5-i,18-i)).getValue(LabRail.SLOPE)==LabRail.Slope.NORTH,"Broken stair handrail");
                }
            }
            int lights=0;
            for (int x=6;x<=36;x++) for (int z=5;z<=21;z++)
                if (t.getBlockState(lab(x,-7,z)).is(LabDecor.LAMP.get())) lights++;
            t.assertTrue(lights==36,"Missing underside lamps");
            var core=lab(33,8,29);
            var world=t.getLevel();
            var anchor=t.absolutePos(core);
            var locks=LabProtection.get(world);
            t.assertBlockPresent(ModBlocks.CORE.get(),core);
            t.assertBlockPresent(ModBlocks.SEAL.get(),lab(13,7,14));
            t.assertBlockPresent(ModBlocks.SEAL.get(),lab(20,-4,22));
            var wall=t.absolutePos(lab(1,3,12));
            t.assertTrue(locks.protects(wall) && !locks.protects(t.absolutePos(lab(21,1,17))),"Template protection");
            var saved=locks.save(new net.minecraft.nbt.CompoundTag(),world.registryAccess());
            t.assertTrue(LabProtection.read(saved,world.registryAccess()).protects(wall),"Lost lock on reload");
            var op=new FakePlayer(world,new GameProfile(UUID.randomUUID(),"Engineer")) {
                int messages;
                @Override public void displayClientMessage(net.minecraft.network.chat.Component c,boolean overlay) {
                    if (!overlay && c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                            && "lab.locked".equals(tc.getKey())) messages++;
                }
            };
            var click=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                    op,InteractionHand.MAIN_HAND,wall,new net.minecraft.world.phys.BlockHitResult(
                    Vec3.atCenterOf(wall),net.minecraft.core.Direction.NORTH,wall,false));
            op.moveTo(Vec3.atBottomCenterOf(anchor.above(40)));
            LabProtection.interact(click);
            t.assertTrue(op.messages==0,"Gave a clue outside");
            op.moveTo(Vec3.atBottomCenterOf(anchor.north(2)));
            LabProtection.interact(click);
            LabProtection.interact(click);
            t.assertTrue(op.messages==1 && !click.isCanceled(),"Protection hint spam or blocked interaction");
            var event=new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(
                    world,wall,world.getBlockState(wall),op);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
            t.assertTrue(event.isCanceled(),"Break event bypass");
            var menu=new LabConsole(1,op.getInventory(),anchor,true);
            var rival=new LabConsole(2,op.getInventory(),anchor,true);
            int board=menu.value(0);
            t.assertTrue(board!=0 && !menu.clickMenuButton(op,17),"Invalid puzzle action");
            menu.clickMenuButton(op,1);
            menu.clickMenuButton(op,16);
            t.assertTrue(menu.value(0)==board,"Reset failed");
            int solution=0;
            for (int mask=1; mask<=65535; mask++) {
                if (Integer.bitCount(mask)!=4) continue;
                int bits=board;
                for (int i=0;i<16;i++) if ((mask&(1<<i))!=0) bits^=LabConsole.cross(i);
                if (bits==0) {solution=mask; break;}
            }
            t.assertTrue(solution!=0,"Unsolvable puzzle");
            for (int i=0;i<16;i++) if ((solution&(1<<i))!=0) menu.clickMenuButton(op,i);
            t.assertTrue(world.isEmptyBlock(anchor) && !locks.protects(wall) && !rival.stillValid(op),"Stale lock");
            t.assertBlockPresent(Blocks.AIR,lab(13,7,14));
            t.assertBlockPresent(Blocks.AIR,lab(20,-4,22));
            var panel=(PodLinks)t.getBlockEntity(lab(7,-10,12));
            t.assertTrue(panel.size()==8,"Facility wiring");
            for (int i=0;i<8;i++) {
                var tank=panel.get(i);
                t.assertTrue(tank!=null && tank.liquid.getFluidAmount()==2000 && tank.power().getEnergyStored()==8000,
                        "Unpowered or disconnected pod "+i);
            }
            var consolePos=t.absolutePos(lab(7,-10,12));
            op.moveTo(Vec3.atBottomCenterOf(consolePos.east(2).below()));
            var control=new LabConsole(3,op.getInventory(),consolePos,false);
            var first=panel.get(0);
            var pig=t.spawn(net.minecraft.world.entity.EntityType.PIG,lab(13,-11,10));
            t.assertTrue(first.enter(pig),"Entry");
            t.assertTrue(control.clickMenuButton(op,3) && first.timer==200,"Computer did not set timer");
            t.assertTrue(control.clickMenuButton(op,7),"Thaw command");
            first.tick();
            t.assertTrue(!pig.isPassenger() && pig.hasEffect(FreezingEffect.FREEZING),"Computer did not release");
            var chest = (ChestBlockEntity)t.getBlockEntity(lab(7,-10,14));
            t.assertTrue(chest.getLootTable() != null && chest.getLootTable().location().equals(id("chests/lab_cryogenic")),
                    "Missing cryogenic loot");
            var computer = lab(7,-10,12);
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

    private static CryoTank placePod(GameTestHelper t, BlockPos p) {
        var level=t.getLevel();
        var st=ModBlocks.POD.get().defaultBlockState();
        t.setBlock(p,st);
        ModBlocks.POD.get().setPlacedBy(level,t.absolutePos(p),st,null,ItemStack.EMPTY);
        return (CryoTank)t.getBlockEntity(p);
    }

    @GameTest(template = "test_empty",timeoutTicks=60)
    public static void cryoCapture(GameTestHelper t) {
        var p=new BlockPos(1,1,1);
        var tank=placePod(t,p);
        var animal=t.spawn(net.minecraft.world.entity.EntityType.PIG,p.relative(tank.getBlockState().getValue(CryoPod.FACING)));
        animal.setNoAi(true);
        animal.setSilent(true);
        animal.setNoGravity(true);
        tank.power().receiveEnergy(500,false);
        tank.fillBottle();
        t.runAtTickTime(9,() -> {
            t.assertTrue(tank.occupant()==animal,"Automatic capture failed");
            t.getLevel().destroyBlock(t.absolutePos(p).above(),false);
            t.assertTrue(animal.isAlive() && !animal.isPassenger() && animal.isNoAi() && animal.isSilent(),"Demolition or AI restore failed");
            t.succeed();
        });
    }

    @GameTest(template = "test_empty")
    public static void cryoPowerCut(GameTestHelper t) {
        var p=new BlockPos(1,1,1);
        var tank=placePod(t,p);
        var animal=t.spawn(net.minecraft.world.entity.EntityType.PIG,p.south());
        tank.power().receiveEnergy(2,false);
        tank.fillBottle();
        t.assertTrue(tank.enter(animal),"Entry denied");
        tank.tick();
        tank.tick();
        t.assertTrue(!animal.isPassenger() && !animal.isSilent() && tank.cooldown>0 && tank.integrity==100,"Power loss did not release");
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void cryoEmergencyExit(GameTestHelper t) {
        var p=new BlockPos(1,1,1);
        var tank=placePod(t,p);
        var user=t.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        user.moveTo(Vec3.atBottomCenterOf(t.absolutePos(p.south())));
        tank.power().receiveEnergy(500,false);
        tank.fillBottle();
        t.assertTrue(tank.enter(user),"Player entry");
        t.assertTrue(!user.isSilent(),"Muted a player");
        tank.schedule(300);
        user.stopRiding();
        t.assertTrue(!user.isPassenger() && !user.isSilent() && tank.timer==-1 && tank.cooldown>0,"Player exit blocked");
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void cryoCoolantLoss(GameTestHelper t) {
        var p=new BlockPos(1,1,1);
        var tank=placePod(t,p);
        var mob=t.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,p.south());
        tank.power().receiveEnergy(500,false);
        tank.fillBottle();
        t.assertTrue(tank.enter(mob),"Initial cooling failed");
        tank.liquid.drain(250,net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        for (int i=0;i<20;i++) tank.tick();
        t.assertTrue(tank.integrity==95,"Hostile not damaging dry tank");
        tank.fillBottle();
        for (int i=0;i<20;i++) tank.tick();
        t.assertTrue(tank.integrity==95 && tank.liquid.getFluidAmount()==249,"Refill failed");
        tank.release(false);
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void podSilenceAndReload(GameTestHelper t) {
        var p=new BlockPos(1,1,1);
        var tank=placePod(t,p);
        var pig=t.spawn(net.minecraft.world.entity.EntityType.PIG,p.south());
        pig.setNoAi(false);
        pig.setSilent(false);
        tank.power().receiveEnergy(500,false);
        tank.fillBottle();
        t.assertTrue(tank.enter(pig) && pig.isSilent() && pig.isNoAi(),"Containment flags");
        var seat=(LabSeat)pig.getVehicle();
        // Some mobs reset their AI and audio flags during initialization.
        pig.setNoAi(false);
        pig.setSilent(false);
        seat.tick();
        t.assertTrue(pig.isSilent() && pig.isNoAi(),"Suppression lost during containment");
        var tag=new net.minecraft.nbt.CompoundTag();
        t.assertTrue(seat.save(tag),"Passenger save");
        tank.release(false);
        t.assertTrue(!pig.isSilent() && !pig.isNoAi(),"Changed state after release");
        var copy=(LabSeat)net.minecraft.world.entity.EntityType.loadEntityRecursive(tag,t.getLevel(),e->e);
        t.assertTrue(copy!=null && copy.getFirstPassenger() instanceof net.minecraft.world.entity.Mob,"No saved mob");
        var rider=(net.minecraft.world.entity.Mob)copy.getFirstPassenger();
        t.assertTrue(rider.isNoAi() && rider.isSilent(),"Reloaded mob not dormant");
        rider.stopRiding();
        t.assertTrue(!rider.isSilent() && !rider.isNoAi(),"Lost original state during reload");
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void podLiquidAnimation(GameTestHelper t) {
        var p=new BlockPos(1,1,1);
        var tank=placePod(t,p);
        var registry=t.getLevel().registryAccess();
        var visual=new CryoTank(t.absolutePos(p),tank.getBlockState());
        var pig=t.spawn(net.minecraft.world.entity.EntityType.PIG,p.south());
        tank.power().receiveEnergy(500,false);
        for (int i=0;i<8;i++) tank.fillBottle();
        t.assertTrue(tank.visualLevel()==0 && tank.enter(pig),"Open chamber must be dry");
        visual.handleUpdateTag(tank.getUpdateTag(registry),registry);
        for (int i=0;i<32;i++) visual.animate();
        t.assertTrue(visual.chamberFill(1)==.5f && tank.liquid.getFluidAmount()==2000,"Half fill mismatch");
        tank.liquid.drain(1000,net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        visual.handleUpdateTag(tank.getUpdateTag(registry),registry);
        visual.animate();
        t.assertTrue(visual.chamberFill(.5f)>.25f && visual.chamberFill(.5f)<.5f,"Fill snapped to new value");
        for (int i=0;i<8;i++) visual.animate();
        t.assertTrue(visual.chamberFill(1)==.25f,"Pipe transfer not reflected");
        tank.release(true);
        visual.handleUpdateTag(tank.getUpdateTag(registry),registry);
        for (int i=0;i<16;i++) visual.animate();
        t.assertTrue(visual.chamberFill(1)==0 && tank.liquid.getFluidAmount()==1000,"Visual drain consumed coolant");
        t.succeed();
    }

    @GameTest(template = "test_empty")
    public static void cryoCycle(GameTestHelper t) {
        var level=t.getLevel();
        var p=new BlockPos(1,1,1);
        var abs=t.absolutePos(p);
        var tank=placePod(t,p);
        var cow=t.spawn(net.minecraft.world.entity.EntityType.COW,p.south());
        cow.setNoAi(false);
        t.assertTrue(!tank.enter(cow),"Unpowered pod accepted passenger");
        var energy=level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,abs,null);
        var fluid=level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,abs,null);
        t.assertTrue(energy!=null && fluid!=null && energy.receiveEnergy(500,false)==500,"Missing capabilities");
        t.assertTrue(!fluid.isFluidValid(0,new net.neoforged.neoforge.fluids.FluidStack(
                net.minecraft.world.level.material.Fluids.WATER,250)),"Water accepted");
        t.assertTrue(tank.fillBottle() && tank.enter(cow) && cow.isSilent() && cow.isNoAi() && cow.isPassenger(),"Entry");
        tank.schedule(1);
        for (int i=0;i<20;i++) tank.tick();
        t.assertTrue(!cow.isPassenger() && !cow.isSilent() && !cow.isNoAi() && cow.hasEffect(FreezingEffect.FREEZING)
                && !tank.enter(cow),"Thaw failed");
        level.destroyBlock(abs.above(),false);
        t.assertTrue(level.isEmptyBlock(abs) && level.isEmptyBlock(abs.above(2)),"Orphan pod");
        t.succeed();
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

    private static final BlockPos BASE=new BlockPos(1,1,1);
    private static final BlockPos HEAD=BASE.above(3);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;

    private static net.minecraft.server.level.ServerPlayer subject(GameTestHelper t) {
        var level=t.getLevel();
        var id=new GameProfile(UUID.randomUUID(),"Subject");
        // FakePlayer rejects all mounts. Use its no-op connection with standard player riding logic.
        var player=new net.minecraft.server.level.ServerPlayer(level.getServer(),level,id,
                net.minecraft.server.level.ClientInformation.createDefault());
        player.connection=new FakePlayer(level,id).connection;
        player.moveTo(Vec3.atBottomCenterOf(t.absolutePos(BASE.north())));
        return player;
    }

    private static void apply(GameTestHelper t,net.minecraft.world.entity.player.Player user,BlockPos pos,Item item) {
        user.setItemInHand(HAND,new ItemStack(item));
        t.useBlock(pos,user);
    }

    private static void assemble(GameTestHelper t,net.minecraft.world.entity.player.Player user) {
        t.setBlock(HEAD,ModBlocks.DEVELOPER.get());
        apply(t,user,HEAD,ModItems.STIM.get());
        t.assertTrue(user.getMainHandItem().is(ModItems.STIM.get()) && t.getBlockState(HEAD).getValue(DeveloperHead.STAGE)==0,
                "Out-of-order installation");
        apply(t,user,HEAD,ModItems.WAVE.get());
        t.assertTrue(user.getMainHandItem().isEmpty() && t.getBlockState(HEAD).getValue(DeveloperHead.STAGE)==1,"Wave socket");
        apply(t,user,HEAD,ModItems.STIM.get());
        t.assertTrue(user.getMainHandItem().isEmpty() && t.getBlockState(HEAD).getValue(DeveloperHead.STAGE)==2,"Stim socket");
        apply(t,user,HEAD,ModItems.MEMORY_CARD.get());
        t.assertTrue(user.getMainHandItem().is(ModItems.MEMORY_CARD.get()) &&
                t.getBlockState(HEAD).getValue(DeveloperHead.STAGE)==3,"Terminal consumed");
        for (int i=0;i<3;i++) t.assertTrue(t.getBlockState(BASE.above(i)).getValue(CryoPod.DEVELOP),"Split shell");
    }

    @GameTest(template="test_empty")
    public static void developerRecipes(GameTestHelper t) {
        var l=t.getLevel();
        var shard=new ItemStack(Items.AMETHYST_SHARD);
        var awkward=net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,net.minecraft.world.item.alchemy.Potions.AWKWARD);
        var water=net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,net.minecraft.world.item.alchemy.Potions.WATER);
        t.assertTrue(l.potionBrewing().mix(shard,awkward).is(ModItems.SERUM.get())
                && !l.potionBrewing().mix(shard,water).is(ModItems.SERUM.get()),"Wrong brewing input");
        craft(t,ModItems.WAVE.get(),1,3,Items.IRON_NUGGET,Items.COPPER_INGOT,Items.IRON_NUGGET,
                Items.LAPIS_LAZULI,Items.QUARTZ,Items.LAPIS_LAZULI,Items.IRON_NUGGET,Items.REDSTONE,Items.IRON_NUGGET);
        craft(t,ModItems.STIM.get(),1,3,Items.IRON_NUGGET,Items.GOLD_INGOT,Items.IRON_NUGGET,
                Items.COPPER_INGOT,Items.REPEATER,Items.COPPER_INGOT,Items.IRON_NUGGET,Items.GOLD_INGOT,Items.IRON_NUGGET);
        var card=new ItemStack(ModItems.MEMORY_CARD.get());
        var ingot=new ItemStack(Items.IRON_INGOT);
        var comparator=new ItemStack(Items.COMPARATOR);
        var input=CraftingInput.of(3,3,java.util.List.of(ingot,new ItemStack(Items.REDSTONE_BLOCK),ingot,
                comparator,card,comparator,ingot,new ItemStack(Items.COPPER_BLOCK),ingot));
        var recipe=l.getRecipeManager().byKey(id("ability_developer_1")).orElseThrow().value();
        var shaped=(net.minecraft.world.item.crafting.ShapedRecipe)recipe;
        t.assertTrue(!shaped.matches(input,l),"Blank terminal unlocked a copy");
        MemoryCardItem.writeDarkMay(card);
        t.assertTrue(shaped.matches(input,l) && MemoryCardItem.data(shaped.getRemainingItems(input).get(4))!=0,"Blueprint lost");
        t.succeed();
    }

    @GameTest(template="test_empty")
    public static void developerIsolation(GameTestHelper t) {
        var tank=placePod(t,BASE);
        var user=subject(t);
        var pc=BASE.east(2);
        t.setBlock(pc,ModBlocks.COMPUTER.get());
        var links=(PodLinks)t.getBlockEntity(pc);
        links.connect(t.getLevel());
        t.assertTrue(links.get(0)==tank,"Missing initial link");
        tank.fillBottle();
        tank.power().receiveEnergy(500,false);
        assemble(t,user);
        t.assertTrue(links.get(0)==null && !tank.fillBottle(),"Stale controller or fill");
        links.connect(t.getLevel());
        t.assertTrue(links.size()==0 && t.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                t.absolutePos(BASE),net.minecraft.core.Direction.DOWN)==null,"Converted pod reconnected");
        apply(t,user,BASE,ModItems.SERUM.get());
        t.assertTrue(!tank.development.charged() && user.getMainHandItem().is(ModItems.SERUM.get()),"Mixed fluids");
        apply(t,user,BASE.above(2),Items.GLASS_BOTTLE);
        t.assertTrue(tank.liquid.isEmpty() && user.getMainHandItem().is(ModItems.LIQUID_NITROGEN_BOTTLE.get()),"Bad coolant recovery");
        apply(t,user,BASE,ModItems.ABILITY_POTION_1.get());
        t.assertTrue(!tank.development.charged(),"Creative item substituted for serum");
        apply(t,user,BASE,ModItems.SERUM.get());
        t.assertTrue(tank.development.charged() && user.getMainHandItem().is(Items.GLASS_BOTTLE),"No empty bottle");
        apply(t,user,BASE,Items.AIR);
        t.assertTrue(user.isPassenger() && tank.visualLevel()==64,"Player failed to enter");
        for (int i=0;i<30;i++) tank.tick();
        t.assertTrue(!user.isPassenger() && tank.development.charged() && !tank.closed(),"Power loss consumed serum");
        t.setBlock(HEAD,Blocks.AIR);
        links.connect(t.getLevel());
        t.assertTrue(!tank.developer() && tank.fillBottle() && links.get(0)==tank,"Ordinary pod not restored");
        t.succeed();
    }

    @GameTest(template="test_empty")
    public static void developerAwakening(GameTestHelper t) {
        var tank=placePod(t,BASE);
        var user=subject(t);
        var other=subject(t);
        assemble(t,user);
        apply(t,user,BASE,ModItems.SERUM.get());
        t.assertTrue(!tank.development.charged() && user.getMainHandItem().is(ModItems.SERUM.get()),"Unpowered injection");
        for (int i=0;i<10;i++) tank.power().receiveEnergy(500,false);
        t.useBlock(BASE,user);
        var interrupted=subject(t);
        apply(t,interrupted,BASE.above(),Items.AIR);
        t.assertTrue(interrupted.isPassenger() && !tank.enter(other),"Occupied pod");
        tank.tick();
        var firstSeat=interrupted.getVehicle();
        interrupted.stopRiding();
        firstSeat.tick();
        user.setItemInHand(HAND,ItemStack.EMPTY);
        var registry=t.getLevel().registryAccess();
        var snapshot=tank.saveWithoutMetadata(registry);
        var copy=new CryoTank(t.absolutePos(BASE),tank.getBlockState());
        copy.loadWithComponents(snapshot,registry);
        t.assertTrue(copy.development.charged() && !copy.closed(),"Dose not persistent");
        t.useBlock(BASE,user);
        apply(t,other,BASE,Items.AIR);
        var ability=user.getData(ModAttachments.NITROGEN_ABILITY.get());
        for (int i=0;i<PodDevelopment.DURATION-1;i++) tank.tick();
        t.assertTrue(user.isPassenger() && !other.isPassenger() && ability.getLevel()==0,"Interrupted scan credited");
        tank.tick();
        t.assertTrue(!user.isPassenger() && ability.getLevel()==1 && ability.getNitrogen()==ability.getMaxNitrogen()
                && !tank.development.charged() && !tank.closed() && other.getData(ModAttachments.NITROGEN_ABILITY.get()).getLevel()==0,"Bad awakening");
        apply(t,user,BASE,ModItems.SERUM.get());
        apply(t,user,BASE,Items.AIR);
        t.assertTrue(!user.isPassenger() && tank.development.charged(),"Repeated awakening");
        LabSeat.at(t.getLevel(),t.absolutePos(BASE)).tick();
        t.useBlock(BASE,other);
        t.assertTrue(other.isPassenger(),"Second operator blocked");
        t.setBlock(BASE.above(),Blocks.AIR);
        t.assertTrue(!other.isPassenger() && t.getBlockState(HEAD).getValue(DeveloperHead.STAGE)==0,"Broken stack still scanning");
        t.succeed();
    }
}
