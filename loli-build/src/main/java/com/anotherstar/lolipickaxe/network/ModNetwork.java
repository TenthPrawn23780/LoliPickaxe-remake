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
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.core.Factorial;

/** 网络包注册与定义。 */
public class ModNetwork {

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(LoliPickaxe.MODID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int i = 0;
        CHANNEL.registerMessage(i++, OpenPickaxeMenuPacket.class, OpenPickaxeMenuPacket::encode, OpenPickaxeMenuPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(OpenPickaxeMenuPacket::handle));
        CHANNEL.registerMessage(i++, OpenBlacklistMenuPacket.class, OpenBlacklistMenuPacket::encode, OpenBlacklistMenuPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(OpenBlacklistMenuPacket::handle));
        CHANNEL.registerMessage(i++, ChangePagePacket.class, ChangePagePacket::encode, ChangePagePacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ChangePagePacket::handle));
        CHANNEL.registerMessage(i++, SetPagePacket.class, SetPagePacket::encode, SetPagePacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetPagePacket::handle));
        CHANNEL.registerMessage(i++, SetLinkFacePacket.class, SetLinkFacePacket::encode, SetLinkFacePacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetLinkFacePacket::handle));
        CHANNEL.registerMessage(i++, SetSearchPacket.class, SetSearchPacket::encode, SetSearchPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetSearchPacket::handle));
        CHANNEL.registerMessage(i++, MineFluidPacket.class, MineFluidPacket::encode, MineFluidPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(MineFluidPacket::handle));
        CHANNEL.registerMessage(i++, FluidCountsPacket.class, FluidCountsPacket::encode, FluidCountsPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(FluidCountsPacket::handle));
        CHANNEL.registerMessage(i++, UnbindLinkPacket.class, UnbindLinkPacket::encode, UnbindLinkPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UnbindLinkPacket::handle));
        CHANNEL.registerMessage(i++, SpecialEntriesPacket.class, SpecialEntriesPacket::encode, SpecialEntriesPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpecialEntriesPacket::handle));
        CHANNEL.registerMessage(i++, MoveSpecialPacket.class, MoveSpecialPacket::encode, MoveSpecialPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(MoveSpecialPacket::handle));
        CHANNEL.registerMessage(i++, PrioritizeSpecialPacket.class, PrioritizeSpecialPacket::encode, PrioritizeSpecialPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(PrioritizeSpecialPacket::handle));
        CHANNEL.registerMessage(i++, SpecialClickPacket.class, SpecialClickPacket::encode, SpecialClickPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpecialClickPacket::handle));
        CHANNEL.registerMessage(i++, StorageDeltaPacket.class, StorageDeltaPacket::encode, StorageDeltaPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(StorageDeltaPacket::handle));
        CHANNEL.registerMessage(i++, SpecialDeltaPacket.class, SpecialDeltaPacket::encode, SpecialDeltaPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpecialDeltaPacket::handle));
        CHANNEL.registerMessage(i++, UltimateAttackPacket.class, UltimateAttackPacket::encode, UltimateAttackPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UltimateAttackPacket::handle));
        CHANNEL.registerMessage(i++, SpaceFoldingPacket.class, SpaceFoldingPacket::encode, SpaceFoldingPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpaceFoldingPacket::handle));
        CHANNEL.registerMessage(i++, UpdatePasswordPacket.class, UpdatePasswordPacket::encode, UpdatePasswordPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdatePasswordPacket::handle));
        CHANNEL.registerMessage(i++, SetPotionsPacket.class, SetPotionsPacket::encode, SetPotionsPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetPotionsPacket::handle));
        CHANNEL.registerMessage(i++, UpdateCardUrlPacket.class, UpdateCardUrlPacket::encode, UpdateCardUrlPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdateCardUrlPacket::handle));
        CHANNEL.registerMessage(i++, UpdateLoliSettingsPacket.class, UpdateLoliSettingsPacket::encode, UpdateLoliSettingsPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdateLoliSettingsPacket::handle));
        CHANNEL.registerMessage(i++, UpdateEnchantmentsPacket.class, UpdateEnchantmentsPacket::encode, UpdateEnchantmentsPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdateEnchantmentsPacket::handle));
        CHANNEL.registerMessage(i++, KillFacingPacket.class, KillFacingPacket::encode, KillFacingPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(KillFacingPacket::handle));
        CHANNEL.registerMessage(i++, ForceEntityCleanupPacket.class, ForceEntityCleanupPacket::encode, ForceEntityCleanupPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ForceEntityCleanupPacket::handle));
        CHANNEL.registerMessage(i++, RefreshHeldItemPacket.class, RefreshHeldItemPacket::encode, RefreshHeldItemPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(RefreshHeldItemPacket::handle));
        CHANNEL.registerMessage(i++, SetSmallLoliConfigPacket.class, SetSmallLoliConfigPacket::encode, SetSmallLoliConfigPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetSmallLoliConfigPacket::handle));
        CHANNEL.registerMessage(i++, SetGlobalConfigPacket.class, SetGlobalConfigPacket::encode, SetGlobalConfigPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetGlobalConfigPacket::handle));
        CHANNEL.registerMessage(i++, ClientEffectPacket.class, ClientEffectPacket::encode, ClientEffectPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ClientEffectPacket::handle));
        CHANNEL.registerMessage(i++, StorageCountsPacket.class, StorageCountsPacket::encode, StorageCountsPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(StorageCountsPacket::handle));
        CHANNEL.registerMessage(i++, FlightSyncPacket.class, FlightSyncPacket::encode, FlightSyncPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(FlightSyncPacket::handle));
        CHANNEL.registerMessage(i++, LeftAreaAttackPacket.class, LeftAreaAttackPacket::encode, LeftAreaAttackPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(LeftAreaAttackPacket::handle));
        CHANNEL.registerMessage(i++, ClearAllLolisPacket.class, ClearAllLolisPacket::encode, ClearAllLolisPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ClearAllLolisPacket::handle));
        CHANNEL.registerMessage(i++, OpenUltimateStoragePacket.class, OpenUltimateStoragePacket::encode, OpenUltimateStoragePacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(OpenUltimateStoragePacket::handle));
    }

    public static void sendOpenMenu() { CHANNEL.sendToServer(new OpenPickaxeMenuPacket()); }

    public static void sendOpenBlacklist() { CHANNEL.sendToServer(new OpenBlacklistMenuPacket()); }

    public static void sendChangePage(int delta) { CHANNEL.sendToServer(new ChangePagePacket(delta)); }

    public static void sendSetPage(int page) { CHANNEL.sendToServer(new SetPagePacket(page)); }

    public static void sendSearch(String text) { CHANNEL.sendToServer(new SetSearchPacket(text)); }

    public static void sendMineFluid(net.minecraft.core.BlockPos pos) {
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

    public static void sendSpecialDelta(ServerPlayer player, int containerId, int[] removed,
                                        com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new SpecialDeltaPacket(containerId, removed, changed));
    }

    public static void sendSpecials(ServerPlayer player, int containerId, com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new SpecialEntriesPacket(containerId, entries));
    }

    public static void sendFluidCounts(ServerPlayer player, int containerId, String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new FluidCountsPacket(containerId, ids, amounts));
    }

    public static void sendUnbindLink(BlockPos pos) {
        CHANNEL.sendToServer(new UnbindLinkPacket(pos));
    }

    public static void sendLinkFace(BlockPos pos, int face, int mode, int type) {
        CHANNEL.sendToServer(new SetLinkFacePacket(pos, face, mode, type));
    }

    public static void sendEnchant(String id, int level) { CHANNEL.sendToServer(new UpdateEnchantmentsPacket(id, level)); }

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

    /** 客户端 -> 服务端：同步萝莉持有者的飞行状态，服务端以此为准。 */
    public static void sendFlightSync(boolean flying) { CHANNEL.sendToServer(new FlightSyncPacket(flying)); }

    public static void sendSmallLoliConfig(String key, String value) {
        CHANNEL.sendToServer(new SetSmallLoliConfigPacket(key, value));
    }

    public static void sendGlobalConfig(String key, String value) {
        CHANNEL.sendToServer(new SetGlobalConfigPacket(key, value));
    }

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击（实装效果）。 */
    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new ClientEffectPacket(type, ticks));
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageDelta(ServerPlayer player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new StorageDeltaPacket(containerId, slots, counts));
    }

    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new StorageCountsPacket(containerId, com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.clampPage(page), counts));
    }

    /**
     * 服务端包统一入口。包只依赖 {@link com.anotherstar.lolipickaxe.api.PacketContext}，
     * 由 Forge 适配层把 NetworkEvent.Context 包装进来。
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
