package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.world.World;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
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
 * 掉落物守护：死亡不掉落、防火、防虚空、防 /kill 补回、归属与拾取限制。
 *
 * <p>1.16.5 差异（重点）：
 * 1) 实体加入世界事件叫 EntityJoinWorldEvent，取世界用 getWorld()；
 * 2) 世界 tick 是 TickEvent.WorldTickEvent，世界在 event.world 字段；
 * 3) 1.16.5 没有 Entity.RemovalReason，无法直接区分 KILLED / PICKED / UNLOADED，
 *    因此补回被 /kill 的掉落物时采用保守判定：只在附近有玩家、且该玩家背包里
 *    确实没有这件物品时才补回，避免拾取与区块卸载造成复制。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class DropGuardEvents {

    public static final String OWNER_TAG = "LoliOwner";

    /** 需要防虚空托底的掉落物（弱引用，实体被移除后自动回收）。 */
    private static final Set<ItemEntity> VOID_GUARDED =
            Collections.newSetFromMap(new WeakHashMap<ItemEntity, Boolean>());

    /** 一级起防火/防岩浆的掉落物。 */
    private static final Set<ItemEntity> FIRE_GUARDED =
            Collections.newSetFromMap(new WeakHashMap<ItemEntity, Boolean>());

    /** 三级及以上阶乘萝莉的掉落物：即使被 /kill 等直接删除也要原地补回。 */
    private static final Map<ItemEntity, ItemStack> KILL_GUARD =
            new HashMap<ItemEntity, ItemStack>();

    /**
     * 死亡不掉落（阶乘三级及以上）：玩家死亡时把这类萝莉从掉落物中取出暂存，重生后再归还。
     */
    private static final Map<UUID, List<ItemStack>> DEATH_KEEP =
            new HashMap<UUID, List<ItemStack>>();

    private DropGuardEvents() {
    }

    /** 补回掉落物时暂存的位置与物品。 */
    private static final class Reborn {
        private final ItemStack stack;
        private final double x;
        private final double y;
        private final double z;

        private Reborn(ItemStack stack, double x, double y, double z) {
            this.stack = stack;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    /** 死亡掉落结算：把阶乘四级及以上的萝莉从掉落物里取出暂存，做到死亡不掉落。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntityLiving() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getEntityLiving();
        List<ItemStack> kept = new ArrayList<ItemStack>();
        java.util.Collection<ItemEntity> drops = event.getDrops();
        Iterator<ItemEntity> iterator = drops.iterator();
        while (iterator.hasNext()) {
            ItemEntity drop = iterator.next();
            ItemStack stack = drop.getItem();
            if (stack.getItem() instanceof SmallLoliPickaxeItem
                    && Factorial.level(stack) >= 4) {
                kept.add(stack.copy());
                iterator.remove();
            }
        }
        if (!kept.isEmpty()) {
            List<ItemStack> stored = DEATH_KEEP.get(player.getUUID());
            if (stored == null) {
                stored = new ArrayList<ItemStack>();
                DEATH_KEEP.put(player.getUUID(), stored);
            }
            stored.addAll(kept);
        }
    }

    /** 重生时把死亡暂存的萝莉归还（Clone 与 Respawn 只会生效一次）。 */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        restoreDeathKeep(event.getPlayer());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) restoreDeathKeep(event.getPlayer());
    }

    /**
     * 玩家在「已死亡但还没重生」的状态下退出游戏时，暂存列表只存在于内存里，
     * 服务器重启就会丢。这里在登出时把它落盘到专属储物室，保证一定不丢。
     */
    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
        List<ItemStack> kept = DEATH_KEEP.remove(player.getUUID());
        if (kept == null || kept.isEmpty()) return;
        UltimateStorage.unlock(player.getUUID());
        for (ItemStack stack : kept) {
            if (!UltimateStorage.store(player.getUUID(), stack)) {
                // 储物室也满了：直接放回背包，背包满才放弃（极端情况）。
                player.inventory.add(stack);
            }
        }
    }

    private static void restoreDeathKeep(PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity)) return;
        List<ItemStack> kept = DEATH_KEEP.remove(player.getUUID());
        if (kept == null || kept.isEmpty()) return;
        for (ItemStack stack : kept) {
            UltimateStorage.unlock(player.getUUID());
            if (player.inventory.add(stack)) continue;
            if (UltimateStorage.store(player.getUUID(), stack)) continue;
            ItemEntity dropped = new ItemEntity(player.level,
                    player.getX(), player.getY() + 0.5D, player.getZ(), stack);
            applyProtection(dropped, Factorial.level(stack));
            player.level.addFreshEntity(dropped);
            if (Factorial.level(stack) >= 3) KILL_GUARD.put(dropped, stack.copy());
        }
    }

    /** 按阶乘等级给掉落物套保护：1 防火、2 不消失、3 防虚空、5 防任意伤害。 */
    private static void applyProtection(ItemEntity entity, int level) {
        if (level >= 1) {
            entity.clearFire();
            entity.setRemainingFireTicks(0);
            FIRE_GUARDED.add(entity);
        }
        if (level >= 2) {
            // 二级：掉落物免疫任何伤害且不会被刷新清除。
            entity.setInvulnerable(true);
            entity.setExtendedLifetime();
        }
        if (level >= 3) {
            // 三级：防虚空、防 /kill 删除。关掉重力，否则每 tick 被重力拉下去再拉回来会一直“回弹”。
            entity.setNoGravity(true);
            VOID_GUARDED.add(entity);
        }
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (event.getPlayer() == null || event.getPlayer().level.isClientSide) return;
        if (!(event.getEntity() instanceof ItemEntity)) return;
        ItemEntity entity = (ItemEntity) event.getEntity();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;

        // 六级：防丢失，不会被丢出。
        // 注意：ItemTossEvent 触发时物品已从背包扣除、实体已加入世界；只取消事件会让实体消失，
        // 必须把这份物品重新放回背包。
        if (Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) {
            PlayerEntity player = event.getPlayer();
            ItemStack back = stack.copy();
            event.setCanceled(true);
            // 拥有六级萝莉即永久解锁专属储物室。
            UltimateStorage.unlock(player.getUUID());
            if (player.inventory.add(back)) return;
            // 背包满：直接收进专属储物室；储物室也满时才生成受保护的掉落物。
            if (UltimateStorage.store(player.getUUID(), back)) return;
            ItemEntity dropped = new ItemEntity(player.level,
                    player.getX(), player.getY() + 0.5D, player.getZ(), back);
            applyProtection(dropped, Factorial.level(back));
            player.level.addFreshEntity(dropped);
            if (Factorial.level(back) >= 3) KILL_GUARD.put(dropped, back.copy());
            return;
        }

        // 只有制作者能捡回；没有制作者时退回归属丢弃者。
        UUID owner = Factorial.creator(stack);
        CompoundNBT tag = stack.getOrCreateTag();
        if (owner != null) tag.putUUID(OWNER_TAG, owner);

        entity.setItem(stack);
        int level = Factorial.level(stack);
        applyProtection(entity, level);
        // 五级起「防任意伤害（即使是 kill）」：记录一份，被 /kill 直接删除时补回。
        if (level >= 3) KILL_GUARD.put(entity, stack.copy());
    }

    /** 区块重新加载出的掉落物同样套用保护，避免重进世界后失效（客户端同样登记，用于本地托底）。 */
    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent event) {
        if (!(event.getEntity() instanceof ItemEntity)) return;
        ItemEntity entity = (ItemEntity) event.getEntity();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        int level = Factorial.level(stack);
        if (level <= 0) return;
        if (event.getWorld() != null && !event.getWorld().isClientSide) {
            // 外部强制掉落绕过 Player.drop 时，仍在 ItemEntity 进入世界这一层兜底。
            List<PlayerEntity> protectors = entity.level.getEntitiesOfClass(PlayerEntity.class,
                    entity.getBoundingBox().inflate(8.0D));
            for (PlayerEntity protector : protectors) {
                if (!Protection.isProtected(protector)) continue;
                event.setCanceled(true);
                // 对方可能只是复制了一份掉落，原物品仍在背包；只有真的丢了才补回。
                LoliArbiter.restoreIfMissing(protector, stack);
                return;
            }
        }
        applyProtection(entity, level);
        if (level >= 3 && event.getWorld() != null && !event.getWorld().isClientSide) {
            KILL_GUARD.put(entity, stack.copy());
        }
    }

    /**
     * 防虚空 + 防 /kill：最低悬浮在 y=-60，被直接删除的掉落物原地补回。
     * 服务端与客户端都执行托底，避免客户端本地物理把掉落物继续往下拽。
     */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        World level = event.world;
        if (level == null) return;
        boolean client = level.isClientSide;
        if (!FIRE_GUARDED.isEmpty()) {
            Iterator<ItemEntity> iterator = FIRE_GUARDED.iterator();
            while (iterator.hasNext()) {
                ItemEntity entity = iterator.next();
                if (entity.removed) {
                    iterator.remove();
                    continue;
                }
                if (entity.level == level) {
                    entity.clearFire();
                    entity.setRemainingFireTicks(0);
                }
            }
        }
        if (!VOID_GUARDED.isEmpty()) {
            Iterator<ItemEntity> iterator = VOID_GUARDED.iterator();
            while (iterator.hasNext()) {
                ItemEntity entity = iterator.next();
                if (entity.removed) {
                    iterator.remove();
                    continue;
                }
                if (entity.level != level) continue;
                if (!entity.isNoGravity()) entity.setNoGravity(true);
                if (entity.getY() < -60.0D) {
                    double x = entity.getX();
                    double z = entity.getZ();
                    entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    entity.setRemainingFireTicks(0);
                    // 服务端主动同步一次位置；客户端只跟随，不再本地反弹。
                    entity.setPos(x, -60.0D, z);
                    if (!client) {
                        entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    }
                }
            }
        }
        if (!client && !KILL_GUARD.isEmpty()) restoreKilled(level);
    }

    /**
     * 1.16.5 没有 RemovalReason，只能做保守补回：只在附近有玩家、且该玩家没有这件物品时视为
     * 「被外部删除」，重新生成一份；拾取与区块卸载都不会命中，避免复制。
     */
    private static void restoreKilled(World level) {
        List<Reborn> reborn = new ArrayList<Reborn>();
        Iterator<Map.Entry<ItemEntity, ItemStack>> iterator = KILL_GUARD.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<ItemEntity, ItemStack> entry = iterator.next();
            ItemEntity entity = entry.getKey();
            if (!entity.removed) continue;
            if (entity.level != level) continue;
            if (!missingFromNearbyPlayers(level, entity, entry.getValue())) {
                iterator.remove();
                continue;
            }
            reborn.add(new Reborn(entry.getValue().copy(),
                    entity.getX(), entity.getY(), entity.getZ()));
            iterator.remove();
        }
        for (Reborn task : reborn) {
            ItemEntity entity = new ItemEntity(level, task.x, task.y, task.z, task.stack);
            int level2 = Factorial.level(task.stack);
            applyProtection(entity, level2);
            level.addFreshEntity(entity);
            if (level2 >= 3) KILL_GUARD.put(entity, task.stack.copy());
        }
    }

    /** 附近有玩家，且没有任何一个玩家背包里已有同一件物品。 */
    private static boolean missingFromNearbyPlayers(World level, ItemEntity entity, ItemStack stack) {
        List<PlayerEntity> players = level.getEntitiesOfClass(PlayerEntity.class,
                entity.getBoundingBox().inflate(64.0D));
        if (players.isEmpty()) return false;
        for (PlayerEntity player : players) {
            if (LoliArbiter.contains(player, stack)) return false;
        }
        return true;
    }

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent event) {
        ItemEntity entity = event.getItem();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        CompoundNBT tag = stack.getTag();
        PlayerEntity picker = event.getPlayer();
        int level = Factorial.level(stack);

        // 先看制作者：即使掉落物没有 LoliOwner 标签，非制作者也不能捡氪金萝莉。
        UUID creator = Factorial.creator(stack);
        if (creator != null && !creator.equals(picker.getUUID())
                && (level >= 4 || Factorial.creatorOnly(stack))) {
            event.setCanceled(true);
            return;
        }
        if (tag == null || !tag.hasUUID(OWNER_TAG)) return;
        UUID owner = tag.getUUID(OWNER_TAG);
        if (owner.equals(picker.getUUID())) {
            // 回到制作者背包后清掉归属，避免下次转手时仍然锁死。
            tag.remove(OWNER_TAG);
            entity.setItem(stack);
            if (level >= 6) UltimateStorage.unlock(picker.getUUID());
            return;
        }
        // 四级起：制作者以外的玩家（即使制作者离线）都不能捡起。
        if (level >= 4) event.setCanceled(true);
    }
}
