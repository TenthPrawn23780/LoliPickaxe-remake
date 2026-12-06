package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.packets.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;

/**
 * 网络包注册与发包门面（Fabric 1.21.1）。
 *
 * <p>注册顺序即协议 id，必须与 {@code ports/PACKET-IDS.md} 完全一致（0..32）。
 * 包 id 直接用各包 TYPE 的 path（p0..p32），IDs 在包类的 TYPE 中定义；
 * 每个包实现 CustomPacketPayload，编解码使用 RegistryFriendlyByteBuf StreamCodec。</p>
 */
public class ModNetwork {

    /** 包注册：服务端接收方向（C→S）。在 Fabric 通用入口调用。 */
    public static void register() {
        // 顺序 == PACKET-IDS.md；TYPE/STREAM_CODEC 由各包类提供。
        serverReceiver(OpenPickaxeMenuPacket.TYPE, OpenPickaxeMenuPacket::handle);
        serverReceiver(OpenBlacklistMenuPacket.TYPE, OpenBlacklistMenuPacket::handle);
        serverReceiver(ChangePagePacket.TYPE, ChangePagePacket::handle);
        serverReceiver(SetPagePacket.TYPE, SetPagePacket::handle);
        serverReceiver(SetLinkFacePacket.TYPE, SetLinkFacePacket::handle);
        serverReceiver(SetSearchPacket.TYPE, SetSearchPacket::handle);
        serverReceiver(MineFluidPacket.TYPE, MineFluidPacket::handle);
        serverReceiver(FluidCountsPacket.TYPE, FluidCountsPacket::handle);
        serverReceiver(UnbindLinkPacket.TYPE, UnbindLinkPacket::handle);
        serverReceiver(SpecialEntriesPacket.TYPE, SpecialEntriesPacket::handle);
        serverReceiver(MoveSpecialPacket.TYPE, MoveSpecialPacket::handle);
        serverReceiver(PrioritizeSpecialPacket.TYPE, PrioritizeSpecialPacket::handle);
        serverReceiver(SpecialClickPacket.TYPE, SpecialClickPacket::handle);
        serverReceiver(StorageDeltaPacket.TYPE, StorageDeltaPacket::handle);
        serverReceiver(SpecialDeltaPacket.TYPE, SpecialDeltaPacket::handle);
        serverReceiver(UltimateAttackPacket.TYPE, UltimateAttackPacket::handle);
        serverReceiver(SpaceFoldingPacket.TYPE, SpaceFoldingPacket::handle);
        serverReceiver(UpdatePasswordPacket.TYPE, UpdatePasswordPacket::handle);
        serverReceiver(SetPotionsPacket.TYPE, SetPotionsPacket::handle);
        serverReceiver(UpdateCardUrlPacket.TYPE, UpdateCardUrlPacket::handle);
        serverReceiver(UpdateLoliSettingsPacket.TYPE, UpdateLoliSettingsPacket::handle);
        serverReceiver(UpdateEnchantmentsPacket.TYPE, UpdateEnchantmentsPacket::handle);
        serverReceiver(KillFacingPacket.TYPE, KillFacingPacket::handle);
        serverReceiver(ForceEntityCleanupPacket.TYPE, ForceEntityCleanupPacket::handle);
        serverReceiver(RefreshHeldItemPacket.TYPE, RefreshHeldItemPacket::handle);
        serverReceiver(SetSmallLoliConfigPacket.TYPE, SetSmallLoliConfigPacket::handle);
        serverReceiver(SetGlobalConfigPacket.TYPE, SetGlobalConfigPacket::handle);
        serverReceiver(ClientEffectPacket.TYPE, ClientEffectPacket::handle);
        serverReceiver(StorageCountsPacket.TYPE, StorageCountsPacket::handle);
        serverReceiver(FlightSyncPacket.TYPE, FlightSyncPacket::handle);
        serverReceiver(LeftAreaAttackPacket.TYPE, LeftAreaAttackPacket::handle);
        serverReceiver(ClearAllLolisPacket.TYPE, ClearAllLolisPacket::handle);
        serverReceiver(OpenUltimateStoragePacket.TYPE, OpenUltimateStoragePacket::handle);
    }

