package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.network.packets.*;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

import java.util.function.Consumer;

/**
 * 网络包注册与定义（Forge 1.16.5）。
 *
 * <p>包 id 与 {@code ports/PACKET-IDS.md} 完全一致：{@link #register()} 里按 0..32 顺序
 * 逐个注册，不能重排、不能插入。新增包只能追加到表尾，否则 C/S 互相解析错乱。</p>
 *
 * <p>1.16.5 的通道 API 与 1.20 完全不同：{@code NetworkRegistry.newSimpleChannel} 建通道，
 * {@code SimpleChannel#registerMessage} 逐个登记，缓冲区是 {@code PacketBuffer}。
 * 包类本身只依赖跨平台的 {@link PacketContext}，由 {@link ForgePacketAdaptor}
 * 把 Forge 的 {@code NetworkEvent.Context} 包装进来。</p>
 */
public class ModNetwork {

    /** 协议版本：客户端与服务端必须完全一致，否则 Forge 在握手阶段直接断开。 */
    private static final String VERSION = "1.0";

    /** 主通道；1.16.5 用 {@code NetworkRegistry.newSimpleChannel} 创建。 */
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(LoliPickaxe.MODID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    /** 防止模组初始化阶段被调用两次导致重复注册（Forge 会抛异常）。 */
    private static boolean registered;

    /** 注册全部 33 个包。id 严格按 PACKET-IDS.md：0..32。 */
    public static void register() {
        if (registered) return;
        registered = true;
        int i = 0;
        CHANNEL.registerMessage(i++, OpenPickaxeMenuPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new OpenPickaxeMenuPacket(buf),
                ForgePacketAdaptor.adapt(OpenPickaxeMenuPacket::handle));
        CHANNEL.registerMessage(i++, OpenBlacklistMenuPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new OpenBlacklistMenuPacket(buf),
                ForgePacketAdaptor.adapt(OpenBlacklistMenuPacket::handle));
        CHANNEL.registerMessage(i++, ChangePagePacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new ChangePagePacket(buf),
                ForgePacketAdaptor.adapt(ChangePagePacket::handle));
        CHANNEL.registerMessage(i++, SetPagePacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SetPagePacket(buf),
                ForgePacketAdaptor.adapt(SetPagePacket::handle));
        CHANNEL.registerMessage(i++, SetLinkFacePacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SetLinkFacePacket(buf),
                ForgePacketAdaptor.adapt(SetLinkFacePacket::handle));
        CHANNEL.registerMessage(i++, SetSearchPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SetSearchPacket(buf),
                ForgePacketAdaptor.adapt(SetSearchPacket::handle));
        CHANNEL.registerMessage(i++, MineFluidPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new MineFluidPacket(buf),
                ForgePacketAdaptor.adapt(MineFluidPacket::handle));
        CHANNEL.registerMessage(i++, FluidCountsPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new FluidCountsPacket(buf),
                ForgePacketAdaptor.adapt(FluidCountsPacket::handle));
        CHANNEL.registerMessage(i++, UnbindLinkPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new UnbindLinkPacket(buf),
                ForgePacketAdaptor.adapt(UnbindLinkPacket::handle));
        CHANNEL.registerMessage(i++, SpecialEntriesPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SpecialEntriesPacket(buf),
                ForgePacketAdaptor.adapt(SpecialEntriesPacket::handle));
        CHANNEL.registerMessage(i++, MoveSpecialPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new MoveSpecialPacket(buf),
                ForgePacketAdaptor.adapt(MoveSpecialPacket::handle));
        CHANNEL.registerMessage(i++, PrioritizeSpecialPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new PrioritizeSpecialPacket(buf),
                ForgePacketAdaptor.adapt(PrioritizeSpecialPacket::handle));
        CHANNEL.registerMessage(i++, SpecialClickPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SpecialClickPacket(buf),
                ForgePacketAdaptor.adapt(SpecialClickPacket::handle));
        CHANNEL.registerMessage(i++, StorageDeltaPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new StorageDeltaPacket(buf),
                ForgePacketAdaptor.adapt(StorageDeltaPacket::handle));
        CHANNEL.registerMessage(i++, SpecialDeltaPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SpecialDeltaPacket(buf),
                ForgePacketAdaptor.adapt(SpecialDeltaPacket::handle));
        CHANNEL.registerMessage(i++, UltimateAttackPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new UltimateAttackPacket(buf),
                ForgePacketAdaptor.adapt(UltimateAttackPacket::handle));
        CHANNEL.registerMessage(i++, SpaceFoldingPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SpaceFoldingPacket(buf),
                ForgePacketAdaptor.adapt(SpaceFoldingPacket::handle));
        CHANNEL.registerMessage(i++, UpdatePasswordPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new UpdatePasswordPacket(buf),
                ForgePacketAdaptor.adapt(UpdatePasswordPacket::handle));
        CHANNEL.registerMessage(i++, SetPotionsPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SetPotionsPacket(buf),
                ForgePacketAdaptor.adapt(SetPotionsPacket::handle));
        CHANNEL.registerMessage(i++, UpdateCardUrlPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new UpdateCardUrlPacket(buf),
                ForgePacketAdaptor.adapt(UpdateCardUrlPacket::handle));
        CHANNEL.registerMessage(i++, UpdateLoliSettingsPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new UpdateLoliSettingsPacket(buf),
                ForgePacketAdaptor.adapt(UpdateLoliSettingsPacket::handle));
        CHANNEL.registerMessage(i++, UpdateEnchantmentsPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new UpdateEnchantmentsPacket(buf),
                ForgePacketAdaptor.adapt(UpdateEnchantmentsPacket::handle));
        CHANNEL.registerMessage(i++, KillFacingPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new KillFacingPacket(buf),
                ForgePacketAdaptor.adapt(KillFacingPacket::handle));
        CHANNEL.registerMessage(i++, ForceEntityCleanupPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new ForceEntityCleanupPacket(buf),
                ForgePacketAdaptor.adapt(ForceEntityCleanupPacket::handle));
        CHANNEL.registerMessage(i++, RefreshHeldItemPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new RefreshHeldItemPacket(buf),
                ForgePacketAdaptor.adapt(RefreshHeldItemPacket::handle));
        CHANNEL.registerMessage(i++, SetSmallLoliConfigPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SetSmallLoliConfigPacket(buf),
                ForgePacketAdaptor.adapt(SetSmallLoliConfigPacket::handle));
        CHANNEL.registerMessage(i++, SetGlobalConfigPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new SetGlobalConfigPacket(buf),
                ForgePacketAdaptor.adapt(SetGlobalConfigPacket::handle));
        CHANNEL.registerMessage(i++, ClientEffectPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new ClientEffectPacket(buf),
                ForgePacketAdaptor.adapt(ClientEffectPacket::handle));
        CHANNEL.registerMessage(i++, StorageCountsPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new StorageCountsPacket(buf),
                ForgePacketAdaptor.adapt(StorageCountsPacket::handle));
        CHANNEL.registerMessage(i++, FlightSyncPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new FlightSyncPacket(buf),
                ForgePacketAdaptor.adapt(FlightSyncPacket::handle));
        CHANNEL.registerMessage(i++, LeftAreaAttackPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new LeftAreaAttackPacket(buf),
                ForgePacketAdaptor.adapt(LeftAreaAttackPacket::handle));
        CHANNEL.registerMessage(i++, ClearAllLolisPacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new ClearAllLolisPacket(buf),
                ForgePacketAdaptor.adapt(ClearAllLolisPacket::handle));
        CHANNEL.registerMessage(i++, OpenUltimateStoragePacket.class,
                (msg, buf) -> msg.encode(buf),
                buf -> new OpenUltimateStoragePacket(buf),
                ForgePacketAdaptor.adapt(OpenUltimateStoragePacket::handle));
    }

    /* ---------------- 客户端 → 服务端 ------------- */

    public static void sendOpenMenu() { CHANNEL.sendToServer(new OpenPickaxeMenuPacket()); }

    public static void sendOpenBlacklist() { CHANNEL.sendToServer(new OpenBlacklistMenuPacket()); }

    public static void sendChangePage(int delta) { CHANNEL.sendToServer(new ChangePagePacket(delta)); }

    public static void sendSetPage(int page) { CHANNEL.sendToServer(new SetPagePacket(page)); }

    public static void sendSearch(String text) { CHANNEL.sendToServer(new SetSearchPacket(text)); }

    public static void sendMineFluid(net.minecraft.util.math.BlockPos pos) {
        CHANNEL.sendToServer(new MineFluidPacket(pos));
    }

    public static void sendSpecialClick(int slot, int button) {
        CHANNEL.sendToServer(new SpecialClickPacket(slot, button));
    }

    public static void sendPrioritizeSpecial(int kind, String id) {
        CHANNEL.sendToServer(new PrioritizeSpecialPacket(kind, id));
    }

    public static void sendMoveSpecial(int kind, String id, int page, int slot) {
        CHANNEL.sendToServer(new MoveSpecialPacket(kind, id, page, slot));
    }

    public static void sendUltimateAttack(int entityId) {
        CHANNEL.sendToServer(new UltimateAttackPacket(entityId));
    }

    public static void sendUnbindLink(net.minecraft.util.math.BlockPos pos) {
        CHANNEL.sendToServer(new UnbindLinkPacket(pos));
    }

    public static void sendLinkFace(net.minecraft.util.math.BlockPos pos, int face, int mode, int type) {
        CHANNEL.sendToServer(new SetLinkFacePacket(pos, face, mode, type));
    }

    public static void sendEnchant(String id, int level) {
        CHANNEL.sendToServer(new UpdateEnchantmentsPacket(id, level));
    }

    public static void sendPotions(java.util.List<String> effects, java.util.List<Integer> levels) {
        CHANNEL.sendToServer(new SetPotionsPacket(effects, levels));
    }

    public static void sendSpaceFolding(String dim, double x, double y, double z) {
        CHANNEL.sendToServer(new SpaceFoldingPacket(dim, x, y, z));
    }

    public static void sendCardUrl(String url) {
        CHANNEL.sendToServer(new UpdateCardUrlPacket(url));
    }

    public static void sendLeftAreaAttack() { CHANNEL.sendToServer(new LeftAreaAttackPacket()); }

    public static void sendClearAllLolis() { CHANNEL.sendToServer(new ClearAllLolisPacket()); }

    public static void sendOpenUltimateStorage() { CHANNEL.sendToServer(new OpenUltimateStoragePacket()); }

    /** 客户端 → 服务端：同步萝莉持有者的飞行状态，服务端以此为准。 */
    public static void sendFlightSync(boolean flying) { CHANNEL.sendToServer(new FlightSyncPacket(flying)); }

    public static void sendSmallLoliConfig(String key, String value) {
        CHANNEL.sendToServer(new SetSmallLoliConfigPacket(key, value));
    }

    public static void sendGlobalConfig(String key, String value) {
        CHANNEL.sendToServer(new SetGlobalConfigPacket(key, value));
    }

    /* ---------------- 服务端 → 客户端 ------------- */

    public static void sendSpecialDelta(ServerPlayerEntity player, int containerId, int[] removed,
                                        com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SpecialDeltaPacket(containerId, removed, changed));
    }

