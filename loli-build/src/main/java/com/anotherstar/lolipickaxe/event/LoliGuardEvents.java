package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.ability.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 萝莉镐掉落物保护：
 * - 防火、不会被时间清除、只有制作者能捡回；
 * - 阶乘集合二级起掉落物防虚空，最低悬浮在 y=-60；
 * - 终极（四级）本体不能被丢出（防丢失）。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class LoliGuardEvents {

    public static final String OWNER_TAG = "LoliOwner";

    /** 需要防虚空托底的掉落物（弱引用，实体被移除后自动回收）。 */
    private static final Set<ItemEntity> VOID_GUARDED =
            Collections.newSetFromMap(new WeakHashMap<>());

    /** 三级及以上阶乘萝莉的掉落物：即使被 /kill 等直接删除也要原地补回。 */
    private static final Map<ItemEntity, ItemStack> KILL_GUARD = new HashMap<>();

    /** 玩家背包中三级及以上萝莉的快照：即使被 /clear 删除也会补回（代码级防护，不拦截指令）。 */
    private static final Map<UUID, List<ItemStack>> GUARDED_SNAPSHOT = new HashMap<>();

    /**
     * 死亡不掉落（阶乘三级及以上）：玩家死亡时把这类萝莉从掉落物中取出暂存，重生后再归还。
     * 避免因 keepInventory 关闭而丢失。
     */
    private static final Map<UUID, List<ItemStack>> DEATH_KEEP = new HashMap<>();

    /** 补回掉落物时暂存的位置与物品。 */
    private record Reborn(ItemStack stack, double x, double y, double z) {}

    private LoliGuardEvents() {}

    /** 死亡掉落结算：把阶乘三级及以上的萝莉从掉落物里取出暂存，做到死亡不掉落。 */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onLivingDrops(net.minecraftforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<ItemStack> kept = new ArrayList<>();
        event.getDrops().removeIf(drop -> {
            ItemStack stack = drop.getItem();
            if (stack.getItem() instanceof SmallLoliPickaxeItem && Factorial.level(stack) >= 3) {
                kept.add(stack.copy());
                return true;
            }
            return false;
        });
        if (!kept.isEmpty()) {
            DEATH_KEEP.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).addAll(kept);
        }
    }

    /** 重生时把死亡暂存的萝莉归还（Clone 与 Respawn 只会生效一次）。 */
    @SubscribeEvent
    public static void onRespawn(net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent event) {
        restoreDeathKeep(event.getEntity());
    }

    @SubscribeEvent
    public static void onClone(net.minecraftforge.event.entity.player.PlayerEvent.Clone event) {
        if (event.isWasDeath()) restoreDeathKeep(event.getEntity());
    }

    private static void restoreDeathKeep(Player player) {
        if (!(player instanceof ServerPlayer)) return;
        List<ItemStack> kept = DEATH_KEEP.remove(player.getUUID());
        if (kept == null || kept.isEmpty()) return;
        for (ItemStack stack : kept) {
            UltimateStorage.unlock(player.getUUID());
            if (player.getInventory().add(stack)) continue;
            if (UltimateStorage.store(player.getUUID(), stack)) continue;
            ItemEntity dropped = new ItemEntity(player.level(),
                    player.getX(), player.getY() + 0.5D, player.getZ(), stack);
            dropped.setInvulnerable(true);
            dropped.setExtendedLifetime();
            player.level().addFreshEntity(dropped);
        }
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (event.getPlayer().level().isClientSide()) return;
        ItemEntity entity = event.getEntity();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;

        // 终极（四级）：防丢失，不会被丢出。
        // 注意：ItemTossEvent 触发时物品已从背包扣除、实体已加入世界；只取消事件会让实体消失，
        // 必须把这份物品重新放回背包。
        if (Factorial.level(stack) >= 4) {
            Player player = event.getPlayer();
            ItemStack back = stack.copy();
            event.setCanceled(true);
            // 拥有四级萝莉即永久解锁专属储物室。
            UltimateStorage.unlock(player.getUUID());
            if (player.getInventory().add(back)) return;
            // 背包满：直接收进专属储物室；储物室也满时才生成受保护的掉落物。
            if (UltimateStorage.store(player.getUUID(), back)) return;
            ItemEntity dropped = new ItemEntity(player.level(),
                    player.getX(), player.getY() + 0.5D, player.getZ(), back);
            dropped.setInvulnerable(true);
            dropped.setExtendedLifetime();
            player.level().addFreshEntity(dropped);
            return;
        }

        // 只有制作者能捡回；没有制作者时退回归属丢弃者。
        UUID owner = Factorial.creator(stack);
        CompoundTag tag = stack.getOrCreateTag();
        if (owner != null) tag.putUUID(OWNER_TAG, owner);

        entity.setItem(stack);
        entity.setInvulnerable(true);
        entity.setExtendedLifetime();
        entity.setRemainingFireTicks(0);
        int level = Factorial.level(stack);
        if (level >= 2) VOID_GUARDED.add(entity);
        // 三级起「防任意伤害（即使是 kill）」：记录一份，被 /kill 直接删除时补回。
        if (level >= 3) KILL_GUARD.put(entity, stack.copy());
    }

    /** 区块重新加载出的掉落物同样套用保护，避免重进世界后失效（客户端同样登记，用于本地托底）。 */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity entity)) return;
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        int lv = Factorial.level(stack);
        if (lv <= 0) return;
        entity.setInvulnerable(true);
        entity.setExtendedLifetime();
        entity.setRemainingFireTicks(0);
        if (lv >= 2) VOID_GUARDED.add(entity);
        if (lv >= 3 && !event.getLevel().isClientSide()) KILL_GUARD.put(entity, stack.copy());
    }

    /**
     * 防虚空 + 防 /kill：最低悬浮在 y=-60，被直接 KILLED 的掉落物原地补回。
     * 服务端与客户端都执行托底，避免客户端本地物理把掉落物继续往下拽。
     */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        boolean client = event.level.isClientSide();
        if (!VOID_GUARDED.isEmpty()) {
            Iterator<ItemEntity> it = VOID_GUARDED.iterator();
            while (it.hasNext()) {
                ItemEntity entity = it.next();
                if (entity.isRemoved()) {
                    it.remove();
                    continue;
                }
                if (entity.level() != event.level) continue;
                if (entity.getY() < -60.0D) {
                    entity.setPos(entity.getX(), -60.0D, entity.getZ());
                    entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    entity.setRemainingFireTicks(0);
                }
            }
        }
        if (!client && !KILL_GUARD.isEmpty()) restoreKilled(event.level);
    }

    /**
     * 只处理 KILLED（/kill 对非生物实体走 Entity#kill -> remove(KILLED)）。
     * 拾取 / 漏斗 / 区块卸载分别是 DISCARDED 与 UNLOADED_TO_CHUNK，不在这里补回，避免复制。
     */
    private static void restoreKilled(net.minecraft.world.level.Level level) {
        List<Reborn> reborn = new ArrayList<>();
        Iterator<Map.Entry<ItemEntity, ItemStack>> it = KILL_GUARD.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ItemEntity, ItemStack> entry = it.next();
            ItemEntity entity = entry.getKey();
            if (!entity.isRemoved()) continue;
            if (entity.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.KILLED
                    && entity.level() == level) {
                reborn.add(new Reborn(entry.getValue().copy(),
                        entity.getX(), entity.getY(), entity.getZ()));
            }
            it.remove();
        }
        for (Reborn r : reborn) {
            ItemEntity entity = new ItemEntity(level, r.x(), r.y(), r.z(), r.stack());
            entity.setInvulnerable(true);
            entity.setExtendedLifetime();
            entity.setRemainingFireTicks(0);
            level.addFreshEntity(entity);
            KILL_GUARD.put(entity, r.stack().copy());
            if (Factorial.level(r.stack()) >= 2) VOID_GUARDED.add(entity);
        }
    }

    /**
     * 终极（四级）防遗失：不能被放进普通储存容器。
     * 专属储物室（UltimateStorageMenu）与升级合成用的合成格除外。
     */
    @SubscribeEvent
    public static void onContainerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (player.level().isClientSide()) return;
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null) return;
        if (menu instanceof UltimateStorageMenu) return;
        // 玩家自身物品栏（含 2x2）与工作台是升级合成路径，允许临时放入四级萝莉。
        if (menu instanceof InventoryMenu || menu instanceof CraftingMenu) return;

        boolean changed = false;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            // 只检查容器侧槽位，玩家背包槽位不处理。
            if (slot.container instanceof Inventory) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (Factorial.level(stack) < 4) continue;
            ItemStack back = stack.copy();
            slot.set(ItemStack.EMPTY);
            UltimateStorage.unlock(player.getUUID());
            if (!player.getInventory().add(back) && !UltimateStorage.store(player.getUUID(), back)) {
                // 背包和专属储物室都满时放在脚下，掉落物仍会被本类的生成保护接管。
                ItemEntity dropped = new ItemEntity(player.level(),
                        player.getX(), player.getY() + 0.5D, player.getZ(), back);
                dropped.setInvulnerable(true);
                dropped.setExtendedLifetime();
                player.level().addFreshEntity(dropped);
            }
            slot.setChanged();
            changed = true;
        }
        if (changed) menu.broadcastChanges();
    }

    /** 防禁用：阶乘集合三级的萝莉不会被冷却（清掉手持/背包中该物品的冷却计时）。 */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide()) return;
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.tickCount % 10 == 0) {
            keepGuardedItems(serverPlayer);
        }
        // 第一次拿到四级阶乘萝莉/氪金萝莉时永久解锁专属储物室。
        if ((player.tickCount & 15) == 0
                && !UltimateStorage.isUnlocked(player.getUUID())
                && hasUltimateLoli(player)) {
            UltimateStorage.unlock(player.getUUID());
        }
        if (!hasFactorial3(player)) return;
        player.getCooldowns().removeCooldown(
                com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get());
        player.getCooldowns().removeCooldown(
                com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get());
    }

    private static boolean hasUltimateLoli(Player player) {
        if (Factorial.level(player.getMainHandItem()) >= 4) return true;
        if (Factorial.level(player.getOffhandItem()) >= 4) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (Factorial.level(player.getInventory().getItem(i)) >= 4) return true;
        }
        return false;
    }

    private static boolean hasFactorial3(Player player) {
        if (Factorial.level(player.getMainHandItem()) >= 3) return true;
        if (Factorial.level(player.getOffhandItem()) >= 3) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (Factorial.level(player.getInventory().getItem(i)) >= 3) return true;
        }
        return false;
    }

    /**
     * 终极（四级）萝莉防遗失：不能被放进展示框、盔甲架、运输容器等可以承载/收纳物品的实体。
     * 覆盖 EntityInteract 与 EntityInteractSpecific 两条右键路径，并拒绝同类可承载物品的实体。
     */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (blockUltimateLoliIntoTarget(event.getTarget(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (blockUltimateLoliIntoTarget(event.getTarget(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static boolean blockUltimateLoliIntoTarget(Entity target, ItemStack stack) {
        if (target == null || stack == null || stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
        if (Factorial.level(stack) < 4) return false;
        // 展示框（含荧光展示框）与盔甲架；以及任何实现 Container 的实体会把物品收进去。
        return target instanceof net.minecraft.world.entity.decoration.ItemFrame
                || target instanceof net.minecraft.world.entity.decoration.ArmorStand
                || target instanceof net.minecraft.world.Container;
    }

    /**
     * 真实伤害血量锁：目标试图回血时直接拒绝，配合 Factorial/LoliCombat 的逐 tick 强制，
     * 阻止限伤 / 死亡回血类目标把被真实伤害压低（或清零）的血量设回去。
     */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (LoliCombat.isHealthLocked(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LoliCombat.enforceHealthLock(event.getEntity());
        // 绝对防御：每 tick 把受保护者的血量与生存状态顶回最大值（含 /kill、虚空、火焰）。
        if (event.getEntity() instanceof Player player && LoliCombat.isProtected(player)) {
            LoliCombat.keepAlive(player);
        }
    }

    /** 背包守护：三级及以上萝莉在玩家背包中“凭空消失”时补回（/clear 等）。 */
    private static void keepGuardedItems(ServerPlayer player) {
        List<ItemStack> current = collectGuarded(player);
        List<ItemStack> previous = GUARDED_SNAPSHOT.put(player.getUUID(), current);
        if (previous == null || previous.isEmpty()) return;
        if (player.isDeadOrDying() || player.hasDisconnected()) return;
        // 只有整组受保护萝莉一起消失（/clear）时才补回，避免丢弃/转移时复制。
        if (!current.isEmpty()) return;
        // 正在整理其它容器（箱子 / 工作台 / 储藏室）时，物品可能被正常放入容器，不补回。
        if (player.containerMenu != null
                && !(player.containerMenu instanceof InventoryMenu)
                && !(player.containerMenu instanceof CraftingMenu)) {
            return;
        }
        for (ItemStack stack : previous) {
            if (stillHeld(player, stack)) continue;
            if (droppedNearby(player, stack)) continue;
            if (com.anotherstar.lolipickaxe.storage.UltimateStorage.contains(player.getUUID(), stack)) continue;
            giveGuardedBack(player, stack.copy());
        }
    }

    private static List<ItemStack> collectGuarded(ServerPlayer player) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            addGuarded(player.getInventory().getItem(i), out);
        }
        addGuarded(player.getOffhandItem(), out);
        if (player.containerMenu != null) addGuarded(player.containerMenu.getCarried(), out);
        return out;
    }

    private static void addGuarded(ItemStack stack, List<ItemStack> out) {
        if (stack != null && stack.getItem() instanceof SmallLoliPickaxeItem && Factorial.level(stack) >= 3) {
            out.add(stack.copy());
        }
    }

    private static boolean stillHeld(ServerPlayer player, ItemStack stack) {
        if (same(stack, player.getOffhandItem())) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (same(stack, player.getInventory().getItem(i))) return true;
        }
        return player.containerMenu != null && same(stack, player.containerMenu.getCarried());
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a != null && !a.isEmpty() && ItemStack.isSameItemSameTags(a, b);
    }

    private static boolean droppedNearby(ServerPlayer player, ItemStack stack) {
        return !player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(32.0D),
                e -> same(stack, e.getItem())).isEmpty();
    }

    private static void giveGuardedBack(ServerPlayer player, ItemStack stack) {
        UltimateStorage.unlock(player.getUUID());
        if (player.getInventory().add(stack)) return;
        if (UltimateStorage.store(player.getUUID(), stack)) return;
        ItemEntity dropped = new ItemEntity(player.level(),
                player.getX(), player.getY() + 0.5D, player.getZ(), stack);
        dropped.setInvulnerable(true);
        dropped.setExtendedLifetime();
        player.level().addFreshEntity(dropped);
    }

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent event) {
        ItemEntity entity = event.getItem();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.hasUUID(OWNER_TAG)) return;
        UUID owner = tag.getUUID(OWNER_TAG);
        Player picker = event.getEntity();

        if (owner.equals(picker.getUUID())) {
            // 回到制作者背包后清掉归属，避免下次转手时仍然锁死。
            tag.remove(OWNER_TAG);
            entity.setItem(stack);
            if (Factorial.level(stack) >= 4) UltimateStorage.unlock(picker.getUUID());
            return;
        }
        // 制作者以外的玩家（即使制作者离线）都不能捡起。
        event.setCanceled(true);
    }
}
