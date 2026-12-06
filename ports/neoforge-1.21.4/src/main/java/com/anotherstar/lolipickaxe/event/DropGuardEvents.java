package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.api.ItemDataHolder;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.neoforged.bus.api.EventPriority;

@EventBusSubscriber(modid = Constants.MODID)
public final class DropGuardEvents {

    public static final String OWNER_TAG = "LoliOwner";

    /** 需要防虚空托底的掉落物（弱引用，实体被移除后自动回收）。 */
    private static final Set<ItemEntity> VOID_GUARDED =
            Collections.newSetFromMap(new WeakHashMap<>());

    /** 一级起防火/防岩浆的掉落物。 */
    private static final Set<ItemEntity> FIRE_GUARDED =
            Collections.newSetFromMap(new WeakHashMap<>());

    /** 三级及以上阶乘萝莉的掉落物：即使被 /kill 等直接删除也要原地补回。 */
    private static final Map<ItemEntity, ItemStack> KILL_GUARD = new HashMap<>();

    /**
     * 死亡不掉落（阶乘三级及以上）：玩家死亡时把这类萝莉从掉落物中取出暂存，重生后再归还。
     * 避免因 keepInventory 关闭而丢失。
     */
    private static final Map<UUID, List<ItemStack>> DEATH_KEEP = new HashMap<>();

    /** 补回掉落物时暂存的位置与物品。 */
    private record Reborn(ItemStack stack, double x, double y, double z) {}

    private DropGuardEvents() {}

    /** 死亡掉落结算：把阶乘四级及以上的萝莉从掉落物里取出暂存，做到死亡不掉落。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<ItemStack> kept = new ArrayList<>();
        event.getDrops().removeIf(drop -> {
            ItemStack stack = drop.getItem();
            if (stack.getItem() instanceof SmallLoliPickaxeItem
                    && Factorial.level(stack) >= 4) {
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
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        restoreDeathKeep(event.getEntity());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) restoreDeathKeep(event.getEntity());
    }

    /**
     * 玩家在「已死亡但还没重生」的状态下退出游戏时，暂存列表只存在于内存里，
     * 服务器重启就会丢。这里在登出时把它落盘到专属储物室，保证一定不丢。
     */
    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<ItemStack> kept = DEATH_KEEP.remove(player.getUUID());
        if (kept == null || kept.isEmpty()) return;
        UltimateStorage.unlock(player.getUUID());
        for (ItemStack stack : kept) {
            if (!UltimateStorage.store(player.getUUID(), stack)) {
                // 储物室也满了：直接放回背包，背包满才放弃（极端情况）。
                player.getInventory().add(stack);
            }
        }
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
            applyProtection(dropped, Factorial.level(stack));
            player.level().addFreshEntity(dropped);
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
        if (event.getPlayer().level().isClientSide()) return;
        ItemEntity entity = event.getEntity();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;

        // 六级：防丢失，不会被丢出。
        // 注意：ItemTossEvent 触发时物品已从背包扣除、实体已加入世界；只取消事件会让实体消失，
        // 必须把这份物品重新放回背包。
        if (Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) {
            Player player = event.getPlayer();
            ItemStack back = stack.copy();
            event.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
            // 拥有六级萝莉即永久解锁专属储物室。
            UltimateStorage.unlock(player.getUUID());
            if (player.getInventory().add(back)) return;
            // 背包满：直接收进专属储物室；储物室也满时才生成受保护的掉落物。
            if (UltimateStorage.store(player.getUUID(), back)) return;
            ItemEntity dropped = new ItemEntity(player.level(),
                    player.getX(), player.getY() + 0.5D, player.getZ(), back);
            applyProtection(dropped, Factorial.level(back));
            player.level().addFreshEntity(dropped);
            if (Factorial.level(back) >= 3) KILL_GUARD.put(dropped, back.copy());
            return;
        }

        // 只有制作者能捡回；没有制作者时退回归属丢弃者。
        UUID owner = Factorial.creator(stack);
        // 1.21.1：getOrCreateTag() -> ItemDataHolder 读-改-写。
        CompoundTag tag = ItemDataHolder.get().editableTag(stack);
        if (owner != null) tag.putUUID(OWNER_TAG, owner);
        ItemDataHolder.get().setTag(stack, tag);

