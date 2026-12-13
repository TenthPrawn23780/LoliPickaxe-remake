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
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.SimpleChannel;

import com.anotherstar.lolipickaxe.core.Factorial;

/** 网络包注册与定义。 */
public class ModNetwork {

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = net.minecraftforge.network.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, "main"))
            .networkProtocolVersion(Integer.parseInt(VERSION))
            .clientAcceptedVersions(net.minecraftforge.network.Channel.VersionTest.exact(Integer.parseInt(VERSION)))
            .serverAcceptedVersions(net.minecraftforge.network.Channel.VersionTest.exact(Integer.parseInt(VERSION)))
            .simpleChannel();

    public static void register() {
        int i = 0;
        // 1.21.1 用 messageBuilder 链式注册；id 严格按 PACKET-IDS.md 的 0..32 顺序，不重排。
        CHANNEL.messageBuilder(OpenPickaxeMenuPacket.class, i++)
                .encoder(OpenPickaxeMenuPacket::encode).decoder(OpenPickaxeMenuPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(OpenPickaxeMenuPacket::handle)).add();
        CHANNEL.messageBuilder(OpenBlacklistMenuPacket.class, i++)
                .encoder(OpenBlacklistMenuPacket::encode).decoder(OpenBlacklistMenuPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(OpenBlacklistMenuPacket::handle)).add();
        CHANNEL.messageBuilder(ChangePagePacket.class, i++)
                .encoder(ChangePagePacket::encode).decoder(ChangePagePacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ChangePagePacket::handle)).add();
        CHANNEL.messageBuilder(SetPagePacket.class, i++)
                .encoder(SetPagePacket::encode).decoder(SetPagePacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetPagePacket::handle)).add();
        CHANNEL.messageBuilder(SetLinkFacePacket.class, i++)
                .encoder(SetLinkFacePacket::encode).decoder(SetLinkFacePacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetLinkFacePacket::handle)).add();
        CHANNEL.messageBuilder(SetSearchPacket.class, i++)
                .encoder(SetSearchPacket::encode).decoder(SetSearchPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetSearchPacket::handle)).add();
        CHANNEL.messageBuilder(MineFluidPacket.class, i++)
                .encoder(MineFluidPacket::encode).decoder(MineFluidPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(MineFluidPacket::handle)).add();
        CHANNEL.messageBuilder(FluidCountsPacket.class, i++)
                .encoder(FluidCountsPacket::encode).decoder(FluidCountsPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(FluidCountsPacket::handle)).add();
        CHANNEL.messageBuilder(UnbindLinkPacket.class, i++)
                .encoder(UnbindLinkPacket::encode).decoder(UnbindLinkPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UnbindLinkPacket::handle)).add();
        CHANNEL.messageBuilder(SpecialEntriesPacket.class, i++)
                .encoder(SpecialEntriesPacket::encode).decoder(SpecialEntriesPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpecialEntriesPacket::handle)).add();
        CHANNEL.messageBuilder(MoveSpecialPacket.class, i++)
                .encoder(MoveSpecialPacket::encode).decoder(MoveSpecialPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(MoveSpecialPacket::handle)).add();
        CHANNEL.messageBuilder(PrioritizeSpecialPacket.class, i++)
                .encoder(PrioritizeSpecialPacket::encode).decoder(PrioritizeSpecialPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(PrioritizeSpecialPacket::handle)).add();
        CHANNEL.messageBuilder(SpecialClickPacket.class, i++)
                .encoder(SpecialClickPacket::encode).decoder(SpecialClickPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpecialClickPacket::handle)).add();
        CHANNEL.messageBuilder(StorageDeltaPacket.class, i++)
                .encoder(StorageDeltaPacket::encode).decoder(StorageDeltaPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(StorageDeltaPacket::handle)).add();
        CHANNEL.messageBuilder(SpecialDeltaPacket.class, i++)
                .encoder(SpecialDeltaPacket::encode).decoder(SpecialDeltaPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpecialDeltaPacket::handle)).add();
        CHANNEL.messageBuilder(UltimateAttackPacket.class, i++)
                .encoder(UltimateAttackPacket::encode).decoder(UltimateAttackPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UltimateAttackPacket::handle)).add();
        CHANNEL.messageBuilder(SpaceFoldingPacket.class, i++)
                .encoder(SpaceFoldingPacket::encode).decoder(SpaceFoldingPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SpaceFoldingPacket::handle)).add();
        CHANNEL.messageBuilder(UpdatePasswordPacket.class, i++)
                .encoder(UpdatePasswordPacket::encode).decoder(UpdatePasswordPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdatePasswordPacket::handle)).add();
        CHANNEL.messageBuilder(SetPotionsPacket.class, i++)
                .encoder(SetPotionsPacket::encode).decoder(SetPotionsPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetPotionsPacket::handle)).add();
        CHANNEL.messageBuilder(UpdateCardUrlPacket.class, i++)
                .encoder(UpdateCardUrlPacket::encode).decoder(UpdateCardUrlPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdateCardUrlPacket::handle)).add();
        CHANNEL.messageBuilder(UpdateLoliSettingsPacket.class, i++)
                .encoder(UpdateLoliSettingsPacket::encode).decoder(UpdateLoliSettingsPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdateLoliSettingsPacket::handle)).add();
        CHANNEL.messageBuilder(UpdateEnchantmentsPacket.class, i++)
                .encoder(UpdateEnchantmentsPacket::encode).decoder(UpdateEnchantmentsPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(UpdateEnchantmentsPacket::handle)).add();
        CHANNEL.messageBuilder(KillFacingPacket.class, i++)
                .encoder(KillFacingPacket::encode).decoder(KillFacingPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(KillFacingPacket::handle)).add();
        CHANNEL.messageBuilder(ForceEntityCleanupPacket.class, i++)
                .encoder(ForceEntityCleanupPacket::encode).decoder(ForceEntityCleanupPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ForceEntityCleanupPacket::handle)).add();
        CHANNEL.messageBuilder(RefreshHeldItemPacket.class, i++)
                .encoder(RefreshHeldItemPacket::encode).decoder(RefreshHeldItemPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(RefreshHeldItemPacket::handle)).add();
        CHANNEL.messageBuilder(SetSmallLoliConfigPacket.class, i++)
                .encoder(SetSmallLoliConfigPacket::encode).decoder(SetSmallLoliConfigPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetSmallLoliConfigPacket::handle)).add();
        CHANNEL.messageBuilder(SetGlobalConfigPacket.class, i++)
                .encoder(SetGlobalConfigPacket::encode).decoder(SetGlobalConfigPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(SetGlobalConfigPacket::handle)).add();
        CHANNEL.messageBuilder(ClientEffectPacket.class, i++)
                .encoder(ClientEffectPacket::encode).decoder(ClientEffectPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ClientEffectPacket::handle)).add();
        CHANNEL.messageBuilder(StorageCountsPacket.class, i++)
                .encoder(StorageCountsPacket::encode).decoder(StorageCountsPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(StorageCountsPacket::handle)).add();
        CHANNEL.messageBuilder(FlightSyncPacket.class, i++)
                .encoder(FlightSyncPacket::encode).decoder(FlightSyncPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(FlightSyncPacket::handle)).add();
        CHANNEL.messageBuilder(LeftAreaAttackPacket.class, i++)
                .encoder(LeftAreaAttackPacket::encode).decoder(LeftAreaAttackPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(LeftAreaAttackPacket::handle)).add();
        CHANNEL.messageBuilder(ClearAllLolisPacket.class, i++)
                .encoder(ClearAllLolisPacket::encode).decoder(ClearAllLolisPacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(ClearAllLolisPacket::handle)).add();
        CHANNEL.messageBuilder(OpenUltimateStoragePacket.class, i++)
                .encoder(OpenUltimateStoragePacket::encode).decoder(OpenUltimateStoragePacket::new)
                .consumer(com.anotherstar.lolipickaxe.api.forge.ForgePacketAdaptor.adapt(OpenUltimateStoragePacket::handle)).add();
    }

    public static void sendOpenMenu() { CHANNEL.send(new OpenPickaxeMenuPacket(), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendOpenBlacklist() { CHANNEL.send(new OpenBlacklistMenuPacket(), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendChangePage(int delta) { CHANNEL.send(new ChangePagePacket(delta), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendSetPage(int page) { CHANNEL.send(new SetPagePacket(page), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendSearch(String text) { CHANNEL.send(new SetSearchPacket(text), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendMineFluid(net.minecraft.core.BlockPos pos) {
        CHANNEL.send(new MineFluidPacket(pos), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendSpecialClick(int slot, int button) {
        CHANNEL.send(new SpecialClickPacket(slot, button), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendPrioritizeSpecial(int kind, String id) {
        CHANNEL.send(new PrioritizeSpecialPacket(kind, id), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendMoveSpecial(int kind, String id, int page, int slot) {
        CHANNEL.send(new MoveSpecialPacket(kind, id, page, slot), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendUltimateAttack(int entityId) {
        CHANNEL.send(new UltimateAttackPacket(entityId), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendSpecialDelta(ServerPlayer player, int containerId, int[] removed,
                                        com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(new SpecialDeltaPacket(containerId, removed, changed),
                net.minecraftforge.network.PacketDistributor.PLAYER.with(player));
    }

    public static void sendSpecials(ServerPlayer player, int containerId, com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(new SpecialEntriesPacket(containerId, entries),
                net.minecraftforge.network.PacketDistributor.PLAYER.with(player));
    }

    public static void sendFluidCounts(ServerPlayer player, int containerId, String[] ids, String[] amounts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(new FluidCountsPacket(containerId, ids, amounts),
                net.minecraftforge.network.PacketDistributor.PLAYER.with(player));
    }

    public static void sendUnbindLink(BlockPos pos) {
        CHANNEL.send(new UnbindLinkPacket(pos), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendLinkFace(BlockPos pos, int face, int mode, int type) {
        CHANNEL.send(new SetLinkFacePacket(pos, face, mode, type), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendEnchant(String id, int level) { CHANNEL.send(new UpdateEnchantmentsPacket(id, level), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendPotions(java.util.List<String> effects, java.util.List<Integer> levels) {
        CHANNEL.send(new SetPotionsPacket(effects, levels), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendSpaceFolding(String dim, double x, double y, double z) {
        CHANNEL.send(new SpaceFoldingPacket(dim, x, y, z), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendCardUrl(String url) {
        CHANNEL.send(new UpdateCardUrlPacket(url), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendLeftAreaAttack() { CHANNEL.send(new LeftAreaAttackPacket(), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendClearAllLolis() { CHANNEL.send(new ClearAllLolisPacket(), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendOpenUltimateStorage() { CHANNEL.send(new OpenUltimateStoragePacket(), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    /** 客户端 -> 服务端：同步萝莉持有者的飞行状态，服务端以此为准。 */
    public static void sendFlightSync(boolean flying) { CHANNEL.send(new FlightSyncPacket(flying), net.minecraftforge.network.PacketDistributor.SERVER.noArg()); }

    public static void sendSmallLoliConfig(String key, String value) {
        CHANNEL.send(new SetSmallLoliConfigPacket(key, value), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    public static void sendGlobalConfig(String key, String value) {
        CHANNEL.send(new SetGlobalConfigPacket(key, value), net.minecraftforge.network.PacketDistributor.SERVER.noArg());
    }

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击（实装效果）。 */
    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(new ClientEffectPacket(type, ticks),
                net.minecraftforge.network.PacketDistributor.PLAYER.with(player));
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageDelta(ServerPlayer player, int containerId, int[] slots, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(new StorageDeltaPacket(containerId, slots, counts),
                net.minecraftforge.network.PacketDistributor.PLAYER.with(player));
    }

    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(new StorageCountsPacket(containerId, com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.clampPage(page), counts),
                net.minecraftforge.network.PacketDistributor.PLAYER.with(player));
    }

    /**
     * 服务端包统一入口。包只依赖 {@link com.anotherstar.lolipickaxe.api.PacketContext}，
     * 由 Forge 适配层把 CustomPayloadEvent.Context 包装进来。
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
