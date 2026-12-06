package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.packets.ChangePagePacket;
import com.anotherstar.lolipickaxe.network.packets.ClearAllLolisPacket;
import com.anotherstar.lolipickaxe.network.packets.ClientEffectPacket;
import com.anotherstar.lolipickaxe.network.packets.FlightSyncPacket;
import com.anotherstar.lolipickaxe.network.packets.FluidCountsPacket;
import com.anotherstar.lolipickaxe.network.packets.ForceEntityCleanupPacket;
import com.anotherstar.lolipickaxe.network.packets.KillFacingPacket;
import com.anotherstar.lolipickaxe.network.packets.LeftAreaAttackPacket;
import com.anotherstar.lolipickaxe.network.packets.MineFluidPacket;
import com.anotherstar.lolipickaxe.network.packets.MoveSpecialPacket;
import com.anotherstar.lolipickaxe.network.packets.OpenBlacklistMenuPacket;
import com.anotherstar.lolipickaxe.network.packets.OpenPickaxeMenuPacket;
import com.anotherstar.lolipickaxe.network.packets.OpenUltimateStoragePacket;
import com.anotherstar.lolipickaxe.network.packets.PrioritizeSpecialPacket;
import com.anotherstar.lolipickaxe.network.packets.RefreshHeldItemPacket;
import com.anotherstar.lolipickaxe.network.packets.SetGlobalConfigPacket;
import com.anotherstar.lolipickaxe.network.packets.SetLinkFacePacket;
import com.anotherstar.lolipickaxe.network.packets.SetPagePacket;
import com.anotherstar.lolipickaxe.network.packets.SetPotionsPacket;
import com.anotherstar.lolipickaxe.network.packets.SetSearchPacket;
import com.anotherstar.lolipickaxe.network.packets.SetSmallLoliConfigPacket;
import com.anotherstar.lolipickaxe.network.packets.SpaceFoldingPacket;
import com.anotherstar.lolipickaxe.network.packets.SpecialClickPacket;
import com.anotherstar.lolipickaxe.network.packets.SpecialDeltaPacket;
import com.anotherstar.lolipickaxe.network.packets.SpecialEntriesPacket;
import com.anotherstar.lolipickaxe.network.packets.StorageCountsPacket;
import com.anotherstar.lolipickaxe.network.packets.StorageDeltaPacket;
import com.anotherstar.lolipickaxe.network.packets.UltimateAttackPacket;
import com.anotherstar.lolipickaxe.network.packets.UnbindLinkPacket;
import com.anotherstar.lolipickaxe.network.packets.UpdateCardUrlPacket;
import com.anotherstar.lolipickaxe.network.packets.UpdateEnchantmentsPacket;
import com.anotherstar.lolipickaxe.network.packets.UpdateLoliSettingsPacket;
import com.anotherstar.lolipickaxe.network.packets.UpdatePasswordPacket;
import com.anotherstar.lolipickaxe.network.PacketContextHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 网络包注册与发包门面（NeoForge 1.21.1）。
 *
 * <p>注册顺序即协议 id，必须与 {@code ports/PACKET-IDS.md} 完全一致（0..32）。
 * NeoForge 用 {@link RegisterPayloadHandlersEvent} + CustomPacketPayload/StreamCodec；
 * 唯一注册入口 build 后从本类的 {@link #register} 调用，包 id 用 versioned("1") 固定。</p>
 */
public class ModNetwork {

    private static final String VERSION = "1";

    /**
     * 由 mod 构造阶段挂到 mod 事件总线：
     * {@code ModLoadingContext.get().getModEventBus().addListener(ModNetwork::register);}
     */
    public static void register(RegisterPayloadHandlersEvent event) {
        // 单一 versioned registrar，等价于 Forge 的 SimpleChannel 版本握手。
        PayloadRegistrar registrar = event.registrar(Constants.MODID).versioned(VERSION);

        // 顺序 == PACKET-IDS.md。TYPE/STREAM_CODEC 由各包类提供。
        registrar.playToServer(OpenPickaxeMenuPacket.TYPE, OpenPickaxeMenuPacket.STREAM_CODEC, handler(OpenPickaxeMenuPacket::handle));
        registrar.playToServer(OpenBlacklistMenuPacket.TYPE, OpenBlacklistMenuPacket.STREAM_CODEC, handler(OpenBlacklistMenuPacket::handle));
        registrar.playToServer(ChangePagePacket.TYPE, ChangePagePacket.STREAM_CODEC, handler(ChangePagePacket::handle));
        registrar.playToServer(SetPagePacket.TYPE, SetPagePacket.STREAM_CODEC, handler(SetPagePacket::handle));
        registrar.playToServer(SetLinkFacePacket.TYPE, SetLinkFacePacket.STREAM_CODEC, handler(SetLinkFacePacket::handle));
        registrar.playToServer(SetSearchPacket.TYPE, SetSearchPacket.STREAM_CODEC, handler(SetSearchPacket::handle));
        registrar.playToServer(MineFluidPacket.TYPE, MineFluidPacket.STREAM_CODEC, handler(MineFluidPacket::handle));
        registrar.playToClient(FluidCountsPacket.TYPE, FluidCountsPacket.STREAM_CODEC, handler(FluidCountsPacket::handle));
        registrar.playToServer(UnbindLinkPacket.TYPE, UnbindLinkPacket.STREAM_CODEC, handler(UnbindLinkPacket::handle));
        registrar.playToClient(SpecialEntriesPacket.TYPE, SpecialEntriesPacket.STREAM_CODEC, handler(SpecialEntriesPacket::handle));
        registrar.playToServer(MoveSpecialPacket.TYPE, MoveSpecialPacket.STREAM_CODEC, handler(MoveSpecialPacket::handle));
        registrar.playToServer(PrioritizeSpecialPacket.TYPE, PrioritizeSpecialPacket.STREAM_CODEC, handler(PrioritizeSpecialPacket::handle));
        registrar.playToServer(SpecialClickPacket.TYPE, SpecialClickPacket.STREAM_CODEC, handler(SpecialClickPacket::handle));
        registrar.playToClient(StorageDeltaPacket.TYPE, StorageDeltaPacket.STREAM_CODEC, handler(StorageDeltaPacket::handle));
        registrar.playToClient(SpecialDeltaPacket.TYPE, SpecialDeltaPacket.STREAM_CODEC, handler(SpecialDeltaPacket::handle));
        registrar.playToServer(UltimateAttackPacket.TYPE, UltimateAttackPacket.STREAM_CODEC, handler(UltimateAttackPacket::handle));
        registrar.playToServer(SpaceFoldingPacket.TYPE, SpaceFoldingPacket.STREAM_CODEC, handler(SpaceFoldingPacket::handle));
        registrar.playToClient(UpdatePasswordPacket.TYPE, UpdatePasswordPacket.STREAM_CODEC, handler(UpdatePasswordPacket::handle));
        registrar.playToClient(SetPotionsPacket.TYPE, SetPotionsPacket.STREAM_CODEC, handler(SetPotionsPacket::handle));
        registrar.playToClient(UpdateCardUrlPacket.TYPE, UpdateCardUrlPacket.STREAM_CODEC, handler(UpdateCardUrlPacket::handle));
        registrar.playToServer(UpdateLoliSettingsPacket.TYPE, UpdateLoliSettingsPacket.STREAM_CODEC, handler(UpdateLoliSettingsPacket::handle));
        registrar.playToClient(UpdateEnchantmentsPacket.TYPE, UpdateEnchantmentsPacket.STREAM_CODEC, handler(UpdateEnchantmentsPacket::handle));
        registrar.playToServer(KillFacingPacket.TYPE, KillFacingPacket.STREAM_CODEC, handler(KillFacingPacket::handle));
        registrar.playToServer(ForceEntityCleanupPacket.TYPE, ForceEntityCleanupPacket.STREAM_CODEC, handler(ForceEntityCleanupPacket::handle));
        registrar.playToClient(RefreshHeldItemPacket.TYPE, RefreshHeldItemPacket.STREAM_CODEC, handler(RefreshHeldItemPacket::handle));
        registrar.playToServer(SetSmallLoliConfigPacket.TYPE, SetSmallLoliConfigPacket.STREAM_CODEC, handler(SetSmallLoliConfigPacket::handle));
        registrar.playToServer(SetGlobalConfigPacket.TYPE, SetGlobalConfigPacket.STREAM_CODEC, handler(SetGlobalConfigPacket::handle));
        registrar.playToClient(ClientEffectPacket.TYPE, ClientEffectPacket.STREAM_CODEC, handler(ClientEffectPacket::handle));
        registrar.playToClient(StorageCountsPacket.TYPE, StorageCountsPacket.STREAM_CODEC, handler(StorageCountsPacket::handle));
        registrar.playToServer(FlightSyncPacket.TYPE, FlightSyncPacket.STREAM_CODEC, handler(FlightSyncPacket::handle));
        registrar.playToClient(LeftAreaAttackPacket.TYPE, LeftAreaAttackPacket.STREAM_CODEC, handler(LeftAreaAttackPacket::handle));
        registrar.playToServer(ClearAllLolisPacket.TYPE, ClearAllLolisPacket.STREAM_CODEC, handler(ClearAllLolisPacket::handle));
        registrar.playToServer(OpenUltimateStoragePacket.TYPE, OpenUltimateStoragePacket.STREAM_CODEC, handler(OpenUltimateStoragePacket::handle));
    }

    /** 把包类的 handle(PacketContext) 适配成 NeoForge 的 IPayloadHandler<T>。 */
    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
            IPayloadHandler<T> handler(java.util.function.BiConsumer<T, com.anotherstar.lolipickaxe.api.PacketContext> h) {
        return (packet, ctx) -> h.accept(packet, PacketContextHolder.of(ctx));
    }

    // ---- 发包门面（保持原 Forge 版所有方法签名与业务语义不变） ----

    public static void sendOpenMenu() { PacketDistributor.sendToServer(new OpenPickaxeMenuPacket()); }

    public static void sendOpenBlacklist() { PacketDistributor.sendToServer(new OpenBlacklistMenuPacket()); }

    public static void sendChangePage(int delta) { PacketDistributor.sendToServer(new ChangePagePacket(delta)); }

    public static void sendSetPage(int page) { PacketDistributor.sendToServer(new SetPagePacket(page)); }

    public static void sendSearch(String text) { PacketDistributor.sendToServer(new SetSearchPacket(text)); }

    public static void sendMineFluid(BlockPos pos) { PacketDistributor.sendToServer(new MineFluidPacket(pos)); }

    public static void sendSpecialClick(int slot, int button) {
        PacketDistributor.sendToServer(new SpecialClickPacket(slot, button));
    }

    public static void sendPrioritizeSpecial(int kind, String id) {
        PacketDistributor.sendToServer(new PrioritizeSpecialPacket(kind, id));
    }

    public static void sendMoveSpecial(int kind, String id, int page, int slot) {
        PacketDistributor.sendToServer(new MoveSpecialPacket(kind, id, page, slot));
    }

    public static void sendUltimateAttack(int entityId) {
        PacketDistributor.sendToServer(new UltimateAttackPacket(entityId));
    }

    public static void sendSpecialDelta(ServerPlayer player, int containerId, int[] removed,
                                        com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new SpecialDeltaPacket(containerId, removed, changed));
    }

    public static void sendSpecials(ServerPlayer player, int containerId,
                                    com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new SpecialEntriesPacket(containerId, entries));
    }

    public static void sendFluidCounts(ServerPlayer player, int containerId, String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new FluidCountsPacket(containerId, ids, amounts));
    }

    public static void sendUnbindLink(BlockPos pos) { PacketDistributor.sendToServer(new UnbindLinkPacket(pos)); }

    public static void sendLinkFace(BlockPos pos, int face, int mode, int type) {
        PacketDistributor.sendToServer(new SetLinkFacePacket(pos, face, mode, type));
    }

    public static void sendEnchant(String id, int level) {
        PacketDistributor.sendToServer(new UpdateEnchantmentsPacket(id, level));
    }

    public static void sendPotions(java.util.List<String> effects, java.util.List<Integer> levels) {
        PacketDistributor.sendToServer(new SetPotionsPacket(effects, levels));
    }

    public static void sendSpaceFolding(String dim, double x, double y, double z) {
        PacketDistributor.sendToServer(new SpaceFoldingPacket(dim, x, y, z));
    }

    public static void sendCardUrl(String url) { PacketDistributor.sendToServer(new UpdateCardUrlPacket(url)); }

    public static void sendLeftAreaAttack() { PacketDistributor.sendToServer(new LeftAreaAttackPacket()); }

    public static void sendClearAllLolis() { PacketDistributor.sendToServer(new ClearAllLolisPacket()); }

    public static void sendOpenUltimateStorage() { PacketDistributor.sendToServer(new OpenUltimateStoragePacket()); }

    public static void sendFlightSync(boolean flying) { PacketDistributor.sendToServer(new FlightSyncPacket(flying)); }

    public static void sendSmallLoliConfig(String key, String value) {
        PacketDistributor.sendToServer(new SetSmallLoliConfigPacket(key, value));
    }

    public static void sendGlobalConfig(String key, String value) {
        PacketDistributor.sendToServer(new SetGlobalConfigPacket(key, value));
    }

    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new ClientEffectPacket(type, ticks));
    }

    public static void sendStorageDelta(ServerPlayer player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new StorageDeltaPacket(containerId, slots, counts));
    }

    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player,
                new StorageCountsPacket(containerId, com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.clampPage(page), counts));
    }

    /**
     * 服务端包统一入口。包只依赖 {@link com.anotherstar.lolipickaxe.api.PacketContext}，
     * 由 NeoForge 适配层把 IPayloadContext 包装进来。
     */
    public static void work(com.anotherstar.lolipickaxe.api.PacketContext ctx,
                            java.util.function.Consumer<ServerPlayer> action) {
        try {
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.player();
                if (player == null || player.hasDisconnected() || player.isRemoved()) return;
                action.accept(player);
            });
        } finally {
            ctx.setHandled();
        }
    }

    /** 翻页 / 搜索类包的节流表：同一 tick 每个通道只处理一次。 */
    private static final java.util.Map<java.util.UUID, int[]> LAST_MENU_ACTION_TICK =
            new java.util.concurrent.ConcurrentHashMap<>();

    public static final int ACTION_PAGE = 0;
    public static final int ACTION_SEARCH = 1;

    public static boolean allowMenuAction(ServerPlayer player, int channel) {
        if (player == null || channel < 0 || channel > 1) return false;
        java.util.UUID id = player.getUUID();
        int tick = player.tickCount;
        int[] last = LAST_MENU_ACTION_TICK.get(id);
        if (last == null) {
            if (LAST_MENU_ACTION_TICK.size() > 256) LAST_MENU_ACTION_TICK.clear();
            last = new int[] {Integer.MIN_VALUE, Integer.MIN_VALUE};
            LAST_MENU_ACTION_TICK.put(id, last);
        }
        if (last[channel] == tick) return false;
        last[channel] = tick;
        return true;
    }

    public static ItemStack heldPickaxe(ServerPlayer player) {
        var main = player.getMainHandItem();
        if (main.getItem() instanceof SmallLoliPickaxeItem) return main;
        var off = player.getOffhandItem();
        if (off.getItem() instanceof SmallLoliPickaxeItem) return off;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var st = player.getInventory().getItem(i);
            if (st.getItem() instanceof SmallLoliPickaxeItem) return st;
        }
        return ItemStack.EMPTY;
    }

    static ItemStack handPickaxe(ServerPlayer player) {
        var main = player.getMainHandItem();
        if (main.getItem() instanceof SmallLoliPickaxeItem) return main;
        var off = player.getOffhandItem();
        if (off.getItem() instanceof SmallLoliPickaxeItem) return off;
        return ItemStack.EMPTY;
    }

    public static void openUltimateStorage(ServerPlayer player) {
        if (!com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) return;
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new com.anotherstar.lolipickaxe.menu.UltimateStorageMenu(id, inv),
                Component.translatable("container.lolipickaxe.ultimate_storage")));
    }

    public static void openLoliStorage(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) <= 0) return;
        Component title = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                ? Component.translatable("container.lolipickaxe.loli_pickaxe")
                : Component.translatable("container.lolipickaxe.small_loli_pickaxe");
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new LoliPickaxeMenu(id, inv, stack), title));
    }

    public static boolean carriesFlightPickaxe(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var st = player.getInventory().getItem(i);
            if (st.getItem() instanceof SmallLoliPickaxeItem
                    && LoliPickaxeLevels.get(st, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private ModNetwork() {}
}
