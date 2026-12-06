package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import com.anotherstar.lolipickaxe.bridge.LivingEvent;
import com.anotherstar.lolipickaxe.bridge.LivingHealEvent;
import com.anotherstar.lolipickaxe.bridge.PlayerInteractEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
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

/**
 * 玩家保护：容器防遗失、防禁用、实体交互拦截、回血锁与每 tick 血量锁执行
 * （主工程 event/PlayerGuardEvents 的 Fabric 对应实现）。
 */
public final class PlayerGuardEvents {

    private PlayerGuardEvents() {}

    /** 终极（四级）防遗失：不能被放进普通储存容器。 */
    @SubscribeEvent
    public static void onContainerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (player.level().isClientSide()) return;
        if ((player.tickCount % 5) != 0) return;
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null) return;
        if (menu instanceof UltimateStorageMenu) return;
        if (menu instanceof InventoryMenu || menu instanceof CraftingMenu) return;

        boolean changed = false;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container instanceof Inventory) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (Factorial.level(stack) < UpgradeType.FACTORIAL.maxLevel) continue;
            ItemStack back = stack.copy();
            slot.set(ItemStack.EMPTY);
            UltimateStorage.unlock(player.getUUID());
            if (!player.getInventory().add(back) && !UltimateStorage.store(player.getUUID(), back)) {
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

    /** 防禁用：阶乘集合三级的萝莉不会被冷却。 */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide()) return;
        if ((player.tickCount & 15) == 0
                && !UltimateStorage.isUnlocked(player.getUUID())
                && hasUltimateLoli(player)) {
            UltimateStorage.unlock(player.getUUID());
        }
        if (!hasFactorial3(player)) return;
        var small = com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get();
        var ultimate = com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get();
        // 1.21.4：ItemCooldowns 改用 ResourceLocation 作为键（不再是 Item）。
        var cooldowns = player.getCooldowns();
        var smallId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(small);
        if (smallId != null) cooldowns.removeCooldown(smallId);
        var ultimateId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ultimate);
        if (ultimateId != null) cooldowns.removeCooldown(ultimateId);
    }

    private static boolean hasUltimateLoli(Player player) {
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) return true;
        }
        return false;
    }

    private static boolean hasFactorial3(Player player) {
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (Factorial.level(stack) >= 3) return true;
        }
        return false;
    }

    /** 终极萝莉不能被放进展示框、盔甲架、运输容器等实体。 */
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
        return target instanceof net.minecraft.world.entity.decoration.ItemFrame
                || target instanceof net.minecraft.world.entity.decoration.ArmorStand
                || target instanceof net.minecraft.world.Container;
    }

    /** 真实伤害血量锁：目标试图回血时直接拒绝。 */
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
    }
}
