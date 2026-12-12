package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.packets.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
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
    /** 包注册：服务端接收方向（C→S）。 */
    public static void register() {
        // C→S：27 个包（权威方向，见 PACKET-IDS.md）
        PayloadTypeRegistry.playC2S().register(OpenPickaxeMenuPacket.TYPE, OpenPickaxeMenuPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(OpenBlacklistMenuPacket.TYPE, OpenBlacklistMenuPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ChangePagePacket.TYPE, ChangePagePacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SetPagePacket.TYPE, SetPagePacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SetLinkFacePacket.TYPE, SetLinkFacePacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SetSearchPacket.TYPE, SetSearchPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(MineFluidPacket.TYPE, MineFluidPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(UnbindLinkPacket.TYPE, UnbindLinkPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(MoveSpecialPacket.TYPE, MoveSpecialPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(PrioritizeSpecialPacket.TYPE, PrioritizeSpecialPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SpecialClickPacket.TYPE, SpecialClickPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(UpdateLoliSettingsPacket.TYPE, UpdateLoliSettingsPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(KillFacingPacket.TYPE, KillFacingPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ForceEntityCleanupPacket.TYPE, ForceEntityCleanupPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SetSmallLoliConfigPacket.TYPE, SetSmallLoliConfigPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SetGlobalConfigPacket.TYPE, SetGlobalConfigPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ClearAllLolisPacket.TYPE, ClearAllLolisPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(OpenUltimateStoragePacket.TYPE, OpenUltimateStoragePacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(UltimateAttackPacket.TYPE, UltimateAttackPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SpaceFoldingPacket.TYPE, SpaceFoldingPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(UpdatePasswordPacket.TYPE, UpdatePasswordPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SetPotionsPacket.TYPE, SetPotionsPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(UpdateCardUrlPacket.TYPE, UpdateCardUrlPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(UpdateEnchantmentsPacket.TYPE, UpdateEnchantmentsPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(RefreshHeldItemPacket.TYPE, RefreshHeldItemPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(FlightSyncPacket.TYPE, FlightSyncPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(LeftAreaAttackPacket.TYPE, LeftAreaAttackPacket.STREAM_CODEC);
        serverReceiver(OpenPickaxeMenuPacket.TYPE, OpenPickaxeMenuPacket::handle);
        serverReceiver(OpenBlacklistMenuPacket.TYPE, OpenBlacklistMenuPacket::handle);
        serverReceiver(ChangePagePacket.TYPE, ChangePagePacket::handle);
        serverReceiver(SetPagePacket.TYPE, SetPagePacket::handle);
        serverReceiver(SetLinkFacePacket.TYPE, SetLinkFacePacket::handle);
        serverReceiver(SetSearchPacket.TYPE, SetSearchPacket::handle);
        serverReceiver(MineFluidPacket.TYPE, MineFluidPacket::handle);
        serverReceiver(UnbindLinkPacket.TYPE, UnbindLinkPacket::handle);
        serverReceiver(MoveSpecialPacket.TYPE, MoveSpecialPacket::handle);
        serverReceiver(PrioritizeSpecialPacket.TYPE, PrioritizeSpecialPacket::handle);
        serverReceiver(SpecialClickPacket.TYPE, SpecialClickPacket::handle);
        serverReceiver(UpdateLoliSettingsPacket.TYPE, UpdateLoliSettingsPacket::handle);
        serverReceiver(KillFacingPacket.TYPE, KillFacingPacket::handle);
        serverReceiver(ForceEntityCleanupPacket.TYPE, ForceEntityCleanupPacket::handle);
        serverReceiver(SetSmallLoliConfigPacket.TYPE, SetSmallLoliConfigPacket::handle);
        serverReceiver(SetGlobalConfigPacket.TYPE, SetGlobalConfigPacket::handle);
        serverReceiver(ClearAllLolisPacket.TYPE, ClearAllLolisPacket::handle);
        serverReceiver(OpenUltimateStoragePacket.TYPE, OpenUltimateStoragePacket::handle);
        serverReceiver(UltimateAttackPacket.TYPE, UltimateAttackPacket::handle);
        serverReceiver(SpaceFoldingPacket.TYPE, SpaceFoldingPacket::handle);
        serverReceiver(UpdatePasswordPacket.TYPE, UpdatePasswordPacket::handle);
        serverReceiver(SetPotionsPacket.TYPE, SetPotionsPacket::handle);
        serverReceiver(UpdateCardUrlPacket.TYPE, UpdateCardUrlPacket::handle);
        serverReceiver(UpdateEnchantmentsPacket.TYPE, UpdateEnchantmentsPacket::handle);
        serverReceiver(RefreshHeldItemPacket.TYPE, RefreshHeldItemPacket::handle);
        serverReceiver(FlightSyncPacket.TYPE, FlightSyncPacket::handle);
        serverReceiver(LeftAreaAttackPacket.TYPE, LeftAreaAttackPacket::handle);
        // S→C 的 payload 类型也必须在双端注册：服务端发包时要用 S2C 注册表编码。
        registerServerToClientTypes();
    }

    /** S→C：6 个包（权威方向，见 PACKET-IDS.md），双端都要注册类型。 */
    private static void registerServerToClientTypes() {
        PayloadTypeRegistry.playS2C().register(FluidCountsPacket.TYPE, FluidCountsPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SpecialEntriesPacket.TYPE, SpecialEntriesPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(StorageDeltaPacket.TYPE, StorageDeltaPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SpecialDeltaPacket.TYPE, SpecialDeltaPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(ClientEffectPacket.TYPE, ClientEffectPacket.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(StorageCountsPacket.TYPE, StorageCountsPacket.STREAM_CODEC);
    }

    /** 客户端注册（S→C 方向的接收器；类型已在公共 register() 注册）。 */
    public static void registerClient() {
        clientReceiver(FluidCountsPacket.TYPE, FluidCountsPacket::handle);
        clientReceiver(SpecialEntriesPacket.TYPE, SpecialEntriesPacket::handle);
        clientReceiver(StorageDeltaPacket.TYPE, StorageDeltaPacket::handle);
        clientReceiver(SpecialDeltaPacket.TYPE, SpecialDeltaPacket::handle);
        clientReceiver(ClientEffectPacket.TYPE, ClientEffectPacket::handle);
        clientReceiver(StorageCountsPacket.TYPE, StorageCountsPacket::handle);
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

    /**
     * 打开某把萝莉自己的储物室。
     *
     * <p>规则（与源本一致）：氪金萝莉直接可以开；普通萝莉必须先装「下界之星」升级。
     * 不满足条件时给玩家一条提示，而不是静默什么都不做——以前静默失败，
     * 玩家看到的就是「按键没反应、打不开储物室」。</p>
     */
    public static void openLoliStorage(ServerPlayer player, ItemStack stack) {
        if (player == null) return;
        if (stack == null || stack.isEmpty()
                || !(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) {
            player.displayClientMessage(Component.translatable("message.lolipickaxe.need_loli"), true);
            return;
        }
        boolean ultimate = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
        if (!ultimate && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) <= 0) {
            player.displayClientMessage(Component.translatable("message.lolipickaxe.need_backpack"), true);
            return;
        }
        Component title = ultimate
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
