package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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

import java.util.function.Consumer;

/** 网络层：单个 Fabric 通道 + 消息 id，内部保留与原版一致的 19 个消息。 */
public class ModNetwork {

    public static final ResourceLocation CHANNEL = new ResourceLocation(LoliPickaxe.MODID, "main");

    private ModNetwork() {}

    /* ================= 注册 ================= */

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(CHANNEL, (server, player, handler, buf, sender) -> {
            int id = buf.readVarInt();
            byte[] data = buf.readByteArray(1 << 20);
            server.execute(() -> handleServer(id, new FriendlyByteBuf(Unpooled.wrappedBuffer(data)), player));
        });
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(CHANNEL, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            byte[] data = buf.readByteArray(1 << 20);
            client.execute(() -> handleClient(id, new FriendlyByteBuf(Unpooled.wrappedBuffer(data))));
        });
    }

    private static void handleServer(int id, FriendlyByteBuf buf, ServerPlayer player) {
        switch (id) {
            case 0 -> new OpenPickaxeMenuPacket(buf).handle(player);
            case 1 -> new OpenBlacklistMenuPacket(buf).handle(player);
            case 2 -> new ChangePagePacket(buf).handle(player);
            case 3 -> new SpaceFoldingPacket(buf).handle(player);
            case 4 -> new UpdatePasswordPacket(buf).handle(player);
            case 5 -> new SetPotionsPacket(buf).handle(player);
            case 6 -> new UpdateCardUrlPacket(buf).handle(player);
            case 7 -> new UpdateLoliSettingsPacket(buf).handle(player);
            case 8 -> new UpdateEnchantmentsPacket(buf).handle(player);
            case 9 -> new KillFacingPacket(buf).handle(player);
            case 10 -> new ForceEntityCleanupPacket(buf).handle(player);
            case 11 -> new RefreshHeldItemPacket(buf).handle(player);
            case 12 -> new SetSmallLoliConfigPacket(buf).handle(player);
            case 15 -> new FlightSyncPacket(buf).handle(player);
            case 16 -> new LeftAreaAttackPacket(buf).handle(player);
            case 17 -> new ClearAllLolisPacket(buf).handle(player);
            case 18 -> new OpenUltimateStoragePacket(buf).handle(player);
            default -> { }
        }
    }

    private static void handleClient(int id, FriendlyByteBuf buf) {
        switch (id) {
            case 13 -> new ClientEffectPacket(buf).handleClient();
            case 14 -> new StorageCountsPacket(buf).handleClient();
            default -> { }
        }
    }

    /* ================= 发送辅助 ================= */

    static void sendToServer(int id, Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
        writer.accept(body);
        byte[] data = new byte[body.readableBytes()];
        body.readBytes(data);
        var payload = PacketByteBufs.create();
        payload.writeVarInt(id);
        payload.writeByteArray(data);
        ClientPlayNetworking.send(CHANNEL, payload);
    }

    static void sendToPlayer(ServerPlayer player, int id, Consumer<FriendlyByteBuf> writer) {
        if (player == null || player.hasDisconnected()) return;
        FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
        writer.accept(body);
        byte[] data = new byte[body.readableBytes()];
        body.readBytes(data);
        var payload = PacketByteBufs.create();
        payload.writeVarInt(id);
        payload.writeByteArray(data);
        ServerPlayNetworking.send(player, CHANNEL, payload);
    }

    public static void sendOpenMenu() { sendToServer(0, new OpenPickaxeMenuPacket()::encode); }
    public static void sendOpenBlacklist() { sendToServer(1, new OpenBlacklistMenuPacket()::encode); }
    public static void sendChangePage(int delta) { sendToServer(2, new ChangePagePacket(delta)::encode); }
    public static void sendEnchant(String id, int level) { sendToServer(8, new UpdateEnchantmentsPacket(id, level)::encode); }

    public static void sendPotions(java.util.List<String> effects, java.util.List<Integer> levels) {
        sendToServer(5, new SetPotionsPacket(effects, levels)::encode);
    }

    public static void sendSpaceFolding(String dim, double x, double y, double z) {
        sendToServer(3, new SpaceFoldingPacket(dim, x, y, z)::encode);
    }

    public static void sendCardUrl(String url) { sendToServer(6, new UpdateCardUrlPacket(url)::encode); }
    public static void sendLeftAreaAttack() { sendToServer(16, new LeftAreaAttackPacket()::encode); }
    public static void sendClearAllLolis() { sendToServer(17, new ClearAllLolisPacket()::encode); }
    public static void sendOpenUltimateStorage() { sendToServer(18, new OpenUltimateStoragePacket()::encode); }
    public static void sendFlightSync(boolean flying) { sendToServer(15, new FlightSyncPacket(flying)::encode); }

    public static void sendSmallLoliConfig(String key, String value) {
        sendToServer(12, new SetSmallLoliConfigPacket(key, value)::encode);
    }

    /** 服务端向单个玩家下发「崩溃 / 蓝屏 / 无响应」打击。 */
    public static void sendClientEffect(ServerPlayer player, int type, int ticks) {
        sendToPlayer(player, 13, new ClientEffectPacket(type, ticks)::encode);
    }

    /** 同步储藏室每格的真实大数量。 */
    public static void sendStorageCounts(ServerPlayer player, int containerId, int page, String[] counts) {
        sendToPlayer(player, 14, new StorageCountsPacket(containerId, page, counts)::encode);
    }

    /** 服务端校验：玩家身上（快捷栏/背包/副手）是否真的有一把萝莉镐。 */
    static ItemStack heldPickaxe(ServerPlayer player) {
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

    /** 服务端校验：身上任意一把萝莉带飞行升级即可放行飞行同步。 */
    static boolean carriesFlightPickaxe(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var st = player.getInventory().getItem(i);
            if (st.getItem() instanceof SmallLoliPickaxeItem
                    && LoliPickaxeLevels.get(st, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }
}

/* ================= C -> S ================= */

class OpenPickaxeMenuPacket {
    OpenPickaxeMenuPacket() {}
    OpenPickaxeMenuPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) {
        ItemStack held = ModNetwork.heldPickaxe(player);
        if (held.isEmpty()) return;
        if (!(held.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && LoliPickaxeLevels.get(held, UpgradeType.NETHER_STAR) <= 0) {
            return;
        }
        Component title = held.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                ? Component.translatable("container.lolipickaxe.loli_pickaxe")
                : Component.translatable("container.lolipickaxe.small_loli_pickaxe");
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new LoliPickaxeMenu(id, inv), title));
    }
}

