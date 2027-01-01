package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
        return entity != null && (Protection.isProtected(entity) || com.anotherstar.lolipickaxe.arch.LoliArchitecture.isProtected(entity));
    }

    /** 攻击源是否来自萝莉（普通萝莉、氪金萝莉、实体萝莉）。 */
    public static boolean isLoliSource(Entity source) {
        if (source instanceof LoliEntity) return true;
        if (!(source instanceof Player player)) return false;
        if (player.getInventory() == null) return false;
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (stack.getItem() instanceof SmallLoliPickaxeItem) return true;
        }
        return false;
    }

    /** 这次交互是否涉及萝莉；不涉及则所有仲裁直接放行。 */
    public static boolean involved(LivingEntity target, DamageSource source) {
        if (target != null && isProtected(target)) return true;
        return source != null && isLoliSource(source.getEntity());
    }

    public static boolean allowHealthWrite(LivingEntity entity) {
        // 本模组自己的写血放行，避免递归。
        if (HealthGuard.isHealthWriteAllowed()) return true;
        // 原版系统或玩家主动操作产生的写入视为合法。
        if (LoliStateGuard.isNativeWrite()) return true;
        // 真伤结算期间，外部任何写血都被仲裁层拒绝。
        if (DamageStore.hasActiveTrue(entity)) return false;
        if (!isProtected(entity)) return true;
        // 白名单式防御：这次写入无法解释来源，记录并拒绝。
        LoliStateGuard.markForeignWrite(entity.getUUID(), entity.level().getGameTime());
        return false;
    }

    public static boolean allowHurt(LivingEntity entity, DamageSource source) {
        if (HealthGuard.isForceKilling(entity)) return true;
        if (HealthGuard.isHealthWriteAllowed()) return true;
        // 真伤结算期间，外部任何写血都被仲裁层拒绝。
        if (DamageStore.hasActiveTrue(entity)) return false;
        // 功能压制：被压制的目标发出的伤害对受保护方无效（零交互制胜）。
        if (source != null && source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker
                && isProtected(entity)) {
            if (LoliRuntime.isSuppressed(attacker.getUUID(), entity.level().getGameTime())) return false;
        }
        if (!Protection.isProtectedExact(entity) && !com.anotherstar.lolipickaxe.arch.LoliArchitecture.isProtected(entity)) return true;
        return false;
    }

    public static boolean allowDie(LivingEntity entity) {
        if (HealthGuard.isForceKilling(entity)) return true;
        if (HealthGuard.isHealthWriteAllowed()) return true;
        // 实体萝莉只有内部请出/退散/配置清理才允许走 die；外部模组不可直接杀。
        if (entity instanceof LoliEntity) return LoliEntity.isInternalRemoval();
        // 死亡不可逆，这里用实时判定，不吃 tick 缓存。
        return !Protection.isProtectedExact(entity) && !com.anotherstar.lolipickaxe.arch.LoliArchitecture.isProtected(entity);
    }

    public static boolean allowRemove(LivingEntity entity) {
        if (HealthGuard.isForceKilling(entity)) return true;
        if (entity instanceof LoliEntity) return LoliEntity.isInternalRemoval();
        return !Protection.isProtectedExact(entity) && !com.anotherstar.lolipickaxe.arch.LoliArchitecture.isProtected(entity);
    }

    public static boolean allowDrop(Player player) {
        return player == null || !isProtected(player);
    }

    public static boolean allowDrop(LivingEntity entity) {
        return entity == null || !isProtected(entity);
    }

    public static boolean allowInventoryClear(Player player) {
        return player == null || !isProtected(player);
    }

    /**
     * 「防丢弃」生效的阶乘集合等级下限。
     *
     * <p>阶乘集合的防护档位是 1 防火 / 2 不消失 / 3 防虚空 / 5 防任意伤害；
     * 只有到 5 级（防任意伤害）才拦下丢弃并转存进储藏室，低于该等级按正常掉落处理。</p>
     */
    public static final int DROP_GUARD_LEVEL = 5;

    /** 该物品是否要拦下丢弃并转存进萝莉镐储藏室。 */
    public static boolean guardsDrop(ItemStack stack) {
        return isLoliItem(stack)
                && com.anotherstar.lolipickaxe.core.Factorial.level(stack) >= DROP_GUARD_LEVEL;
    }

    /** 是否本模组的萝莉镐（只有这类物品才做“丢了才补回”）。 */
    public static boolean isLoliItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof SmallLoliPickaxeItem;
    }

    /** 背包/副手/饰品/光标里是否仍有同一件物品。 */
    public static boolean contains(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        if (player.getInventory() != null) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (ItemStack.isSameItemSameComponents(player.getInventory().getItem(i), stack)) return true;
            }
        }
        if (ItemStack.isSameItemSameComponents(player.getMainHandItem(), stack)) return true;
        if (ItemStack.isSameItemSameComponents(player.getOffhandItem(), stack)) return true;
        if (player.containerMenu != null
                && ItemStack.isSameItemSameComponents(player.containerMenu.getCarried(), stack)) return true;
        for (ItemStack curio : CuriosCompat.stacks(player)) {
            if (ItemStack.isSameItemSameComponents(curio, stack)) return true;
        }
        return false;
    }

    /**
     * 丢弃被拦下后的回收：直接存进萝莉镐储藏室，失败再退背包、最后专属储物室。
     *
     * <p><b>不做 contains 检查</b>：光标丢到窗口外（{@code slotId == -999}）时，
     * 调用方在 {@code player.drop(carried, true)} 之后会无条件把 {@code carried}
     * 置空，而这一刻物品还挂在光标上。若这里因为「身上已有」而跳过，
     * 光标随即被清空，物品就凭空消失了。</p>
     */
    public static boolean recoverDropped(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        ItemStack back = stack.copy();
        // 正开着专属储物室：必须放回菜单自己的格子。
        // 直接写文件会在关界面时被菜单的旧副本覆盖，物品就永久消失了。
        if (player.containerMenu instanceof com.anotherstar.lolipickaxe.menu.UltimateStorageMenu menu
                && menu.storeBack(back)) {
            return true;
        }
        // 否则进「专属储物室」；存不下才退背包，都失败则返回 false 让调用方放行掉落。
        UltimateStorage.unlock(player.getUUID());
        if (UltimateStorage.store(player.getUUID(), back)) return true;
        return player.getInventory().add(back);
    }

    /**
     * 只有原物品确实不在玩家身上时才补回，避免“复制一份掉落”造成复制。
     *
     * <p>优先存进玩家自己那把萝莉镐的储藏室；没有镐子或储藏室满了才退回背包，
     * 最后才落到专属储物室，保证任何情况下都不会丢。</p>
     */
    /**
     * 把地上的萝莉掉落物真正补回玩家身上。
     *
     * <p>与 {@link #restoreIfMissing} 不同：<b>不做 contains 检查</b>。地上的掉落物是独立物品，
     * 玩家背包里就算还有一把同款，也不能因此把地上的这把直接删掉
     * （例如被 /kill 补回、或玩家持有两把同款时）。</p>
     */
    public static boolean restoreDropped(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        ItemStack back = stack.copy();
        if (player.containerMenu instanceof com.anotherstar.lolipickaxe.menu.UltimateStorageMenu menu
                && menu.storeBack(back)) {
            return true;
        }
        if (player.getInventory().add(back)) return true;
        UltimateStorage.unlock(player.getUUID());
        return UltimateStorage.store(player.getUUID(), back);
    }

    public static boolean restoreIfMissing(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        if (contains(player, stack)) return true;
        ItemStack back = stack.copy();
        // 同上：正开着专属储物室时放回菜单格子，否则会被关界面时的旧副本覆盖。
        if (player.containerMenu instanceof com.anotherstar.lolipickaxe.menu.UltimateStorageMenu menu
                && menu.storeBack(back)) {
            return true;
        }
        // 优先退回背包：丢出后应直接回到背包，而不是进储物室“消失”。
        if (player.getInventory().add(back)) return true;
        UltimateStorage.unlock(player.getUUID());
        return UltimateStorage.store(player.getUUID(), back);
    }
}
