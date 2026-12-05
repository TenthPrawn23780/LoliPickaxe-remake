package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.menu.StorageLinkMenu;
import com.anotherstar.lolipickaxe.block.StorageLinkBlockEntity;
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

/** 网络包注册与定义。 */
public class ModNetwork {

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(LoliPickaxe.MODID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int i = 0;
        CHANNEL.registerMessage(i++, OpenPickaxeMenuPacket.class, OpenPickaxeMenuPacket::encode, OpenPickaxeMenuPacket::new, OpenPickaxeMenuPacket::handle);
        CHANNEL.registerMessage(i++, OpenBlacklistMenuPacket.class, OpenBlacklistMenuPacket::encode, OpenBlacklistMenuPacket::new, OpenBlacklistMenuPacket::handle);
        CHANNEL.registerMessage(i++, ChangePagePacket.class, ChangePagePacket::encode, ChangePagePacket::new, ChangePagePacket::handle);
        CHANNEL.registerMessage(i++, SetPagePacket.class, SetPagePacket::encode, SetPagePacket::new, SetPagePacket::handle);
        CHANNEL.registerMessage(i++, SetLinkFacePacket.class, SetLinkFacePacket::encode, SetLinkFacePacket::new, SetLinkFacePacket::handle);
        CHANNEL.registerMessage(i++, SetSearchPacket.class, SetSearchPacket::encode, SetSearchPacket::new, SetSearchPacket::handle);
        CHANNEL.registerMessage(i++, SpaceFoldingPacket.class, SpaceFoldingPacket::encode, SpaceFoldingPacket::new, SpaceFoldingPacket::handle);
        CHANNEL.registerMessage(i++, UpdatePasswordPacket.class, UpdatePasswordPacket::encode, UpdatePasswordPacket::new, UpdatePasswordPacket::handle);
        CHANNEL.registerMessage(i++, SetPotionsPacket.class, SetPotionsPacket::encode, SetPotionsPacket::new, SetPotionsPacket::handle);
        CHANNEL.registerMessage(i++, UpdateCardUrlPacket.class, UpdateCardUrlPacket::encode, UpdateCardUrlPacket::new, UpdateCardUrlPacket::handle);
        CHANNEL.registerMessage(i++, UpdateLoliSettingsPacket.class, UpdateLoliSettingsPacket::encode, UpdateLoliSettingsPacket::new, UpdateLoliSettingsPacket::handle);
        CHANNEL.registerMessage(i++, UpdateEnchantmentsPacket.class, UpdateEnchantmentsPacket::encode, UpdateEnchantmentsPacket::new, UpdateEnchantmentsPacket::handle);
        CHANNEL.registerMessage(i++, KillFacingPacket.class, KillFacingPacket::encode, KillFacingPacket::new, KillFacingPacket::handle);
        CHANNEL.registerMessage(i++, ForceEntityCleanupPacket.class, ForceEntityCleanupPacket::encode, ForceEntityCleanupPacket::new, ForceEntityCleanupPacket::handle);
        CHANNEL.registerMessage(i++, RefreshHeldItemPacket.class, RefreshHeldItemPacket::encode, RefreshHeldItemPacket::new, RefreshHeldItemPacket::handle);
        CHANNEL.registerMessage(i++, SetSmallLoliConfigPacket.class, SetSmallLoliConfigPacket::encode, SetSmallLoliConfigPacket::new, SetSmallLoliConfigPacket::handle);
        CHANNEL.registerMessage(i++, ClientEffectPacket.class, ClientEffectPacket::encode, ClientEffectPacket::new, ClientEffectPacket::handle);
        CHANNEL.registerMessage(i++, StorageCountsPacket.class, StorageCountsPacket::encode, StorageCountsPacket::new, StorageCountsPacket::handle);
        CHANNEL.registerMessage(i++, FlightSyncPacket.class, FlightSyncPacket::encode, FlightSyncPacket::new, FlightSyncPacket::handle);
        CHANNEL.registerMessage(i++, LeftAreaAttackPacket.class, LeftAreaAttackPacket::encode, LeftAreaAttackPacket::new, LeftAreaAttackPacket::handle);
        CHANNEL.registerMessage(i++, ClearAllLolisPacket.class, ClearAllLolisPacket::encode, ClearAllLolisPacket::new, ClearAllLolisPacket::handle);
        CHANNEL.registerMessage(i++, OpenUltimateStoragePacket.class, OpenUltimateStoragePacket::encode, OpenUltimateStoragePacket::new, OpenUltimateStoragePacket::handle);
    }

