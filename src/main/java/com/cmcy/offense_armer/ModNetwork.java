package com.cmcy.offense_armer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModNetwork {

    @EventBusSubscriber(modid = Offense_armer.MODID)
    public static class Registrar {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            PayloadRegistrar registrar = event.registrar("4");
            registrar.playToClient(ShellPayload.TYPE, ShellPayload.STREAM_CODEC, ShellPayload::handle);
            registrar.playToClient(SyncAbilityPayload.TYPE, SyncAbilityPayload.STREAM_CODEC, SyncAbilityPayload::handle);
            registrar.playToServer(ToggleAbilityPayload.TYPE, ToggleAbilityPayload.STREAM_CODEC, ToggleAbilityPayload::handle);
            registrar.playToServer(SetBurstPayload.TYPE, SetBurstPayload.STREAM_CODEC, SetBurstPayload::handle);
            registrar.playToClient(PlantLinksPayload.TYPE, PlantLinksPayload.STREAM_CODEC, PlantLinksPayload::handle);
            registrar.playToServer(RemoveLinkPayload.TYPE, RemoveLinkPayload.STREAM_CODEC, RemoveLinkPayload::handle);
            registrar.playToServer(ClearLinksPayload.TYPE, ClearLinksPayload.STREAM_CODEC, ClearLinksPayload::handle);
            registrar.playToServer(RequestLinksPayload.TYPE, RequestLinksPayload.STREAM_CODEC, RequestLinksPayload::handle);
        }
    }

    static void syncChanges(ServerPlayer player, NitrogenAbility ability) {
        if (ability.sync.shouldSend(ability, player.tickCount)) {
            syncToClient(player, ability);
        }
    }

    public static void syncToClient(ServerPlayer player, NitrogenAbility ability) {
        if (ability.sync.shellChanged(ability)) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new ShellPayload(player.getId(), ability.isActive(), ability.isGliding()));
        }
        PacketDistributor.sendToPlayer(player, new SyncAbilityPayload(
                ability.getLevel(), ability.getNitrogen(), ability.getMaxNitrogen(), ability.isActive()));
        ability.sync.record(ability, player.tickCount);
    }

    static void syncShell(ServerPlayer viewer, ServerPlayer target) {
        var ability = target.getData(ModAttachments.NITROGEN_ABILITY.get());
        PacketDistributor.sendToPlayer(viewer, new ShellPayload(target.getId(), ability.isActive(), ability.isGliding()));
    }

    /** 旁观者只需要知道外壳是否可见，不需要接收持有者的氮气数值。 */
    public record ShellPayload(int entityId, boolean active, boolean gliding) implements CustomPacketPayload {
        public static final Type<ShellPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "shell"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ShellPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ShellPayload::entityId, ByteBufCodecs.BOOL, ShellPayload::active,
                ByteBufCodecs.BOOL, ShellPayload::gliding, ShellPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(ShellPayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player().level().getEntity(payload.entityId()) instanceof Player target) {
                    target.setData(ModAttachments.SHELL_ACTIVE.get(), payload.active());
                    if (payload.gliding() || target.hasData(ModAttachments.BURST_POSE.get())) {
                        target.getData(ModAttachments.BURST_POSE.get()).set(payload.active() && payload.gliding(), target.tickCount);
                    }
                }
            });
        }
    }

    public record SyncAbilityPayload(int level, float nitrogen, float maxNitrogen, boolean active)
            implements CustomPacketPayload {
        public static final Type<SyncAbilityPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "sync_ability"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncAbilityPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, SyncAbilityPayload::level,
                ByteBufCodecs.FLOAT, SyncAbilityPayload::nitrogen,
                ByteBufCodecs.FLOAT, SyncAbilityPayload::maxNitrogen,
                ByteBufCodecs.BOOL, SyncAbilityPayload::active,
                SyncAbilityPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(SyncAbilityPayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                context.player().setData(ModAttachments.SHELL_ACTIVE.get(), payload.active());
                ClientAbilityState.level = payload.level();
                ClientAbilityState.nitrogen = payload.nitrogen();
                ClientAbilityState.maxNitrogen = payload.maxNitrogen();
                if (!ClientAbilityState.active || !payload.active()) {
                    ClientAbilityState.displayNitrogen = payload.nitrogen();
                }
                ClientAbilityState.active = payload.active();
            });
        }
    }

    public record SetBurstPayload(boolean bursting) implements CustomPacketPayload {
        public static final Type<SetBurstPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "set_burst"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetBurstPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, SetBurstPayload::bursting,
                SetBurstPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(SetBurstPayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    NitrogenAbility ability = player.getData(ModAttachments.NITROGEN_ABILITY.get());
                    ability.setBursting(payload.bursting());
                }
            });
        }
    }

    public record ToggleAbilityPayload() implements CustomPacketPayload {
        public static final Type<ToggleAbilityPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "toggle_ability"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ToggleAbilityPayload> STREAM_CODEC =
                StreamCodec.unit(new ToggleAbilityPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(ToggleAbilityPayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    NitrogenAbility ability = player.getData(ModAttachments.NITROGEN_ABILITY.get());
                    AbilityEvents.toggle(player, ability);
                }
            });
        }
    }

    // ---------------- 电站连接 ----------------

    public record PlantLink(BlockPos pos, int energy, int max) {
    }

    public record PlantLinksPayload(int menuId, BlockPos plant, ClientPlantLinks page) implements CustomPacketPayload {
        public static final Type<PlantLinksPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "plant_links"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlantLinksPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeVarInt(payload.menuId());
                    buf.writeBlockPos(payload.plant());
                    var page = payload.page();
                    buf.writeVarInt(page.page());
                    buf.writeVarInt(page.total());
                    buf.writeVarInt(page.links().size());
                    for (PlantLink link : page.links()) {
                        buf.writeBlockPos(link.pos());
                        buf.writeVarInt(link.energy());
                        buf.writeVarInt(link.max());
                    }
                },
                buf -> {
                    int id = buf.readVarInt();
                    BlockPos plant = buf.readBlockPos();
                    int page = buf.readVarInt();
                    int total = buf.readVarInt();
                    int n = buf.readVarInt();
                    if (n < 0 || n > ClientPlantLinks.ROWS || total < n || page < 0
                            || page > Math.max(0, total - 1) / ClientPlantLinks.ROWS) {
                        throw new IllegalArgumentException("Invalid plant page");
                    }
                    List<PlantLink> list = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        list.add(new PlantLink(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt()));
                    }
                    return new PlantLinksPayload(id, plant, new ClientPlantLinks(page, total, List.copyOf(list)));
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(PlantLinksPayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player().containerMenu instanceof GeothermalPlantMenu menu
                        && menu.containerId == payload.menuId() && menu.getPlantPos().equals(payload.plant())) {
                    menu.acceptPage(payload.page());
                }
            });
        }
    }

    // 按服务端当前菜单定位设备，过期界面的操作不会作用到重建的机器。
    private static void withOpenPlant(IPayloadContext context, int id, Consumer<GeothermalPlantMenu> action) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.containerMenu instanceof GeothermalPlantMenu menu
                    && menu.containerId == id && menu.stillValid(player)) {
                action.accept(menu);
                menu.refresh(player);
            }
        });
    }

    public record RemoveLinkPayload(int menuId, BlockPos device) implements CustomPacketPayload {
        public static final Type<RemoveLinkPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "remove_link"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RemoveLinkPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RemoveLinkPayload::menuId, BlockPos.STREAM_CODEC, RemoveLinkPayload::device,
                RemoveLinkPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(RemoveLinkPayload payload, IPayloadContext context) {
            withOpenPlant(context, payload.menuId(), menu -> {
                if (menu.page().links().stream().anyMatch(link -> link.pos().equals(payload.device()))) {
                    menu.getPlant().removeLink(payload.device());
                }
            });
        }
    }

    public record RequestLinksPayload(int menuId, int page) implements CustomPacketPayload {
        public static final Type<RequestLinksPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "request_links"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestLinksPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RequestLinksPayload::menuId, ByteBufCodecs.VAR_INT, RequestLinksPayload::page,
                RequestLinksPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(RequestLinksPayload payload, IPayloadContext context) {
            withOpenPlant(context, payload.menuId(), menu -> menu.requestPage(payload.page()));
        }
    }

    public record ClearLinksPayload(int menuId) implements CustomPacketPayload {
        public static final Type<ClearLinksPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID, "clear_links"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClearLinksPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ClearLinksPayload::menuId, ClearLinksPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(ClearLinksPayload payload, IPayloadContext context) {
            withOpenPlant(context, payload.menuId(), menu -> menu.getPlant().clearLinks());
        }
    }
}
