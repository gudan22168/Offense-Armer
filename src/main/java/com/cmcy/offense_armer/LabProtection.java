package com.cmcy.offense_armer;

import java.io.IOException;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;

/** One persistent entry per locked lab, indexed by intersecting chunk. No forced chunk tickets. */
@EventBusSubscriber(modid = Offense_armer.MODID)
public final class LabProtection extends SavedData {
    private static final BitSet CELLS = loadMask();
    private final Map<BlockPos, Site> sites = new HashMap<>();
    private final Map<Long, List<Site>> chunks = new HashMap<>();

    private static BitSet loadMask() {
        try (var input = LabProtection.class.getResourceAsStream("/data/offense_armer/structure/lab_cells.txt")) {
            return BitSet.valueOf(Base64.getMimeDecoder().decode(Objects.requireNonNull(input).readAllBytes()));
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    // Scan up from the bottom of the same template mask used by the protection core.
    // The foundation must start below the lowest part, even under projecting trim.
    static int supportDepth(int x,int z) {
        if (x<0 || z<0 || x>=43 || z>=35) return 0;
        for (int y=0;y<=LaboratoryStructure.GRADE;y++)
            if (CELLS.get((y*35+z)*43+x)) return LaboratoryStructure.GRADE-y+1;
        return 0;
    }

    record Site(BlockPos origin, Direction face) {
        BlockPos at(int x, int y, int z) {
            return origin.relative(face.getClockWise(), x-33).relative(face, 29-z).above(y-8);
        }

        boolean inside(BlockPos p) {
            var a=at(1,-12,1);
            var b=at(41,15,33);
            return p.getX()>=Math.min(a.getX(),b.getX()) && p.getX()<=Math.max(a.getX(),b.getX())
                    && p.getZ()>=Math.min(a.getZ(),b.getZ()) && p.getZ()<=Math.max(a.getZ(),b.getZ())
                    && p.getY()>=a.getY() && p.getY()<=b.getY();
        }

        boolean contains(BlockPos p) {
            int dx = p.getX()-origin.getX(), dz = p.getZ()-origin.getZ();
            int x = 33 - dx*face.getStepZ() + dz*face.getStepX();
            int z = 29 - dx*face.getStepX() - dz*face.getStepZ();
            int y = p.getY()-origin.getY()+21;
            return x>=0 && x<43 && z>=0 && z<35 && y>=0 && y<30 && CELLS.get((y*35+z)*43+x);
        }

        void open(ServerLevel level) {
            for (int x=12; x<=13; x++) for (int y=7; y<=8; y++) unseal(level, at(x,y,14));
            for (int x=20; x<=22; x++) for (int y=-5; y<=-3; y++) unseal(level, at(x,y,22));
        }

        private void unseal(ServerLevel level, BlockPos pos) {
            if (level.getBlockState(pos).is(ModBlocks.SEAL.get())) level.removeBlock(pos, false);
        }
    }

    public static boolean locked(net.minecraft.world.level.Level level, BlockPos p) {
        return level instanceof ServerLevel server && get(server).protects(p);
    }

    static LabProtection get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(LabProtection::new, LabProtection::read),
                "offense_armer_lab_locks");
    }

    private void index(Site site, boolean add) {
        var a = new ChunkPos(site.at(0,0,0));
        var b = new ChunkPos(site.at(42,0,34));
        for (int x=Math.min(a.x,b.x); x<=Math.max(a.x,b.x); x++) {
            for (int z=Math.min(a.z,b.z); z<=Math.max(a.z,b.z); z++) {
                long k = ChunkPos.asLong(x,z);
                var list = chunks.computeIfAbsent(k, key -> new ArrayList<>());
                if (add) list.add(site);
                else if (list.remove(site) && list.isEmpty()) chunks.remove(k);
            }
        }
    }

    void add(Site site) {
        var old = sites.put(site.origin(),site);
        if (site.equals(old)) return;
        if (old!=null) index(old,false);
        index(site,true);
        setDirty();
    }

    void release(ServerLevel level, Site site) {
        var old = sites.remove(site.origin());
        if (old!=null) index(old,false);
        setDirty();
        site.open(level);
    }

    boolean protects(BlockPos p) {
        var candidates = chunks.get(ChunkPos.asLong(p));
        if (candidates!=null) for (var site : candidates) if (site.contains(p)) return true;
        return false;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        var list = new ListTag();
        for (var site : sites.values()) {
            var row = new CompoundTag();
            row.putLong("core",site.origin().asLong());
            row.putInt("facing",site.face().get2DDataValue());
            list.add(row);
        }
        tag.put("labs",list);
        return tag;
    }

    static LabProtection read(CompoundTag tag, HolderLookup.Provider lookup) {
        var data = new LabProtection();
        for (var t : tag.getList("labs",Tag.TAG_COMPOUND)) {
            var row = (CompoundTag)t;
            data.add(new Site(BlockPos.of(row.getLong("core")),Direction.from2DDataValue(row.getInt("facing"))));
        }
        return data;
    }

    // One quiet clue per facility visit. Chests, chairs and the puzzle keep their normal interaction.
    private record Visit(BlockPos core,long time) {}
    private final Map<net.minecraft.world.entity.player.Player,Visit> notices=new WeakHashMap<>();

    @SubscribeEvent public static void interact(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel l) || e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND
                || e.getEntity().isSpectator() || l.getBlockState(e.getPos()).is(ModBlocks.CORE.get())) return;
        var data=get(l);
        var sites=data.chunks.get(ChunkPos.asLong(e.getPos()));
        if (sites==null) return;
        for (var site:sites) {
            if (!site.contains(e.getPos()) || !site.inside(e.getEntity().blockPosition())) continue;
            var player=e.getEntity();
            var previous=data.notices.put(player,new Visit(site.origin(),l.getGameTime()));
            if (previous!=null && previous.core.equals(site.origin()) && l.getGameTime()-previous.time<1200) return;
            player.displayClientMessage(Component.translatable("lab.locked"),false);
            return;
        }
    }

    @SubscribeEvent public static void start(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) {
        if (e.getLevel() instanceof ServerLevel l && !e.getEntity().isCreative() && get(l).protects(e.getPos())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l) || e.getEntity() instanceof net.minecraft.world.entity.player.Player p && p.isCreative()) return;
        var data=get(l);
        if (data.protects(e.getPos()) || (e instanceof BlockEvent.EntityMultiPlaceEvent multi
                && multi.getReplacedBlockSnapshots().stream().anyMatch(snapshot -> data.protects(snapshot.getPos()))))
            e.setCanceled(true);
    }

    @SubscribeEvent public static void mine(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level && !e.getPlayer().isCreative() && get(level).protects(e.getPos())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel level) e.getAffectedBlocks().removeIf(get(level)::protects);
    }

    @SubscribeEvent public static void fluid(BlockEvent.FluidPlaceBlockEvent e) {
        if (e.getLevel() instanceof ServerLevel l && get(l).protects(e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent public static void mob(LivingDestroyBlockEvent e) {
        if (e.getEntity().level() instanceof ServerLevel level && get(level).protects(e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent public static void piston(PistonEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        var data = get(level);
        var helper = e.getStructureHelper();
        if (data.protects(e.getFaceOffsetPos()) || (helper!=null && helper.resolve()
                && (helper.getToPush().stream().anyMatch(data::protects)
                || helper.getToDestroy().stream().anyMatch(data::protects)))) e.setCanceled(true);
    }
}