class OpenBlacklistMenuPacket {
    OpenBlacklistMenuPacket() {}
    OpenBlacklistMenuPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) {
        if (!(ModNetwork.heldPickaxe(player).getItem()
                instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new LoliBlacklistMenu(id, inv),
                Component.translatable("container.lolipickaxe.blacklist")));
    }
}

class ChangePagePacket {
    private int delta;
    ChangePagePacket() { this(1); }
    ChangePagePacket(int delta) { this.delta = delta; }
    ChangePagePacket(FriendlyByteBuf buf) { this.delta = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeVarInt(delta); }
    void handle(ServerPlayer player) {
        if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
        if (menu.pickaxe().isEmpty()) return;
        int page;
        if (PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
            page = Math.max(0, menu.page() + delta);
        } else {
            int pages = PagedPickaxeStorage.pageCount(menu.pickaxe());
            page = Math.floorMod(menu.page() + delta, Math.max(1, pages));
        }
        menu.savePage();
        menu.setPage(page);
        PagedPickaxeStorage.setCurPage(menu.pickaxe(), page);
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
    void handle(ServerPlayer player) {
        if (!(ModNetwork.heldPickaxe(player).getItem()
                instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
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
    }
}

class UpdateCardUrlPacket {
    private String url = "";
    UpdateCardUrlPacket() {}
    UpdateCardUrlPacket(String url) { this.url = url == null ? "" : url; }
    UpdateCardUrlPacket(FriendlyByteBuf buf) { this.url = buf.readUtf(500); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(url, 500); }
    void handle(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.OnlineCardItem)) return;
        if (url.isEmpty()) {
            if (stack.getTag() != null) stack.getTag().remove("ImageUrl");
        } else {
            stack.getOrCreateTag().putString("ImageUrl", url);
        }
        player.getInventory().setChanged();
    }
}

class UpdatePasswordPacket {
    private String password = "";
    UpdatePasswordPacket() {}
    UpdatePasswordPacket(String password) { this.password = password; }
    UpdatePasswordPacket(FriendlyByteBuf buf) { this.password = buf.readUtf(64); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(password, 64); }
    void handle(ServerPlayer player) {
        if (!player.hasPermissions(2)) return;
        LoliConfig.passwordValue = password.length() > 64 ? password.substring(0, 64) : password;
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
    void handle(ServerPlayer player) {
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
    }
}

class UpdateLoliSettingsPacket {
    UpdateLoliSettingsPacket() {}
    UpdateLoliSettingsPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) {
        if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
        menu.savePage();
    }
}

class UpdateEnchantmentsPacket {
    private String enchantment = "";
    private int level;
    UpdateEnchantmentsPacket() {}
    UpdateEnchantmentsPacket(String enchantment, int level) { this.enchantment = enchantment; this.level = level; }
    UpdateEnchantmentsPacket(FriendlyByteBuf buf) { this.enchantment = buf.readUtf(128); this.level = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeUtf(enchantment, 128); buf.writeVarInt(level); }
    void handle(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
        var ench = net.minecraft.core.registries.BuiltInRegistries.ENCHANTMENT.get(ResourceLocation.tryParse(enchantment));
        if (ench == null) return;
        var map = net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack);
        if (level <= 0) map.remove(ench);
        else map.put(ench, Math.min(level, LoliConfig.enchantmentCap));
        net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(map, stack);
        player.getInventory().setChanged();
    }
}