    public static void sendOpenMenu() { CHANNEL.sendToServer(new OpenPickaxeMenuPacket()); }

    public static void sendOpenBlacklist() { CHANNEL.sendToServer(new OpenBlacklistMenuPacket()); }

    public static void sendChangePage(int delta) { CHANNEL.sendToServer(new ChangePagePacket(delta)); }

    public static void sendSetPage(int page) { CHANNEL.sendToServer(new SetPagePacket(page)); }

    public static void sendSearch(String text) { CHANNEL.sendToServer(new SetSearchPacket(text)); }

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

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击（实装效果）。 */
    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new ClientEffectPacket(type, ticks));
    }

    /** 同步储藏室每格的真实大数量（字符串形式，支持超过 long）。 */
    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        if (player == null || player.hasDisconnected()) return;
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                new StorageCountsPacket(containerId, page, counts));
    }

    static void work(Supplier<NetworkEvent.Context> ctx, java.util.function.Consumer<ServerPlayer> action) {        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player != null) action.accept(player);
        });
        c.setPacketHandled(true);
    }

    /** 服务端校验：玩家身上（快捷栏/背包/副手）是否真的有一把萝莉镐。 */
    static net.minecraft.world.item.ItemStack heldPickaxe(ServerPlayer player) {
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

    static void openUltimateStorage(ServerPlayer player) {
        if (!com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) return;
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new com.anotherstar.lolipickaxe.menu.UltimateStorageMenu(id, inv),
                Component.translatable("container.lolipickaxe.ultimate_storage")));
    }

    static void openLoliStorage(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) <= 0) return;
        Component title = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                ? Component.translatable("container.lolipickaxe.loli_pickaxe")
                : Component.translatable("container.lolipickaxe.small_loli_pickaxe");
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new LoliPickaxeMenu(id, inv, stack), title));
    }

    /** 服务端校验：身上任意一把萝莉带飞行升级即可放行飞行同步。 */
    static boolean carriesFlightPickaxe(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var st = player.getInventory().getItem(i);
            if (st.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                    && LoliPickaxeLevels.get(st, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private ModNetwork() {}
}

/* ================= C -> S ================= */

class OpenPickaxeMenuPacket {
    OpenPickaxeMenuPacket() {}
    OpenPickaxeMenuPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            // 潜行：优先专属储物室。
            if (player.isShiftKeyDown()
                    && com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                ModNetwork.openUltimateStorage(player);
                return;
            }
            // 手上有就用手上的；空手则用饰品栏里的萝莉。
            ItemStack held = ModNetwork.handPickaxe(player);
            if (held.isEmpty()) held = com.anotherstar.lolipickaxe.compat.CuriosCompat.firstLoli(player);
            if (!held.isEmpty()) {
                ModNetwork.openLoliStorage(player, held);
                return;
            }
            // 没有萝莉时退回专属储物室。
            ModNetwork.openUltimateStorage(player);
        });
    }
}

class OpenBlacklistMenuPacket {
    OpenBlacklistMenuPacket() {}
    OpenBlacklistMenuPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new LoliBlacklistMenu(id, inv), Component.translatable("container.lolipickaxe.blacklist")));
        });
    }
}

class ChangePagePacket {
    private int delta;
    ChangePagePacket() { this(1); }
    ChangePagePacket(int delta) { this.delta = delta; }
    ChangePagePacket(FriendlyByteBuf buf) { this.delta = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeVarInt(delta); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            if (menu.pickaxe().isEmpty()) return;
            int page;
            if (PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
                // 氪金萝莉：只向前无限开新页，后退到 0 为止，不做首尾循环。
                page = Math.max(0, menu.page() + delta);
            } else {
                int pages = PagedPickaxeStorage.pageCount(menu.pickaxe());
                page = Math.floorMod(menu.page() + delta, Math.max(1, pages));
            }
            menu.savePage();
            menu.setPage(page);
            PagedPickaxeStorage.setCurPage(menu.pickaxe(), page);
        });
    }
}

class SetPagePacket {
    private int page;
    SetPagePacket() { this(0); }
    SetPagePacket(int page) { this.page = page; }
    SetPagePacket(FriendlyByteBuf buf) { this.page = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeVarInt(Math.max(0, page)); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            if (menu.pickaxe().isEmpty()) return;
            int target = Math.max(0, page);
            if (!PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
                target = Math.min(target, Math.max(0, PagedPickaxeStorage.pageCount(menu.pickaxe()) - 1));
            }
            menu.savePage();
            menu.setPage(target);
            PagedPickaxeStorage.setCurPage(menu.pickaxe(), target);
        });
    }
}

