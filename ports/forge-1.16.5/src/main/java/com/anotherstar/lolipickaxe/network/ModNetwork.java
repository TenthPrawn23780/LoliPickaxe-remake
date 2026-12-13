package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.network.packets.*;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.util.math.BlockPos;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;

import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.util.text.TranslationTextComponent;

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
        CHANNEL.registerMessage(i++, SetSearchPacket.class, SetSearchPacket::encode, SetSearchPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetSearchPacket::handle));
        CHANNEL.registerMessage(i++, MineFluidPacket.class, MineFluidPacket::encode, MineFluidPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(MineFluidPacket::handle));
        CHANNEL.registerMessage(i++, FluidCountsPacket.class, FluidCountsPacket::encode, FluidCountsPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(FluidCountsPacket::handle));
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
        // 新版储物室（普通 Screen + 快照同步）追加在最后，保证已有包 id 不变。
        CHANNEL.registerMessage(i++, LoliStorageSyncPacket.class, LoliStorageSyncPacket::encode, LoliStorageSyncPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(LoliStorageSyncPacket::handle));
        CHANNEL.registerMessage(i++, LoliStorageActionPacket.class, LoliStorageActionPacket::encode, LoliStorageActionPacket::new, com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(LoliStorageActionPacket::handle));
    }

    /** 把某一页的完整内容推给客户端。 */
    public static void sendStorageSync(ServerPlayerEntity player, ItemStack pickaxe) {
        if (player == null || pickaxe == null || pickaxe.isEmpty()) return;
        int page = com.anotherstar.lolipickaxe.storage.LoliStore.page(pickaxe);
        com.anotherstar.lolipickaxe.storage.LoliStore.Page data =
                com.anotherstar.lolipickaxe.storage.LoliStore.readPage(pickaxe, page);
        // 1.16.5 的 SimpleChannel 没有 sendTo(ServerPlayerEntity, MSG)：
        // 用 CHANNEL.send(PacketDistributor.PLAYER.with(...), MSG)。
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new LoliStorageSyncPacket(page,
                        com.anotherstar.lolipickaxe.storage.LoliStore.pageCount(pickaxe), data));
    }

    /** 客户端发操作到服务端。 */
    public static void sendStorageAction(int action, int slot, int amount) {
        CHANNEL.sendToServer(new LoliStorageActionPacket(action, slot, amount));
    }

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

    public static void sendSpecialDelta(ServerPlayerEntity player, int containerId, int[] removed,
                                        com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new SpecialDeltaPacket(containerId, removed, changed));
    }

    public static void sendSpecials(ServerPlayerEntity player, int containerId, com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new SpecialEntriesPacket(containerId, entries));
    }

    public static void sendFluidCounts(ServerPlayerEntity player, int containerId, String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new FluidCountsPacket(containerId, ids, amounts));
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
    public static void sendClientEffect(ServerPlayerEntity player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new ClientEffectPacket(type, ticks));
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageDelta(ServerPlayerEntity player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new StorageDeltaPacket(containerId, slots, counts));
    }

    public static void sendStorageCounts(ServerPlayerEntity player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(() -> player),
                new StorageCountsPacket(containerId, com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.clampPage(page), counts));
    }

    /**
     * 服务端包统一入口。包只依赖 {@link com.anotherstar.lolipickaxe.api.PacketContext}，
     * 由 Forge 适配层把 NetworkEvent.Context 包装进来。
     */
    public static void work(com.anotherstar.lolipickaxe.api.PacketContext ctx,
                            java.util.function.Consumer<ServerPlayerEntity> action) {
        try {
            ctx.enqueueWork(() -> {
                ServerPlayerEntity player = ctx.player();
                // 包处理一律在主线程执行，这里再兜一次：玩家已断开/已移除就不动作。
                if (player == null || player.hasDisconnected() || player.removed) return;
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
    public static boolean allowMenuAction(ServerPlayerEntity player, int channel) {
        if (player == null || channel < 0 || channel > 1) return false;
        java.util.UUID id = player.getUniqueID();
        int tick = player.ticksExisted;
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
    public static net.minecraft.item.ItemStack heldPickaxe(ServerPlayerEntity player) {
        ItemStack main = player.getHeldItemMainhand();
        if (main.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return main;
        ItemStack off = player.getHeldItemOffhand();
        if (off.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return off;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack st = player.inventory.getStackInSlot(i);
            if (st.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return st;
        }
        return net.minecraft.item.ItemStack.EMPTY;
    }

    /** 只取主手/副手，用于「手持哪把就开哪把」的储物室路由（与源本一致）。 */
    static net.minecraft.item.ItemStack handPickaxe(ServerPlayerEntity player) {
        ItemStack main = player.getHeldItemMainhand();
        if (main.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return main;
        ItemStack off = player.getHeldItemOffhand();
        if (off.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return off;
        return net.minecraft.item.ItemStack.EMPTY;
    }

    public static void openUltimateStorage(ServerPlayerEntity player) {
        if (!com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) return;
        player.openContainer(new SimpleNamedContainerProvider(
                (id, inv, p) -> new com.anotherstar.lolipickaxe.menu.UltimateStorageMenu(id, inv),
                new TranslationTextComponent("container.lolipickaxe.ultimate_storage")));
    }

    /**
     * 打开萝莉储物室。
     *
     * <p>不再用 {@code openContainer}：容器要求服务端 windowId 与客户端严格配对，
     * 任何一次失配都会表现为「界面闪一下就关」。这里直接把当前页推给客户端，
     * 由客户端自己开一个普通 {@code Screen}。</p>
     */
    public static void openLoliStorage(ServerPlayerEntity player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) <= 0) return;
        sendStorageSync(player, stack);
    }

    /** 服务端校验：身上任意一把萝莉带飞行升级即可放行飞行同步。 */
    public static boolean carriesFlightPickaxe(ServerPlayerEntity player) {
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack st = player.inventory.getStackInSlot(i);
            if (st.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                    && LoliPickaxeLevels.get(st, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private ModNetwork() {}
}
