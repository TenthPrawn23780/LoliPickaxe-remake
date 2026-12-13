package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.network.packets.*;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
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

import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.core.Factorial;

/** 网络包注册与定义。 */
public class ModNetwork {

    /** Fabric 网络通道；包 id 与 PACKET-IDS.md 完全一致。 */
    public static final net.minecraft.resources.ResourceLocation CHANNEL =
            new net.minecraft.resources.ResourceLocation(
                    com.anotherstar.lolipickaxe.api.Constants.MODID, "main");

    /** 包注册：C→S 与 S→C 都注册，按 id 分发。 */
    public static void register() {
        for (int packetId = 0; packetId < PACKET_COUNT; packetId++) {
            final int id = packetId;
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                    id(id), (server, player, handler, buf, response) -> {
                        byte[] bytes = new byte[buf.readableBytes()];
                        buf.readBytes(bytes);
                        server.execute(() -> handleServer(player, id, bytes));
                    });
        }
    }

    /** 客户端注册（在 Fabric 客户端入口调用）。 */
    public static void registerClient() {
        for (int packetId = 0; packetId < PACKET_COUNT; packetId++) {
            final int id = packetId;
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                    id(id), (client, handler, buf, response) -> {
                        byte[] bytes = new byte[buf.readableBytes()];
                        buf.readBytes(bytes);
                        client.execute(() -> handleClient(id, bytes));
                    });
        }
    }

    private static final int PACKET_COUNT = 33;

    private static net.minecraft.resources.ResourceLocation id(int id) {
        return new net.minecraft.resources.ResourceLocation(
                com.anotherstar.lolipickaxe.api.Constants.MODID, "p" + id);
    }

    /** 按 id 解码并交给包的 handle；由各包自己的 PacketContext 适配。 */
    private static void handleServer(net.minecraft.server.level.ServerPlayer player, int id, byte[] bytes) {
        try {
            net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(
                    io.netty.buffer.Unpooled.wrappedBuffer(bytes));
            var packet = decode(id, buf);
            if (packet == null) return;
            packet.accept(com.anotherstar.lolipickaxe.fabric.FabricPacketContext.server(player));
        } catch (Throwable t) {
            com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("包解码失败 id={}", id, t);
        }
    }

    private static void handleClient(int id, byte[] bytes) {
        try {
            net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(
                    io.netty.buffer.Unpooled.wrappedBuffer(bytes));
            var packet = decode(id, buf);
            if (packet == null) return;
            packet.accept(com.anotherstar.lolipickaxe.fabric.FabricPacketContext.client());
        } catch (Throwable ignored) {
        }
    }

    /** 包解码分发表。 */
    private static java.util.function.Consumer<com.anotherstar.lolipickaxe.api.PacketContext> decode(
            int id, net.minecraft.network.FriendlyByteBuf buf) {
        return switch (id) {
            case 0 -> { var p = new OpenPickaxeMenuPacket(buf); yield p::handle; }
            case 1 -> { var p = new OpenBlacklistMenuPacket(buf); yield p::handle; }
            case 2 -> { var p = new ChangePagePacket(buf); yield p::handle; }
            case 3 -> { var p = new SetPagePacket(buf); yield p::handle; }
            case 4 -> { var p = new SetLinkFacePacket(buf); yield p::handle; }
            case 5 -> { var p = new SetSearchPacket(buf); yield p::handle; }
            case 6 -> { var p = new MineFluidPacket(buf); yield p::handle; }
            case 7 -> { var p = new FluidCountsPacket(buf); yield p::handle; }
            case 8 -> { var p = new UnbindLinkPacket(buf); yield p::handle; }
            case 9 -> { var p = new SpecialEntriesPacket(buf); yield p::handle; }
            case 10 -> { var p = new MoveSpecialPacket(buf); yield p::handle; }
            case 11 -> { var p = new PrioritizeSpecialPacket(buf); yield p::handle; }
            case 12 -> { var p = new SpecialClickPacket(buf); yield p::handle; }
            case 13 -> { var p = new StorageDeltaPacket(buf); yield p::handle; }
            case 14 -> { var p = new SpecialDeltaPacket(buf); yield p::handle; }
            case 15 -> { var p = new UltimateAttackPacket(buf); yield p::handle; }
            case 16 -> { var p = new SpaceFoldingPacket(buf); yield p::handle; }
            case 17 -> { var p = new UpdatePasswordPacket(buf); yield p::handle; }
            case 18 -> { var p = new SetPotionsPacket(buf); yield p::handle; }
            case 19 -> { var p = new UpdateCardUrlPacket(buf); yield p::handle; }
            case 20 -> { var p = new UpdateLoliSettingsPacket(buf); yield p::handle; }
            case 21 -> { var p = new UpdateEnchantmentsPacket(buf); yield p::handle; }
            case 22 -> { var p = new KillFacingPacket(buf); yield p::handle; }
            case 23 -> { var p = new ForceEntityCleanupPacket(buf); yield p::handle; }
            case 24 -> { var p = new RefreshHeldItemPacket(buf); yield p::handle; }
            case 25 -> { var p = new SetSmallLoliConfigPacket(buf); yield p::handle; }
            case 26 -> { var p = new SetGlobalConfigPacket(buf); yield p::handle; }
            case 27 -> { var p = new ClientEffectPacket(buf); yield p::handle; }
            case 28 -> { var p = new StorageCountsPacket(buf); yield p::handle; }
            case 29 -> { var p = new FlightSyncPacket(buf); yield p::handle; }
            case 30 -> { var p = new LeftAreaAttackPacket(buf); yield p::handle; }
            case 31 -> { var p = new ClearAllLolisPacket(buf); yield p::handle; }
            case 32 -> { var p = new OpenUltimateStoragePacket(buf); yield p::handle; }
            default -> null;
        };
    }

    /** 客户端 → 服务端发包。 */
    private static void sendToServer(int id, java.util.function.Consumer<net.minecraft.network.FriendlyByteBuf> writer) {
        net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        writer.accept(buf);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(id(id), buf);
    }

    /** 服务端 → 客户端发包。 */
    private static void sendToPlayer(net.minecraft.server.level.ServerPlayer player, int id,
                                     java.util.function.Consumer<net.minecraft.network.FriendlyByteBuf> writer) {
        if (player == null || player.hasDisconnected()) return;
        net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        writer.accept(buf);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, id(id), buf);
    }

    public static void sendOpenMenu() { sendToServer(0, new OpenPickaxeMenuPacket()::encode); }

    public static void sendOpenBlacklist() { sendToServer(1, new OpenBlacklistMenuPacket()::encode); }

    public static void sendChangePage(int delta) { sendToServer(2, new ChangePagePacket(delta)::encode); }

    public static void sendSetPage(int page) { sendToServer(3, new SetPagePacket(page)::encode); }

    public static void sendSearch(String text) { sendToServer(5, new SetSearchPacket(text)::encode); }

    public static void sendMineFluid(net.minecraft.core.BlockPos pos) {
        sendToServer(6, new MineFluidPacket(pos)::encode);
    }

    public static void sendSpecialClick(int slot, int button) {
        sendToServer(12, new SpecialClickPacket(slot, button)::encode);
    }

    public static void sendPrioritizeSpecial(int kind, String id) {
        sendToServer(11, new PrioritizeSpecialPacket(kind, id)::encode);
    }

    public static void sendMoveSpecial(int kind, String id, int page, int slot) {
        sendToServer(10, new MoveSpecialPacket(kind, id, page, slot)::encode);
    }

    public static void sendUltimateAttack(int entityId) {
        sendToServer(15, new UltimateAttackPacket(entityId)::encode);
    }

    public static void sendSpecialDelta(ServerPlayer player, int containerId, int[] removed,
                                        com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        if (player == null || player.hasDisconnected()) return;
        sendToPlayer(player, 14, new SpecialDeltaPacket(containerId, removed, changed)::encode);
    }

    public static void sendSpecials(ServerPlayer player, int containerId, com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        sendToPlayer(player, 9, new SpecialEntriesPacket(containerId, entries)::encode);
    }

    public static void sendFluidCounts(ServerPlayer player, int containerId, String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        sendToPlayer(player, 7, new FluidCountsPacket(containerId, ids, amounts)::encode);
    }

    public static void sendUnbindLink(BlockPos pos) {
        sendToServer(8, new UnbindLinkPacket(pos)::encode);
    }

    public static void sendLinkFace(BlockPos pos, int face, int mode, int type) {
        sendToServer(4, new SetLinkFacePacket(pos, face, mode, type)::encode);
    }

    public static void sendEnchant(String id, int level) { sendToServer(21, new UpdateEnchantmentsPacket(id, level)::encode); }

    public static void sendPotions(java.util.List<String> effects, java.util.List<Integer> levels) {
        sendToServer(18, new SetPotionsPacket(effects, levels)::encode);
    }

    public static void sendSpaceFolding(String dim, double x, double y, double z) {
        sendToServer(16, new SpaceFoldingPacket(dim, x, y, z)::encode);
    }

    public static void sendCardUrl(String url) {
        sendToServer(19, new UpdateCardUrlPacket(url)::encode);
    }

    public static void sendLeftAreaAttack() { sendToServer(30, new LeftAreaAttackPacket()::encode); }

    public static void sendClearAllLolis() { sendToServer(31, new ClearAllLolisPacket()::encode); }

    public static void sendOpenUltimateStorage() { sendToServer(32, new OpenUltimateStoragePacket()::encode); }

    /** 客户端 -> 服务端：同步萝莉持有者的飞行状态，服务端以此为准。 */
    public static void sendFlightSync(boolean flying) { sendToServer(29, new FlightSyncPacket(flying)::encode); }

    public static void sendSmallLoliConfig(String key, String value) {
        sendToServer(25, new SetSmallLoliConfigPacket(key, value)::encode);
    }

    public static void sendGlobalConfig(String key, String value) {
        sendToServer(26, new SetGlobalConfigPacket(key, value)::encode);
    }

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击（实装效果）。 */
    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        sendToPlayer(player, 27, new ClientEffectPacket(type, ticks)::encode);
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageDelta(ServerPlayer player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        sendToPlayer(player, 13, new StorageDeltaPacket(containerId, slots, counts)::encode);
    }

    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        sendToPlayer(player, 28, new StorageCountsPacket(containerId,
                com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.clampPage(page), counts)::encode);
    }

    /** 服务端包统一入口：包只依赖 PacketContext。 */
    public static void work(com.anotherstar.lolipickaxe.api.PacketContext ctx,
                            java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> action) {
        try {
            ctx.enqueueWork(() -> {
                net.minecraft.server.level.ServerPlayer player = ctx.player();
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
