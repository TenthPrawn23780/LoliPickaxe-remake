package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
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
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import com.anotherstar.lolipickaxe.registry.ModItems;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.Container;
import com.anotherstar.lolipickaxe.combat.DamageStore;

@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class PlayerGuardEvents {

    private PlayerGuardEvents() {}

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
            if (Factorial.level(stack) < UpgradeType.FACTORIAL.maxLevel) continue;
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
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            if (Factorial.canUse(stack, player) && Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) return true;
        }
        if (Factorial.canUse(player.getMainHandItem(), player)
                && Factorial.level(player.getMainHandItem()) >= UpgradeType.FACTORIAL.maxLevel) return true;
        if (Factorial.canUse(player.getOffhandItem(), player)
                && Factorial.level(player.getOffhandItem()) >= UpgradeType.FACTORIAL.maxLevel) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (Factorial.canUse(stack, player) && Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) return true;
        }
        return false;
    }

    private static boolean hasFactorial3(Player player) {
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            if (Factorial.canUse(stack, player) && Factorial.level(stack) >= 3) return true;
        }
        if (Factorial.canUse(player.getMainHandItem(), player)
                && Factorial.level(player.getMainHandItem()) >= 3) return true;
        if (Factorial.canUse(player.getOffhandItem(), player)
                && Factorial.level(player.getOffhandItem()) >= 3) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (Factorial.canUse(stack, player) && Factorial.level(stack) >= 3) return true;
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
        if (Factorial.level(stack) < 6) return false;
        // 六级：展示框（含荧光展示框）与盔甲架；以及任何实现 Container 的实体会把物品收进去。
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
        if (LoliCombat.isHealthLocked(event.getEntity()) || DamageStore.hasActiveTrue(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LoliCombat.enforceHealthLock(event.getEntity());
        // 绝对防御：每 tick 把受保护者的血量与生存状态顶回最大值（含 /kill、虚空、火焰）。
        if (event.getEntity() instanceof Player player && LoliCombat.isProtected(player)) {
            player.setInvisible(false);
            LoliCombat.keepAlive(player);
        }
}
}