class KillFacingPacket {
    KillFacingPacket() {}
    KillFacingPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) {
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
    }
}

class ForceEntityCleanupPacket {

    enum Target { BUGGED, ALL }

    private Target target = Target.BUGGED;

    ForceEntityCleanupPacket() {}
    ForceEntityCleanupPacket(Target target) { this.target = target; }
    ForceEntityCleanupPacket(FriendlyByteBuf buf) { this.target = Target.values()[buf.readVarInt()]; }
    void encode(FriendlyByteBuf buf) { buf.writeVarInt(target.ordinal()); }

    void handle(ServerPlayer player) {
        if (!(player.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.BugEntityClearItem)) return;
        int removed = 0;
        for (com.anotherstar.lolipickaxe.entity.LoliEntity e :
                player.level().getEntitiesOfClass(com.anotherstar.lolipickaxe.entity.LoliEntity.class,
                        new AABB(player.blockPosition()).inflate(128))) {
            if (target == Target.ALL || e.isBugged()) { e.discard(); removed++; }
        }
        player.displayClientMessage(Component.translatable("message.lolipickaxe.cleanup", removed), true);
    }
}

class FlightSyncPacket {
    private boolean flying;
    FlightSyncPacket() {}
    FlightSyncPacket(boolean flying) { this.flying = flying; }
    FlightSyncPacket(FriendlyByteBuf buf) { this.flying = buf.readBoolean(); }
    void encode(FriendlyByteBuf buf) { buf.writeBoolean(flying); }
    void handle(ServerPlayer player) {
        if (!LoliConfig.flyEnabled || !ModNetwork.carriesFlightPickaxe(player)) return;
        var abilities = player.getAbilities();
        boolean changed = !abilities.mayfly || abilities.flying != flying;
        abilities.mayfly = true;
        abilities.flying = flying;
        if (changed) player.onUpdateAbilities();
    }
}

class LeftAreaAttackPacket {
    LeftAreaAttackPacket() {}
    LeftAreaAttackPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        com.anotherstar.lolipickaxe.event.LoliGameplayEvents.leftAreaAttack(player, stack);
    }
}

class ClearAllLolisPacket {
    ClearAllLolisPacket() {}
    ClearAllLolisPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) {
        if (!(ModNetwork.heldPickaxe(player).getItem()
                instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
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
    }
}

class OpenUltimateStoragePacket {
    OpenUltimateStoragePacket() {}
    OpenUltimateStoragePacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) {
        if (!com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) return;
        player.openMenu(new SimpleMenuProvider((id, inv, p) ->
                new com.anotherstar.lolipickaxe.menu.UltimateStorageMenu(id, inv),
                Component.translatable("container.lolipickaxe.ultimate_storage")));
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
    void handle(ServerPlayer player) {
        ItemStack stack = ModNetwork.heldPickaxe(player);
        if (stack.isEmpty() || stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return;
        if (com.anotherstar.lolipickaxe.config.LegacyLoliSettings.set(stack, key, value)) {
            player.getInventory().setChanged();
        }
    }
}

class RefreshHeldItemPacket {
    RefreshHeldItemPacket() {}
    RefreshHeldItemPacket(FriendlyByteBuf buf) {}
    void encode(FriendlyByteBuf buf) {}
    void handle(ServerPlayer player) { }
}

/** S -> C：触发「崩溃 / 蓝屏 / 无响应」打击。 */
class ClientEffectPacket {
    private int type;
    private int ticks;
    ClientEffectPacket() {}
    ClientEffectPacket(int type, int ticks) { this.type = type; this.ticks = ticks; }
    ClientEffectPacket(FriendlyByteBuf buf) { this.type = buf.readVarInt(); this.ticks = buf.readVarInt(); }
    void encode(FriendlyByteBuf buf) { buf.writeVarInt(type); buf.writeVarInt(ticks); }
    void handleClient() {
        com.anotherstar.lolipickaxe.client.ClientEffects.show(type, ticks);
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
    void handleClient() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof LoliPickaxeMenu menu
                && menu.containerId == containerId) {
            menu.setVirtualCounts(counts);
        }
    }
}
