package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import com.anotherstar.lolipickaxe.bridge.EntityItemPickupEvent;
import com.anotherstar.lolipickaxe.bridge.EntityJoinLevelEvent;
import com.anotherstar.lolipickaxe.bridge.ItemTossEvent;
import com.anotherstar.lolipickaxe.bridge.LivingDropsEvent;
import com.anotherstar.lolipickaxe.bridge.PlayerEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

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
 * 掉落物保护（主工程 event/DropGuardEvents 的 Fabric 对应实现）。
 * 与 {@link LoliGuardEvents} 共用同一组静态集合，通过委托保持单份行为。
 */
public final class DropGuardEvents {

    public static final String OWNER_TAG = LoliGuardEvents.OWNER_TAG;

    private DropGuardEvents() {}

    /** 死亡掉落：把阶乘四级及以上萝莉从掉落物取出暂存。 */
    @SubscribeEvent(priority = com.anotherstar.lolipickaxe.bridge.EventPriority.LOWEST)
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
            LoliGuardEvents.deathKeep().computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).addAll(kept);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        restoreDeathKeep(event.getEntity());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) restoreDeathKeep(event.getEntity());
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<ItemStack> kept = LoliGuardEvents.deathKeep().remove(player.getUUID());
        if (kept == null || kept.isEmpty()) return;
        UltimateStorage.unlock(player.getUUID());
        for (ItemStack stack : kept) {
            if (!UltimateStorage.store(player.getUUID(), stack)) {
                player.getInventory().add(stack);
            }
        }
    }

    public static void restoreDeathKeep(Player player) {
        if (!(player instanceof ServerPlayer)) return;
        List<ItemStack> kept = LoliGuardEvents.deathKeep().remove(player.getUUID());
        if (kept == null || kept.isEmpty()) return;
        for (ItemStack stack : kept) {
            UltimateStorage.unlock(player.getUUID());
            if (player.getInventory().add(stack)) continue;
            if (UltimateStorage.store(player.getUUID(), stack)) continue;
            ItemEntity dropped = new ItemEntity(player.level(),
                    player.getX(), player.getY() + 0.5D, player.getZ(), stack);
            applyProtection(dropped, Factorial.level(stack));
            player.level().addFreshEntity(dropped);
            if (Factorial.level(stack) >= 3) LoliGuardEvents.killGuard().put(dropped, stack.copy());
        }
    }

    /** 按阶乘等级给掉落物套保护：1 防火、2 不消失、3 防虚空、5 防任意伤害。 */
    public static void applyProtection(ItemEntity entity, int level) {
        if (level >= 1) {
            entity.clearFire();
            entity.setRemainingFireTicks(0);
            LoliGuardEvents.fireGuarded().add(entity);
        }
        if (level >= 2) {
            entity.setInvulnerable(true);
            entity.setExtendedLifetime();
        }
        if (level >= 3) {
            entity.setNoGravity(true);
            LoliGuardEvents.voidGuarded().add(entity);
        }
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (event.getPlayer().level().isClientSide()) return;
        if (com.anotherstar.lolipickaxe.util.DropCapture.DROPS.get() != null) return;
        ItemEntity entity = event.getEntity();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;

        if (Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) {
            Player player = event.getPlayer();
            ItemStack back = stack.copy();
            event.setCanceled(true);
            UltimateStorage.unlock(player.getUUID());
            if (player.getInventory().add(back)) return;
            if (UltimateStorage.store(player.getUUID(), back)) return;
            ItemEntity dropped = new ItemEntity(player.level(),
                    player.getX(), player.getY() + 0.5D, player.getZ(), back);
            applyProtection(dropped, Factorial.level(back));
            player.level().addFreshEntity(dropped);
            if (Factorial.level(back) >= 3) LoliGuardEvents.killGuard().put(dropped, back.copy());
            return;
        }

        UUID owner = Factorial.creator(stack);
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        if (owner != null) {
            tag.putUUID(OWNER_TAG, owner);
            com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
        }

        entity.setItem(stack);
        int level = Factorial.level(stack);
        applyProtection(entity, level);
        if (level >= 3) LoliGuardEvents.killGuard().put(entity, stack.copy());
    }

    /** 区块重新加载出的掉落物同样套用保护。 */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        // 死亡掉落收集期间：不要抢先回收/补回，交给 LivingDropsEvent 统一暂存。
        if (com.anotherstar.lolipickaxe.util.DropCapture.DROPS.get() != null) return;
        if (!(event.getEntity() instanceof ItemEntity entity)) return;
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        int lv = Factorial.level(stack);
        if (lv <= 0) return;
        if (!event.getLevel().isClientSide()) {
            var protectors = entity.level().getEntitiesOfClass(Player.class, entity.getBoundingBox().inflate(8.0D));
            for (Player protector : protectors) {
                if (!Protection.isProtected(protector)) continue;
                // 地上的这把是独立物品：即使玩家身上已有同款，也必须真正补回/保留，不能因 contains 直接删掉。
                if (!LoliArbiter.restoreDropped(protector, stack)) continue;
                event.setCanceled(true);
                return;
            }
        }
        applyProtection(entity, lv);
        if (lv >= 3 && !event.getLevel().isClientSide()) {
            LoliGuardEvents.killGuard().put(entity, stack.copy());
        }
    }

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent event) {
        ItemEntity entity = event.getItem();
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        Player picker = event.getEntity();
        int level = Factorial.level(stack);

        UUID creator = Factorial.creator(stack);
        if (creator != null && !creator.equals(picker.getUUID())
                && (level >= 4 || Factorial.creatorOnly(stack))) {
            event.setCanceled(true);
            return;
        }
        if (tag == null || !tag.hasUUID(OWNER_TAG)) return;
        UUID owner = tag.getUUID(OWNER_TAG);
        if (owner.equals(picker.getUUID())) {
            tag.remove(OWNER_TAG);
            com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
            entity.setItem(stack);
            if (level >= 6) UltimateStorage.unlock(picker.getUUID());
            return;
        }
        if (level >= 4) event.setCanceled(true);
    }

    /** 防虚空 + 防 /kill 每 tick 托底。 */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        boolean client = event.level.isClientSide();
        if (!LoliGuardEvents.fireGuarded().isEmpty()) {
            Iterator<ItemEntity> it = LoliGuardEvents.fireGuarded().iterator();
            while (it.hasNext()) {
                ItemEntity entity = it.next();
                if (entity.isRemoved()) { it.remove(); continue; }
                if (entity.level() == event.level) {
                    entity.clearFire();
                    entity.setRemainingFireTicks(0);
                }
            }
        }
        if (!LoliGuardEvents.voidGuarded().isEmpty()) {
            Iterator<ItemEntity> it = LoliGuardEvents.voidGuarded().iterator();
            while (it.hasNext()) {
                ItemEntity entity = it.next();
                if (entity.isRemoved()) { it.remove(); continue; }
                if (entity.level() != event.level) continue;
                if (!entity.isNoGravity()) entity.setNoGravity(true);
                if (entity.getY() < -60.0D) {
                    double x = entity.getX();
                    double z = entity.getZ();
                    entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    entity.setRemainingFireTicks(0);
                    if (!client) {
                        entity.teleportTo(x, -60.0D, z);
                        entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    } else {
                        entity.setPos(x, -60.0D, z);
                    }
                }
            }
        }
        if (!client && !LoliGuardEvents.killGuard().isEmpty()) restoreKilled(event.level);
    }

    private record Reborn(ItemStack stack, double x, double y, double z) {}

    private static void restoreKilled(net.minecraft.world.level.Level level) {
        List<Reborn> reborn = new ArrayList<>();
        Iterator<Map.Entry<ItemEntity, ItemStack>> it = LoliGuardEvents.killGuard().entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ItemEntity, ItemStack> entry = it.next();
            ItemEntity entity = entry.getKey();
            if (!entity.isRemoved()) continue;
            if (entity.getRemovalReason() == Entity.RemovalReason.KILLED && entity.level() == level) {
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
            if (lv >= 3) LoliGuardEvents.killGuard().put(entity, r.stack().copy());
        }
    }
}
