package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

/**
 * 中枢仲裁层。
 *
 * 原则：只有“萝莉参与”时才启用过滤；没有萝莉参与的场景全部放行，
 * 不对其他模组产生任何行为差异。所有血量/伤害/掉落/移除拦截都走这里，
 * 便于集中审计，而不是散落在各个 mixin。
 */
public final class LoliArbiter {

    private LoliArbiter() {}

    /**
     * 目标本身受萝莉绝对防御保护。
     * 这里保持“实时判定”，因为它是所有拦截的最终依据；非玩家会立刻返回，开销可以忽略。
     */
    public static boolean isProtected(LivingEntity entity) {
        return entity != null && Protection.isProtected(entity);
    }

    /** 攻击源是否来自萝莉（普通萝莉、氪金萝莉、实体萝莉）。 */
    public static boolean isLoliSource(Entity source) {
        if (source instanceof LoliEntity) return true;
        if (!(source instanceof PlayerEntity)) return false;
        PlayerEntity player = (PlayerEntity) source;
        if (player.inventory == null) return false;
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (stack.getItem() instanceof SmallLoliPickaxeItem) return true;
        }
        return false;
    }

    /** 这次交互是否涉及萝莉；不涉及则所有仲裁直接放行。 */
    public static boolean involved(LivingEntity target, DamageSource source) {
        if (target != null && isProtected(target)) return true;
        return source != null && isLoliSource(source.getTrueSource());
    }

    public static boolean allowHealthWrite(LivingEntity entity) {
        // 本模组自己的写血放行，避免递归。
        if (HealthGuard.isHealthWriteAllowed()) return true;
        // 真伤结算期间，外部任何写血都被仲裁层拒绝。
        if (DamageStore.hasActiveTrue(entity)) return false;
        if (!isProtected(entity)) return true;
        return false;
    }

    public static boolean allowHurt(LivingEntity entity, DamageSource source) {
        if (HealthGuard.isForceKilling(entity)) return true;
        if (HealthGuard.isHealthWriteAllowed()) return true;
        // 真伤结算期间，外部任何写血都被仲裁层拒绝。
        if (DamageStore.hasActiveTrue(entity)) return false;
        if (!Protection.isProtectedExact(entity)) return true;
        return false;
    }

    public static boolean allowDie(LivingEntity entity) {
        if (HealthGuard.isForceKilling(entity)) return true;
        if (HealthGuard.isHealthWriteAllowed()) return true;
        // 实体萝莉允许走自己的 die/remove 立即补生成。
        if (entity instanceof LoliEntity) return true;
        // 死亡不可逆，这里用实时判定，不吃 tick 缓存。
        return !Protection.isProtectedExact(entity);
    }

    public static boolean allowRemove(LivingEntity entity) {
        if (HealthGuard.isForceKilling(entity)) return true;
        if (entity instanceof LoliEntity) return true;
        return !Protection.isProtectedExact(entity);
    }

    public static boolean allowDrop(PlayerEntity player) {
        return player == null || !isProtected(player);
    }

    public static boolean allowDrop(LivingEntity entity) {
        return entity == null || !isProtected(entity);
    }

    public static boolean allowInventoryClear(PlayerEntity player) {
        return player == null || !isProtected(player);
    }

    /** 是否本模组的萝莉镐（只有这类物品才做“丢了才补回”）。 */
    public static boolean isLoliItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof SmallLoliPickaxeItem;
    }

    /** 背包/副手/饰品/光标里是否仍有同一件物品。 */
    public static boolean contains(PlayerEntity player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        if (player.inventory != null) {
            for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
                if (ItemStack.areItemsEqualIgnoreDurability(player.inventory.getStackInSlot(i), stack)) return true;
            }
        }
        if (ItemStack.areItemsEqualIgnoreDurability(player.getHeldItemMainhand(), stack)) return true;
        if (ItemStack.areItemsEqualIgnoreDurability(player.getHeldItemOffhand(), stack)) return true;
        if (player.openContainer != null
                && ItemStack.areItemsEqualIgnoreDurability(player.inventory.getItemStack(), stack)) return true;
        for (ItemStack curio : CuriosCompat.stacks(player)) {
            if (ItemStack.areItemsEqualIgnoreDurability(curio, stack)) return true;
        }
        return false;
    }

    /** 只有原物品确实不在玩家身上时才补回，避免“复制一份掉落”造成复制。 */
    public static void restoreIfMissing(PlayerEntity player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return;
        if (contains(player, stack)) return;
        ItemStack back = stack.copy();
        UltimateStorage.unlock(player.getUniqueID());
        if (player.inventory.addItemStackToInventory(back)) return;
        UltimateStorage.store(player.getUniqueID(), back);
    }
}