    public static void sendSpecials(ServerPlayerEntity player, int containerId,
                                    com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SpecialEntriesPacket(containerId, entries));
    }

    public static void sendFluidCounts(ServerPlayerEntity player, int containerId,
                                       String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new FluidCountsPacket(containerId, ids, amounts));
    }

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击（实装效果）。 */
    public static void sendClientEffect(ServerPlayerEntity player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ClientEffectPacket(type, ticks));
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageDelta(ServerPlayerEntity player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new StorageDeltaPacket(containerId, slots, counts));
    }

    public static void sendStorageCounts(ServerPlayerEntity player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new StorageCountsPacket(containerId, PagedPickaxeStorage.clampPage(page), counts));
    }

    /** 让客户端重新拉取手持物品的 NBT（1.16.5 没有单独的同步包，由客户端自行刷新）。 */
    public static void sendRefreshHeldItem(ServerPlayerEntity player) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RefreshHeldItemPacket());
    }

    /* ---------------- 服务端包统一入口 ---------------- */

    /**
     * 服务端包统一入口：包只依赖跨平台的 {@link PacketContext}，
     * 由 Forge 适配层把 {@code NetworkEvent.Context} 包装进来。
     */
    public static void work(PacketContext ctx, Consumer<ServerPlayerEntity> action) {
        try {
            ctx.enqueueWork(new Runnable() {
                @Override
                public void run() {
                    ServerPlayerEntity player = ctx.player();
                    // 包处理一律在主线程执行，这里再兜一次：玩家已断开/已移除就不动作。
                    if (player == null || player.hasDisconnected() || player.removed) return;
                    action.accept(player);
                }
            });
        } finally {
            ctx.setHandled();
        }
    }

    /** 翻页 / 搜索类包的节流表：同一 tick 每个通道只处理一次，防止伪造包刷屏让服务端反复读写 NBT。 */
    private static final java.util.Map<java.util.UUID, int[]> LAST_MENU_ACTION_TICK =
            new java.util.concurrent.ConcurrentHashMap<java.util.UUID, int[]>();

    /** 通道 0 = 翻页，通道 1 = 搜索；两条通道互不影响。 */
    public static final int ACTION_PAGE = 0;
    public static final int ACTION_SEARCH = 1;

    /**
     * 服务端限流：每个玩家每 tick 每个通道最多处理一个储物室菜单动作。
     * 正常点击 / 打字远低于这个频率，被限制的只会是异常发包。
     * 只会从 enqueueWork（主线程）里调用，因此数组写入不需要额外同步。
     */
    public static boolean allowMenuAction(ServerPlayerEntity player, int channel) {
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
    public static ItemStack heldPickaxe(ServerPlayerEntity player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof SmallLoliPickaxeItem) return main;
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof SmallLoliPickaxeItem) return off;
        if (player.inventory == null) return ItemStack.EMPTY;
        for (int i = 0; i < player.inventory.getContainerSize(); i++) {
            ItemStack stack = player.inventory.getItem(i);
            if (stack.getItem() instanceof SmallLoliPickaxeItem) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** 只取主手/副手，用于“手持哪把就开哪把”的储物室路由。 */
    static ItemStack handPickaxe(ServerPlayerEntity player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof SmallLoliPickaxeItem) return main;
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof SmallLoliPickaxeItem) return off;
        return ItemStack.EMPTY;
    }

    /** 打开终极专属储藏室（1.16.5 用 SimpleNamedContainerProvider + openMenu）。 */
    public static void openUltimateStorage(ServerPlayerEntity player) {
        if (!UltimateStorageMenu.qualifies(player)) return;
        player.openMenu(new SimpleNamedContainerProvider(
                (id, inv, p) -> new UltimateStorageMenu(id, inv),
                new TranslationTextComponent("container.lolipickaxe.ultimate_storage")));
    }

    /** 打开萝莉储物室；没有储存室升级的普通萝莉不开界面。 */
    public static void openLoliStorage(ServerPlayerEntity player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (!(stack.getItem() instanceof LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) <= 0) return;
        ITextComponent title = stack.getItem() instanceof LoliPickaxeItem
                ? new TranslationTextComponent("container.lolipickaxe.loli_pickaxe")
                : new TranslationTextComponent("container.lolipickaxe.small_loli_pickaxe");
        player.openMenu(new SimpleNamedContainerProvider(
                (id, inv, p) -> new LoliPickaxeMenu(id, inv, stack), title));
    }

    /** 服务端校验：身上任意一把萝莉带飞行升级即可放行飞行同步。 */
    public static boolean carriesFlightPickaxe(ServerPlayerEntity player) {
        if (player.inventory == null) return false;
        for (int i = 0; i < player.inventory.getContainerSize(); i++) {
            ItemStack stack = player.inventory.getItem(i);
            if (stack.getItem() instanceof SmallLoliPickaxeItem
                    && LoliPickaxeLevels.get(stack, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private ModNetwork() {}
}