class SetSearchPacket {
    private String text = "";
    SetSearchPacket() {}
    SetSearchPacket(String text) { this.text = text == null ? "" : text; }
    SetSearchPacket(FriendlyByteBuf buf) { this.text = buf.readUtf(64); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(text, 64); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (player.containerMenu instanceof LoliPickaxeMenu menu) menu.setSearch(text);
        });
    }
}

class SetLinkFacePacket {
    private BlockPos pos = BlockPos.ZERO;
    private int face;
    private int mode;
    private int type;
    SetLinkFacePacket() {}
    SetLinkFacePacket(BlockPos pos, int face, int mode, int type) { this.pos = pos; this.face = face; this.mode = mode; this.type = type; }
    SetLinkFacePacket(FriendlyByteBuf buf) { this.pos = buf.readBlockPos(); this.face = buf.readVarInt(); this.mode = buf.readVarInt(); this.type = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); buf.writeVarInt(face); buf.writeVarInt(mode); buf.writeVarInt(type); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
            if (!(player.level().getBlockEntity(pos) instanceof StorageLinkBlockEntity link)) return;
            if (!(player.containerMenu instanceof StorageLinkMenu menu)) return;
            link.setFace(face, mode);
            link.setType(face, type);
            menu.setFaceLocal(face, mode);
            menu.setTypeLocal(face, type);
        });
    }
}

class SpaceFoldingPacket {
    private String dim = "";
    private double x, y, z;
    SpaceFoldingPacket() {}
    SpaceFoldingPacket(String dim, double x, double y, double z) {
        this.dim = dim == null ? "" : dim; this.x = x; this.y = y; this.z = z;
    }
    SpaceFoldingPacket(FriendlyByteBuf buf) {
        this.dim = buf.readUtf(256); this.x = buf.readDouble(); this.y = buf.readDouble(); this.z = buf.readDouble();
    }
    void encode(FriendlyByteBuf buf) {
        buf.writeUtf(dim, 256); buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z);
    }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            if (dim.isEmpty()) return;
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
            if (Math.abs(x) > 3.0E7D || Math.abs(y) > 3.0E7D || Math.abs(z) > 3.0E7D) return;
            ResourceLocation rl = ResourceLocation.tryParse(dim);
            if (rl == null) return;
            var server = player.getServer();
            if (server == null) return;
            var level = server.getLevel(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, rl));
            if (level == null) return;
            player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
            player.displayClientMessage(Component.translatable("message.lolipickaxe.space_folding"), true);
        });
    }
}

class UpdateCardUrlPacket {
    private String url = "";
    UpdateCardUrlPacket() {}
    UpdateCardUrlPacket(String url) { this.url = url == null ? "" : url; }
    UpdateCardUrlPacket(FriendlyByteBuf buf) { this.url = buf.readUtf(500); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(url, 500); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.OnlineCardItem)) return;
            if (url.isEmpty()) {
                if (stack.getTag() != null) stack.getTag().remove("ImageUrl");
            } else {
                stack.getOrCreateTag().putString("ImageUrl", url);
            }
            player.getInventory().setChanged();
        });
    }
}

class UpdatePasswordPacket {
    private String password = "";
    UpdatePasswordPacket() {}
    UpdatePasswordPacket(String password) { this.password = password; }
    UpdatePasswordPacket(FriendlyByteBuf buf) { this.password = buf.readUtf(64); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(password, 64); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (!player.hasPermissions(2)) return;
            LoliConfig.passwordValue = password.length() > 64 ? password.substring(0, 64) : password;
        });
    }
}

class SetPotionsPacket {
    private java.util.List<String> effects = new java.util.ArrayList<>();
    private java.util.List<Integer> levels = new java.util.ArrayList<>();
    SetPotionsPacket() {}
    SetPotionsPacket(java.util.List<String> effects, java.util.List<Integer> levels) {
        this.effects = effects; this.levels = levels;
    }
    SetPotionsPacket(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 64);
        for (int i = 0; i < n; i++) {
            effects.add(buf.readUtf(128));
            levels.add(buf.readVarInt());
        }
    }
    void encode(FriendlyByteBuf buf) {
        int n = Math.min(effects.size(), 64);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(effects.get(i), 128);
            buf.writeVarInt(levels.get(i));
        }
    }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            int n = Math.min(effects.size(), 64);
            for (int i = 0; i < n; i++) {
                var effect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                        .get(ResourceLocation.tryParse(effects.get(i)));
                if (effect == null) continue;
                int amp = Math.max(0, Math.min(levels.get(i), 10));
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.putString("id", effects.get(i));
                tag.putInt("lvl", amp);
                list.add(tag);
            }
            stack.getOrCreateTag().put("LoliPotion", list);
            player.getInventory().setChanged();
            player.displayClientMessage(Component.translatable("message.lolipickaxe.potions_updated"), true);
        });
    }
}