    /** 客户端注册（在 Fabric 客户端入口调用，S→C 方向）。 */
    public static void registerClient() {
        // 客户端同样按 PACKET-IDS.md 顺序全部注册，避免遗漏任一包类型。
        clientReceiver(OpenPickaxeMenuPacket.TYPE, OpenPickaxeMenuPacket::handle);
        clientReceiver(OpenBlacklistMenuPacket.TYPE, OpenBlacklistMenuPacket::handle);
        clientReceiver(ChangePagePacket.TYPE, ChangePagePacket::handle);
        clientReceiver(SetPagePacket.TYPE, SetPagePacket::handle);
        clientReceiver(SetLinkFacePacket.TYPE, SetLinkFacePacket::handle);
        clientReceiver(SetSearchPacket.TYPE, SetSearchPacket::handle);
        clientReceiver(MineFluidPacket.TYPE, MineFluidPacket::handle);
        clientReceiver(FluidCountsPacket.TYPE, FluidCountsPacket::handle);
        clientReceiver(UnbindLinkPacket.TYPE, UnbindLinkPacket::handle);
        clientReceiver(SpecialEntriesPacket.TYPE, SpecialEntriesPacket::handle);
        clientReceiver(MoveSpecialPacket.TYPE, MoveSpecialPacket::handle);
        clientReceiver(PrioritizeSpecialPacket.TYPE, PrioritizeSpecialPacket::handle);
        clientReceiver(SpecialClickPacket.TYPE, SpecialClickPacket::handle);
        clientReceiver(StorageDeltaPacket.TYPE, StorageDeltaPacket::handle);
        clientReceiver(SpecialDeltaPacket.TYPE, SpecialDeltaPacket::handle);
        clientReceiver(UltimateAttackPacket.TYPE, UltimateAttackPacket::handle);
        clientReceiver(SpaceFoldingPacket.TYPE, SpaceFoldingPacket::handle);
        clientReceiver(UpdatePasswordPacket.TYPE, UpdatePasswordPacket::handle);
        clientReceiver(SetPotionsPacket.TYPE, SetPotionsPacket::handle);
        clientReceiver(UpdateCardUrlPacket.TYPE, UpdateCardUrlPacket::handle);
        clientReceiver(UpdateLoliSettingsPacket.TYPE, UpdateLoliSettingsPacket::handle);
        clientReceiver(UpdateEnchantmentsPacket.TYPE, UpdateEnchantmentsPacket::handle);
        clientReceiver(KillFacingPacket.TYPE, KillFacingPacket::handle);
        clientReceiver(ForceEntityCleanupPacket.TYPE, ForceEntityCleanupPacket::handle);
        clientReceiver(RefreshHeldItemPacket.TYPE, RefreshHeldItemPacket::handle);
        clientReceiver(SetSmallLoliConfigPacket.TYPE, SetSmallLoliConfigPacket::handle);
        clientReceiver(SetGlobalConfigPacket.TYPE, SetGlobalConfigPacket::handle);
        clientReceiver(ClientEffectPacket.TYPE, ClientEffectPacket::handle);
        clientReceiver(StorageCountsPacket.TYPE, StorageCountsPacket::handle);
        clientReceiver(FlightSyncPacket.TYPE, FlightSyncPacket::handle);
        clientReceiver(LeftAreaAttackPacket.TYPE, LeftAreaAttackPacket::handle);
        clientReceiver(ClearAllLolisPacket.TYPE, ClearAllLolisPacket::handle);
        clientReceiver(OpenUltimateStoragePacket.TYPE, OpenUltimateStoragePacket::handle);
    }

    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
            void serverReceiver(net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<T> type,
                                java.util.function.BiConsumer<T, com.anotherstar.lolipickaxe.api.PacketContext> h) {
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            ServerPlayer player = context.player();
            player.server.execute(() -> h.accept(payload, PacketContextHolder.server(player)));
        });
    }

    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
            void clientReceiver(net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<T> type,
                                java.util.function.BiConsumer<T, com.anotherstar.lolipickaxe.api.PacketContext> h) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) ->
                h.accept(payload, PacketContextHolder.client()));
    }

    // ---- 发包门面（保持原 Fabric 版所有方法签名与业务语义不变） ----

    public static void sendOpenMenu() { ClientPlayNetworking.send(new OpenPickaxeMenuPacket()); }

    public static void sendOpenBlacklist() { ClientPlayNetworking.send(new OpenBlacklistMenuPacket()); }

    public static void sendChangePage(int delta) { ClientPlayNetworking.send(new ChangePagePacket(delta)); }

    public static void sendSetPage(int page) { ClientPlayNetworking.send(new SetPagePacket(page)); }

    public static void sendSearch(String text) { ClientPlayNetworking.send(new SetSearchPacket(text)); }

    public static void sendMineFluid(net.minecraft.core.BlockPos pos) { ClientPlayNetworking.send(new MineFluidPacket(pos)); }

    public static void sendSpecialClick(int slot, int button) {
        ClientPlayNetworking.send(new SpecialClickPacket(slot, button));
    }

    public static void sendPrioritizeSpecial(int kind, String id) {
        ClientPlayNetworking.send(new PrioritizeSpecialPacket(kind, id));
    }

    public static void sendMoveSpecial(int kind, String id, int page, int slot) {
        ClientPlayNetworking.send(new MoveSpecialPacket(kind, id, page, slot));
    }

    public static void sendUltimateAttack(int entityId) {
        ClientPlayNetworking.send(new UltimateAttackPacket(entityId));
    }

    public static void sendSpecialDelta(ServerPlayer player, int containerId, int[] removed,
                                        com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        if (player == null || player.hasDisconnected()) return;
        ServerPlayNetworking.send(player, new SpecialDeltaPacket(containerId, removed, changed));
    }

    public static void sendSpecials(ServerPlayer player, int containerId,
                                    com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        ServerPlayNetworking.send(player, new SpecialEntriesPacket(containerId, entries));
    }

    public static void sendFluidCounts(ServerPlayer player, int containerId, String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        ServerPlayNetworking.send(player, new FluidCountsPacket(containerId, ids, amounts));
    }

    public static void sendUnbindLink(BlockPos pos) { ClientPlayNetworking.send(new UnbindLinkPacket(pos)); }

    public static void sendLinkFace(BlockPos pos, int face, int mode, int type) {
        ClientPlayNetworking.send(new SetLinkFacePacket(pos, face, mode, type));
    }

    public static void sendEnchant(String id, int level) {
        ClientPlayNetworking.send(new UpdateEnchantmentsPacket(id, level));
    }

    public static void sendPotions(java.util.List<String> effects, java.util.List<Integer> levels) {
        ClientPlayNetworking.send(new SetPotionsPacket(effects, levels));
    }

    public static void sendSpaceFolding(String dim, double x, double y, double z) {
        ClientPlayNetworking.send(new SpaceFoldingPacket(dim, x, y, z));
    }

    public static void sendCardUrl(String url) { ClientPlayNetworking.send(new UpdateCardUrlPacket(url)); }

    public static void sendLeftAreaAttack() { ClientPlayNetworking.send(new LeftAreaAttackPacket()); }

    public static void sendClearAllLolis() { ClientPlayNetworking.send(new ClearAllLolisPacket()); }

    public static void sendOpenUltimateStorage() { ClientPlayNetworking.send(new OpenUltimateStoragePacket()); }

    /** 客户端 -> 服务端：同步萝莉持有者的飞行状态，服务端以此为准。 */
    public static void sendFlightSync(boolean flying) { ClientPlayNetworking.send(new FlightSyncPacket(flying)); }

    public static void sendSmallLoliConfig(String key, String value) {
        ClientPlayNetworking.send(new SetSmallLoliConfigPacket(key, value));
    }

    public static void sendGlobalConfig(String key, String value) {
        ClientPlayNetworking.send(new SetGlobalConfigPacket(key, value));
    }

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击（实装效果）。 */
    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        ServerPlayNetworking.send(player, new ClientEffectPacket(type, ticks));
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageDelta(ServerPlayer player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        ServerPlayNetworking.send(player, new StorageDeltaPacket(containerId, slots, counts));
    }

    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        ServerPlayNetworking.send(player, new StorageCountsPacket(containerId,
                com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.clampPage(page), counts));
    }

    /** 服务端包统一入口：包只依赖 PacketContext。 */
    public static void work(com.anotherstar.lolipickaxe.api.PacketContext ctx,
                            java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> action) {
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

    /** 只取主手/副手，用于“手持哪把就开哪把”的储物室路由。 */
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

    /** 服务端校验：身上任意一把萝莉带飞行升级即可放行飞行同步。 */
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
