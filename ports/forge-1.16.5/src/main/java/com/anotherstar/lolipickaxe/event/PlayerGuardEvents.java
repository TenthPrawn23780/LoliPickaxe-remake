package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.WorkbenchContainer;
import net.minecraft.inventory.container.PlayerContainer;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import com.anotherstar.lolipickaxe.registry.ModItems;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import net.minecraft.entity.item.ItemFrameEntity;
import net.minecraft.entity.item.ArmorStandEntity;
import net.minecraft.inventory.IInventory;
import com.anotherstar.lolipickaxe.combat.DamageStore;
import net.minecraft.item.Item;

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
        if (!(event.player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.player;
        if (player.world.isRemote) return;
        // 容器扫描开销与槽位数成正比，没必要每 tick 做。
        if ((player.ticksExisted % 5) != 0) return;
        Container menu = player.openContainer;
        if (menu == null) return;
        if (menu instanceof UltimateStorageMenu) return;
        // 玩家自身物品栏（含 2x2）与工作台是升级合成路径，允许临时放入四级萝莉。
        if (menu instanceof PlayerContainer || menu instanceof WorkbenchContainer) return;

        boolean changed = false;
        for (int i = 0; i < menu.inventorySlots.size(); i++) {
            Slot slot = menu.inventorySlots.get(i);
            // 只检查容器侧槽位，玩家背包槽位不处理。
            if (slot.inventory instanceof PlayerInventory) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (Factorial.level(stack) < UpgradeType.FACTORIAL.maxLevel) continue;
            ItemStack back = stack.copy();
            slot.putStack(ItemStack.EMPTY);
            UltimateStorage.unlock(player.getUniqueID());
            if (!player.inventory.addItemStackToInventory(back) && !UltimateStorage.store(player.getUniqueID(), back)) {
                // 背包和专属储物室都满时放在脚下，掉落物仍会被本类的生成保护接管。
                ItemEntity dropped = new ItemEntity(player.world,
                        player.getPosX(), player.getPosY() + 0.5D, player.getPosZ(), back);
                dropped.setInvulnerable(true);
                dropped.setNoDespawn();
                player.world.addEntity(dropped);
            }
            slot.onSlotChanged();
            changed = true;
        }
        if (changed) menu.detectAndSendChanges();
    }

    /** 防禁用：阶乘集合三级的萝莉不会被冷却（清掉手持/背包中该物品的冷却计时）。 */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        PlayerEntity player = event.player;
        if (player.world.isRemote) return;
        // 第一次拿到四级阶乘萝莉/氪金萝莉时永久解锁专属储物室。
        if ((player.ticksExisted & 15) == 0
                && !UltimateStorage.isUnlocked(player.getUniqueID())
                && hasUltimateLoli(player)) {
            UltimateStorage.unlock(player.getUniqueID());
        }
        if (!hasFactorial3(player)) return;
        Item small = com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get();
        Item ultimate = com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get();
        if (player.getCooldownTracker().hasCooldown(small)) player.getCooldownTracker().removeCooldown(small);
        if (player.getCooldownTracker().hasCooldown(ultimate)) player.getCooldownTracker().removeCooldown(ultimate);
    }

    private static boolean hasUltimateLoli(PlayerEntity player) {
        for (ItemStack stack : com.anotherstar.lolipickaxe.event.HeldLoliEvents.findUsablePickaxes(player)) {
            if (Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) return true;
        }
        return false;
    }

    private static boolean hasFactorial3(PlayerEntity player) {
        for (ItemStack stack : com.anotherstar.lolipickaxe.event.HeldLoliEvents.findUsablePickaxes(player)) {
            if (Factorial.level(stack) >= 3) return true;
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
            event.setCancellationResult(ActionResultType.FAIL);
        }
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (blockUltimateLoliIntoTarget(event.getTarget(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(ActionResultType.FAIL);
        }
    }

    private static boolean blockUltimateLoliIntoTarget(Entity target, ItemStack stack) {
        if (target == null || stack == null || stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
        if (Factorial.level(stack) < 6) return false;
        // 六级：展示框（含荧光展示框）与盔甲架；以及任何实现 Container 的实体会把物品收进去。
        return target instanceof net.minecraft.entity.item.ItemFrameEntity
                || target instanceof net.minecraft.entity.item.ArmorStandEntity
                || target instanceof net.minecraft.inventory.IInventory;
    }

    /**
     * 真实伤害血量锁：目标试图回血时直接拒绝，配合 Factorial/LoliCombat 的逐 tick 强制，
     * 阻止限伤 / 死亡回血类目标把被真实伤害压低（或清零）的血量设回去。
     */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        if (LoliCombat.isHealthLocked(event.getEntityLiving()) || DamageStore.hasActiveTrue(event.getEntityLiving())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingUpdateEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        // 血量锁只在有锁时才有实际动作，内部已做空集合快速返回。
        LoliCombat.enforceHealthLock(event.getEntityLiving());
}
}