class UpdateLoliSettingsPacket {
    UpdateLoliSettingsPacket() {}
    UpdateLoliSettingsPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            menu.savePage();
        });
    }
}

class UpdateEnchantmentsPacket {
    private String enchantment = "";
    private int level;
    UpdateEnchantmentsPacket() {}
    UpdateEnchantmentsPacket(String enchantment, int level) { this.enchantment = enchantment; this.level = level; }
    UpdateEnchantmentsPacket(FriendlyByteBuf buf) { this.enchantment = buf.readUtf(128); this.level = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(enchantment, 128); buf.writeVarInt(level); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            var ench = net.minecraft.core.registries.BuiltInRegistries.ENCHANTMENT.get(ResourceLocation.tryParse(enchantment));
            if (ench == null) return;
            var map = net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack);
            if (level <= 0) map.remove(ench);
            else map.put(ench, Math.min(level, LoliConfig.enchantmentCap));
            net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(map, stack);
            player.getInventory().setChanged();
        });
    }
}

class KillFacingPacket {
    KillFacingPacket() {}
    KillFacingPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (!(player.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 end = eye.add(look.scale(LoliConfig.killRange));
            Entity best = null;
            double bestDist = Double.MAX_VALUE;
            for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class,
                    new AABB(eye, end).inflate(1.0D), e -> e != player)) {
                if (e.getBoundingBox().inflate(0.3D).clip(eye, end).isPresent()) {
                    double d = e.distanceToSqr(player);
                    if (d < bestDist) { bestDist = d; best = e; }
                }
            }
            if (best != null) {
                com.anotherstar.lolipickaxe.event.LoliCombat.forceKill((LivingEntity) best,
                        player.damageSources().playerAttack(player));
            }
        });
    }
}

class ForceEntityCleanupPacket {

    enum Target { BUGGED, ALL }

    private Target target = Target.BUGGED;

    ForceEntityCleanupPacket() {}
    ForceEntityCleanupPacket(Target target) { this.target = target; }
    ForceEntityCleanupPacket(FriendlyByteBuf buf) { this.target = Target.values()[buf.readVarInt()]; }
    void encode(FriendlyByteBuf buf) { buf.writeVarInt(target.ordinal()); }

    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (!(player.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.BugEntityClearItem)) return;
            int removed = 0;
            for (com.anotherstar.lolipickaxe.entity.LoliEntity e :
                    player.level().getEntitiesOfClass(com.anotherstar.lolipickaxe.entity.LoliEntity.class,
                            new AABB(player.blockPosition()).inflate(128))) {
                if (target == Target.ALL || e.isBugged()) { e.discard(); removed++; }
            }
            player.displayClientMessage(Component.translatable("message.lolipickaxe.cleanup", removed), true);
        });
    }
}

/**
 * C -> S：飞行状态同步。
 * 服务端只接受客户端上报的萝莉持有者飞行状态，其他模组对 mayfly/flying 的修改会被立即覆盖。
 */
class FlightSyncPacket {
    private boolean flying;
    FlightSyncPacket() {}
    FlightSyncPacket(boolean flying) { this.flying = flying; }
    FlightSyncPacket(FriendlyByteBuf buf) { this.flying = buf.readBoolean(); }
    void encode(FriendlyByteBuf buf) { buf.writeBoolean(flying); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            if (!LoliConfig.flyEnabled || !ModNetwork.carriesFlightPickaxe(player)) return;
            var abilities = player.getAbilities();
            boolean changed = !abilities.mayfly || abilities.flying != flying;
            abilities.mayfly = true;
            abilities.flying = flying;
            if (changed) player.onUpdateAbilities();
        });
    }
}

/** C -> S：氪金萝莉左键范围攻击。 */
class LeftAreaAttackPacket {
    LeftAreaAttackPacket() {}
    LeftAreaAttackPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            // 氪金与普通萝莉都接受左键范围攻击；areaAttack 内部按类型分支。
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
            com.anotherstar.lolipickaxe.event.LoliGameplayEvents.leftAreaAttack(player, stack);
        });
    }
}

