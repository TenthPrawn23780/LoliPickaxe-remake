package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.network.packets.*;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.core.BlockPos;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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

import com.anotherstar.lolipickaxe.core.Factorial;

/** 网络包注册与定义（NeoForge 1.21.1：CustomPacketPayload + RegisterPayloadHandlersEvent）。 */
public class ModNetwork {

    private static final String VERSION = "1";
    /**
     * 由入口挂到 mod 事件总线（RegisterPayloadHandlersEvent）注册全部 33 个包。
     * 注册顺序即协议顺序，必须与 ports/PACKET-IDS.md 的 0..32 完全一致；
     * 方向按源本权威划分：27 个 C->S（playToServer）+ 6 个 S->C（playToClient）。
     */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION).versioned(VERSION);

        registrar.playToServer(OpenPickaxeMenuPacket.TYPE, OpenPickaxeMenuPacket.STREAM_CODEC, adapt(OpenPickaxeMenuPacket::handle));
        registrar.playToServer(OpenBlacklistMenuPacket.TYPE, OpenBlacklistMenuPacket.STREAM_CODEC, adapt(OpenBlacklistMenuPacket::handle));
        registrar.playToServer(ChangePagePacket.TYPE, ChangePagePacket.STREAM_CODEC, adapt(ChangePagePacket::handle));
        registrar.playToServer(SetPagePacket.TYPE, SetPagePacket.STREAM_CODEC, adapt(SetPagePacket::handle));
        registrar.playToServer(SetLinkFacePacket.TYPE, SetLinkFacePacket.STREAM_CODEC, adapt(SetLinkFacePacket::handle));
        registrar.playToServer(SetSearchPacket.TYPE, SetSearchPacket.STREAM_CODEC, adapt(SetSearchPacket::handle));
        registrar.playToServer(MineFluidPacket.TYPE, MineFluidPacket.STREAM_CODEC, adapt(MineFluidPacket::handle));
        registrar.playToClient(FluidCountsPacket.TYPE, FluidCountsPacket.STREAM_CODEC, adapt(FluidCountsPacket::handle));
        registrar.playToServer(UnbindLinkPacket.TYPE, UnbindLinkPacket.STREAM_CODEC, adapt(UnbindLinkPacket::handle));
        registrar.playToClient(SpecialEntriesPacket.TYPE, SpecialEntriesPacket.STREAM_CODEC, adapt(SpecialEntriesPacket::handle));
        registrar.playToServer(MoveSpecialPacket.TYPE, MoveSpecialPacket.STREAM_CODEC, adapt(MoveSpecialPacket::handle));
        registrar.playToServer(PrioritizeSpecialPacket.TYPE, PrioritizeSpecialPacket.STREAM_CODEC, adapt(PrioritizeSpecialPacket::handle));
        registrar.playToServer(SpecialClickPacket.TYPE, SpecialClickPacket.STREAM_CODEC, adapt(SpecialClickPacket::handle));
        registrar.playToClient(StorageDeltaPacket.TYPE, StorageDeltaPacket.STREAM_CODEC, adapt(StorageDeltaPacket::handle));
        registrar.playToClient(SpecialDeltaPacket.TYPE, SpecialDeltaPacket.STREAM_CODEC, adapt(SpecialDeltaPacket::handle));
        registrar.playToServer(UltimateAttackPacket.TYPE, UltimateAttackPacket.STREAM_CODEC, adapt(UltimateAttackPacket::handle));
        registrar.playToServer(SpaceFoldingPacket.TYPE, SpaceFoldingPacket.STREAM_CODEC, adapt(SpaceFoldingPacket::handle));
        registrar.playToServer(UpdatePasswordPacket.TYPE, UpdatePasswordPacket.STREAM_CODEC, adapt(UpdatePasswordPacket::handle));
        registrar.playToServer(SetPotionsPacket.TYPE, SetPotionsPacket.STREAM_CODEC, adapt(SetPotionsPacket::handle));
        registrar.playToServer(UpdateCardUrlPacket.TYPE, UpdateCardUrlPacket.STREAM_CODEC, adapt(UpdateCardUrlPacket::handle));
        registrar.playToServer(UpdateLoliSettingsPacket.TYPE, UpdateLoliSettingsPacket.STREAM_CODEC, adapt(UpdateLoliSettingsPacket::handle));
        registrar.playToServer(UpdateEnchantmentsPacket.TYPE, UpdateEnchantmentsPacket.STREAM_CODEC, adapt(UpdateEnchantmentsPacket::handle));
        registrar.playToServer(KillFacingPacket.TYPE, KillFacingPacket.STREAM_CODEC, adapt(KillFacingPacket::handle));
        registrar.playToServer(ForceEntityCleanupPacket.TYPE, ForceEntityCleanupPacket.STREAM_CODEC, adapt(ForceEntityCleanupPacket::handle));
        registrar.playToServer(RefreshHeldItemPacket.TYPE, RefreshHeldItemPacket.STREAM_CODEC, adapt(RefreshHeldItemPacket::handle));
        registrar.playToServer(SetSmallLoliConfigPacket.TYPE, SetSmallLoliConfigPacket.STREAM_CODEC, adapt(SetSmallLoliConfigPacket::handle));
        registrar.playToServer(SetGlobalConfigPacket.TYPE, SetGlobalConfigPacket.STREAM_CODEC, adapt(SetGlobalConfigPacket::handle));
        registrar.playToClient(ClientEffectPacket.TYPE, ClientEffectPacket.STREAM_CODEC, adapt(ClientEffectPacket::handle));
        registrar.playToClient(StorageCountsPacket.TYPE, StorageCountsPacket.STREAM_CODEC, adapt(StorageCountsPacket::handle));
        registrar.playToServer(FlightSyncPacket.TYPE, FlightSyncPacket.STREAM_CODEC, adapt(FlightSyncPacket::handle));
        registrar.playToServer(LeftAreaAttackPacket.TYPE, LeftAreaAttackPacket.STREAM_CODEC, adapt(LeftAreaAttackPacket::handle));
        registrar.playToServer(ClearAllLolisPacket.TYPE, ClearAllLolisPacket.STREAM_CODEC, adapt(ClearAllLolisPacket::handle));
        registrar.playToServer(OpenUltimateStoragePacket.TYPE, OpenUltimateStoragePacket.STREAM_CODEC, adapt(OpenUltimateStoragePacket::handle));
    }

    /** 把跨平台 handler 适配成 NeoForge 的 IPayloadHandler。 */
    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
            IPayloadHandler<T> adapt(java.util.function.BiConsumer<T, com.anotherstar.lolipickaxe.api.PacketContext> handler) {
        return com.anotherstar.lolipickaxe.api.neoforge.NeoForgePacketAdaptor.adapt(handler);
    }

    public static void sendOpenMenu() { PacketDistributor.sendToServer(new OpenPickaxeMenuPacket()); }

    public static void sendOpenBlacklist() { PacketDistributor.sendToServer(new OpenBlacklistMenuPacket()); }

    public static void sendChangePage(int delta) { PacketDistributor.sendToServer(new ChangePagePacket(delta)); }

    public static void sendSetPage(int page) { PacketDistributor.sendToServer(new SetPagePacket(page)); }

    public static void sendSearch(String text) { PacketDistributor.sendToServer(new SetSearchPacket(text)); }

    public static void sendMineFluid(net.minecraft.core.BlockPos pos) {
        PacketDistributor.sendToServer(new MineFluidPacket(pos));
    }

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

    public static void sendSpecials(ServerPlayer player, int containerId, com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new SpecialEntriesPacket(containerId, entries));
    }

    public static void sendFluidCounts(ServerPlayer player, int containerId, String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new FluidCountsPacket(containerId, ids, amounts));
    }

    public static void sendUnbindLink(BlockPos pos) {
        PacketDistributor.sendToServer(new UnbindLinkPacket(pos));
    }

    public static void sendLinkFace(BlockPos pos, int face, int mode, int type) {
        PacketDistributor.sendToServer(new SetLinkFacePacket(pos, face, mode, type));
    }

    public static void sendEnchant(String id, int level) { PacketDistributor.sendToServer(new UpdateEnchantmentsPacket(id, level)); }

    public static void sendPotions(java.util.List<String> effects, java.util.List<Integer> levels) {
        PacketDistributor.sendToServer(new SetPotionsPacket(effects, levels));
    }

    public static void sendSpaceFolding(String dim, double x, double y, double z) {
        PacketDistributor.sendToServer(new SpaceFoldingPacket(dim, x, y, z));
    }

    public static void sendCardUrl(String url) {
        PacketDistributor.sendToServer(new UpdateCardUrlPacket(url));
    }

    public static void sendLeftAreaAttack() { PacketDistributor.sendToServer(new LeftAreaAttackPacket()); }

    public static void sendClearAllLolis() { PacketDistributor.sendToServer(new ClearAllLolisPacket()); }

    public static void sendOpenUltimateStorage() { PacketDistributor.sendToServer(new OpenUltimateStoragePacket()); }

    /** 客户端 -> 服务端：同步萝莉持有者的飞行状态，服务端以此为准。 */
    public static void sendFlightSync(boolean flying) { PacketDistributor.sendToServer(new FlightSyncPacket(flying)); }

    public static void sendSmallLoliConfig(String key, String value) {
        PacketDistributor.sendToServer(new SetSmallLoliConfigPacket(key, value));
    }

    public static void sendGlobalConfig(String key, String value) {
        PacketDistributor.sendToServer(new SetGlobalConfigPacket(key, value));
    }

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击（实装效果）。 */
    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new ClientEffectPacket(type, ticks));
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageDelta(ServerPlayer player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new StorageDeltaPacket(containerId, slots, counts));
    }

    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new StorageCountsPacket(containerId, com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.clampPage(page), counts));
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
                // 包处理一律在主线程执行，这里再兜一次：玩家已断开/已移除就不动作。
                if (player == null || player.hasDisconnected() || player.isRemoved()) return;
                action.accept(player);
            });
        } finally {
            ctx.setHandled();
        }
    }

    /** 翻页 / 搜索类包的节流表：同一 tick 每个通道只处理一次，防止伪造包刷屏让服务端反复读写 NBT。 */
    private static final java.util.Map<java.util.UUID, int[]> LAST_MENU_ACTION_TICK =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 通道 0 = 翻页，通道 1 = 搜索；两条通道互不影响。 */
    public static final int ACTION_PAGE = 0;
    public static final int ACTION_SEARCH = 1;

    /**
     * 服务端限流：每个玩家每 tick 每个通道最多处理一个储物室菜单动作。
     * 正常点击 / 打字远低于这个频率，被限制的只会是异常发包。
     * 只会从 enqueueWork（主线程）里调用，因此数组写入不需要额外同步。
     */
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

    /** 服务端校验：玩家身上（快捷栏/背包/副手）是否真的有一把萝莉镐。 */
    public static net.minecraft.world.item.ItemStack heldPickaxe(ServerPlayer player) {
        var main = player.getMainHandItem();
        if (main.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return main;
        var off = player.getOffhandItem();
        if (off.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return off;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var st = player.getInventory().getItem(i);
            if (st.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return st;
        }
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    /** 只取主手/副手，用于“手持哪把就开哪把”的储物室路由。 */
    static net.minecraft.world.item.ItemStack handPickaxe(ServerPlayer player) {
        var main = player.getMainHandItem();
        if (main.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return main;
        var off = player.getOffhandItem();
        if (off.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return off;
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    public static void openUltimateStorage(ServerPlayer player) {
        if (!com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) return;
        if (player.containerMenu instanceof com.anotherstar.lolipickaxe.menu.UltimateStorageMenu) return;
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new com.anotherstar.lolipickaxe.menu.UltimateStorageMenu(id, inv),
                Component.translatable("container.lolipickaxe.ultimate_storage")));
    }

    public static void openLoliStorage(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) <= 0) return;
        // 首次打开时把玩家 UUID 绑进储物室编号（编号 = 玩家 UID + 100 位随机 + 时间）。
        com.anotherstar.lolipickaxe.storage.LoliStoreRepository.ensureId(stack, player.getUUID());
        // 已经在同一个容器里就不要再 openMenu：服务端在「已有容器」时会先
        // closeContainer() 再开新的，客户端会看到「开一次又关一次」。
        if (player.containerMenu instanceof LoliPickaxeMenu) return;
        Component title = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                ? Component.translatable("container.lolipickaxe.loli_pickaxe")
                : Component.translatable("container.lolipickaxe.small_loli_pickaxe");
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new LoliPickaxeMenu(id, inv, stack), title));
    }

    /** 服务端校验：身上任意一把萝莉带飞行升级即可放行飞行同步。 */
    public static boolean carriesFlightPickaxe(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var st = player.getInventory().getItem(i);
            if (st.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                    && LoliPickaxeLevels.get(st, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private ModNetwork() {}
}