        entity.setItem(stack);
        int level = Factorial.level(stack);
        applyProtection(entity, level);
        // 五级起「防任意伤害（即使是 kill）」：记录一份，被 /kill 直接删除时补回。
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
        if (!event.getLevel().isClientSide()) {
            // 外部强制掉落绕过 Player.drop 时，仍在 ItemEntity 进入世界这一层兜底。
            var protectors = entity.level().getEntitiesOfClass(Player.class, entity.getBoundingBox().inflate(8.0D));
            for (Player protector : protectors) {
                if (!com.anotherstar.lolipickaxe.combat.Protection.isProtected(protector)) continue;
                event.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
                // 对方可能只是复制了一份掉落，原物品仍在背包；只有真的丢了才补回。
                com.anotherstar.lolipickaxe.combat.LoliArbiter.restoreIfMissing(protector, stack);
                return;
            }
        }
        applyProtection(entity, lv);
        if (lv >= 3 && !event.getLevel().isClientSide()) KILL_GUARD.put(entity, stack.copy());
    }

    /**
     * 防虚空 + 防 /kill：最低悬浮在 y=-60，被直接 KILLED 的掉落物原地补回。
     * 服务端与客户端都执行托底，避免客户端本地物理把掉落物继续往下拽。
     */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        boolean client = event.getLevel().isClientSide();
        if (!FIRE_GUARDED.isEmpty()) {
            Iterator<ItemEntity> it = FIRE_GUARDED.iterator();
            while (it.hasNext()) {
                ItemEntity entity = it.next();
                if (entity.isRemoved()) { it.remove(); continue; }
                if (entity.level() == event.getLevel()) {
                    entity.clearFire();
                    entity.setRemainingFireTicks(0);
                }
            }
        }
        if (!VOID_GUARDED.isEmpty()) {
            Iterator<ItemEntity> it = VOID_GUARDED.iterator();
            while (it.hasNext()) {
                ItemEntity entity = it.next();
                if (entity.isRemoved()) {
                    it.remove();
                    continue;
                }
                if (entity.level() != event.getLevel()) continue;
                if (!entity.isNoGravity()) entity.setNoGravity(true);
                if (entity.getY() < -60.0D) {
                    double x = entity.getX();
                    double z = entity.getZ();
                    entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    entity.setRemainingFireTicks(0);
                    // 服务端主动同步一次位置；客户端只跟随，不再本地反弹。
                    if (!client) {
                        entity.teleportTo(x, -60.0D, z);
                        entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    } else {
                        entity.setPos(x, -60.0D, z);
                    }
                }
            }
        }
        if (!client && !KILL_GUARD.isEmpty()) restoreKilled(event.getLevel());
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
            int lv = Factorial.level(r.stack());
            applyProtection(entity, lv);
            level.addFreshEntity(entity);
            if (lv >= 3) KILL_GUARD.put(entity, r.stack().copy());
        }
    }

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        ItemEntity entity = event.getItemEntity();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        // 1.21.1：getTag() -> ItemDataHolder.tag()（返回副本，只读）。
        CompoundTag tag = ItemDataHolder.get().tag(stack);
        Player picker = event.getPlayer();
        int level = Factorial.level(stack);

        // 先看制作者：即使掉落物没有 LoliOwner 标签，非制作者也不能捡氪金萝莉。
        UUID creator = Factorial.creator(stack);
        if (creator != null && !creator.equals(picker.getUUID())
                && (level >= 4 || Factorial.creatorOnly(stack))) {
            event.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
            return;
        }
        if (tag == null || !tag.hasUUID(OWNER_TAG)) return;
        UUID owner = tag.getUUID(OWNER_TAG);
        if (owner.equals(picker.getUUID())) {
            // 回到制作者背包后清掉归属，避免下次转手时仍然锁死。
            tag.remove(OWNER_TAG);
            ItemDataHolder.get().setTag(stack, tag);
            entity.setItem(stack);
            if (level >= 6) UltimateStorage.unlock(picker.getUUID());
            return;
        }
        // 四级起：制作者以外的玩家（即使制作者离线）都不能捡起。
        if (level >= 4) event.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
    }
}