/** C -> S：一键清出所有已加载的实体萝莉，随后配置自动恢复 false。 */
class ClearAllLolisPacket {
    ClearAllLolisPacket() {}
    ClearAllLolisPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            int removed = 0;
            var server = player.getServer();
            if (server == null) return;
            for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
                for (com.anotherstar.lolipickaxe.entity.LoliEntity entity :
                        level.getEntitiesOfClass(com.anotherstar.lolipickaxe.entity.LoliEntity.class,
                                new AABB(-3.0E7D, -3.0E7D, -3.0E7D, 3.0E7D, 3.0E7D, 3.0E7D))) {
                    entity.discard();
                    removed++;
                }
            }
            LoliConfig.clearAllLolis = false;
            player.displayClientMessage(Component.translatable("message.lolipickaxe.clear_all_lolis", removed), false);
        });
    }
}

/** C -> S：空手时打开终极专属储藏室（仅限拥有终极萝莉或其制作者）。 */
class OpenUltimateStoragePacket {
    OpenUltimateStoragePacket() {}
    OpenUltimateStoragePacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            // 潜行：专属储物室；空手：优先饰品栏里的萝莉。
            if (player.isShiftKeyDown()) {
                ModNetwork.openUltimateStorage(player);
                return;
            }
            ItemStack curio = com.anotherstar.lolipickaxe.compat.CuriosCompat.firstLoli(player);
            if (!curio.isEmpty()) {
                ModNetwork.openLoliStorage(player, curio);
                return;
            }
            ModNetwork.openUltimateStorage(player);
        });
    }
}

/* ================= S -> C ================= */
class SetSmallLoliConfigPacket {
    private String key = "";
    private String value = "";
    SetSmallLoliConfigPacket() {}
    SetSmallLoliConfigPacket(String key, String value) { this.key = key; this.value = value; }
    SetSmallLoliConfigPacket(FriendlyByteBuf buf) { this.key = buf.readUtf(32); this.value = buf.readUtf(32); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(key, 32); buf.writeUtf(value, 32); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (stack.isEmpty() || stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return;
            // 「非制作者使用」开关只有制作者能改。
            if ("creatorOnly".equals(key)) {
                java.util.UUID creator = com.anotherstar.lolipickaxe.ability.Factorial.creator(stack);
                if (creator != null && !creator.equals(player.getUUID())) {
                    player.displayClientMessage(Component.translatable("message.lolipickaxe.not_creator_config"), true);
                    return;
                }
            }
            if (com.anotherstar.lolipickaxe.config.LegacyLoliSettings.set(stack, key, value)) {
                player.getInventory().setChanged();
            }
        });
    }
}

class RefreshHeldItemPacket {
    RefreshHeldItemPacket() {}
    RefreshHeldItemPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(Supplier<NetworkEvent.Context> ctx) { ctx.get().setPacketHandled(true); }
}

/** S -> C：触发「崩溃 / 蓝屏 / 无响应」打击（实装效果，不再是模拟画面）。 */
class ClientEffectPacket {
    private int type;
    private int ticks;
    ClientEffectPacket() {}
    ClientEffectPacket(int type, int ticks) { this.type = type; this.ticks = ticks; }
    ClientEffectPacket(FriendlyByteBuf buf) { this.type = buf.readVarInt(); this.ticks = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeVarInt(type); buf.writeVarInt(ticks); }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        if (c.getDirection().getReceptionSide().isClient()) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.anotherstar.lolipickaxe.client.ClientEffects.show(type, ticks));
        }
        c.setPacketHandled(true);
    }
}

/** S -> C：储藏室大数量同步。 */
class StorageCountsPacket {
    private int containerId;
    private int page;
    private String[] counts = new String[0];

    StorageCountsPacket() {}
    StorageCountsPacket(int containerId, int page, String[] counts) {
        this.containerId = containerId;
        this.page = page;
        this.counts = counts;
    }
    StorageCountsPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        this.page = buf.readVarInt();
        int size = Math.min(buf.readVarInt(), 81);
        this.counts = new String[size];
        for (int i = 0; i < size; i++) this.counts[i] = buf.readUtf(160);
    }
    void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(page);
        int size = Math.min(counts.length, 81);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) buf.writeUtf(counts[i], 160);
    }
    void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        if (c.getDirection().getReceptionSide().isClient()) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> c.enqueueWork(() -> {
                        var mc = net.minecraft.client.Minecraft.getInstance();
                        if (mc.player != null && mc.player.containerMenu instanceof com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu menu
                                && menu.containerId == containerId) {
                            menu.setVirtualCounts(counts);
                        }
                    }));
        }
        c.setPacketHandled(true);
    }
}
