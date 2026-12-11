package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.item.ArmorStandEntityEntityEntity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.item.ItemFrameEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.WorkbenchContainer;
import net.minecraft.inventory.container.PlayerContainer;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResultType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 玩家侧防护：终极萝莉防遗失、防禁用、不可放入展示框/盔甲架/容器、真实伤害血量锁。
 *
 * <p>1.16.5 差异：容器是 Container / PlayerInventory / Slot.container(IInventory)；
 * 实体类是 ItemFrame / ArmorStandEntity；1.20 的 LivingTickEvent 对应
 * {@code LivingEvent.LivingUpdateEvent}；取消交互的结果枚举是 InteractionResult。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class PlayerGuardEvents {

    private PlayerGuardEvents() {
    }

    /**
     * 终极（四级）防遗失：不能被放进普通储存容器。
     * 专属储物室（UltimateStorageMenu）与升级合成用的合成格除外。
     */
    @SubscribeEvent
    public static void onContainerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.player;
        if (player.level.isClientSide) return;
        // 容器扫描开销与槽位数成正比，没必要每 tick 做。
        if ((player.tickCount % 5) != 0) return;
        Container menu = player.containerMenu;
        if (menu == null) return;
        // 1.16.5 还没有 UltimateStorageMenu 类，按类名放行，后续接入时无需改动。
        if (menu.getClass().getName().contains("UltimateStorageMenu")) return;
        // 玩家自身物品栏（含 2x2）与工作台是升级合成路径，允许临时放入四级萝莉。
        if (menu instanceof PlayerContainer || menu instanceof WorkbenchContainer) return;

        boolean changed = false;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            // 只检查容器侧槽位，玩家背包槽位不处理。
            if (slot.container instanceof PlayerInventory) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (Factorial.level(stack) < UpgradeType.FACTORIAL.maxLevel) continue;
            ItemStack back = stack.copy();
            slot.set(ItemStack.EMPTY);
            UltimateStorage.unlock(player.getUUID());
            if (!player.inventory.add(back) && !UltimateStorage.store(player.getUUID(), back)) {
                // 背包和专属储物室都满时放在脚下，掉落物仍会被本类的生成保护接管。
                ItemEntity dropped = new ItemEntity(player.level,
                        player.getX(), player.getY() + 0.5D, player.getZ(), back);
                dropped.setInvulnerable(true);
                dropped.setExtendedLifetime();
                player.level.addFreshEntity(dropped);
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
        PlayerEntity player = event.player;
        if (player == null || player.level.isClientSide) return;
        // 第一次拿到四级阶乘萝莉/氪金萝莉时永久解锁专属储物室。
        if ((player.tickCount & 15) == 0
                && !UltimateStorage.isUnlocked(player.getUUID())
                && hasUltimateLoli(player)) {
            UltimateStorage.unlock(player.getUUID());
        }
        if (!hasFactorial3(player)) return;
        // 1.16.5 的注册表 stub 里 ModItems 还是 null，直接按玩家身上的萝莉物品清冷却，
        // 语义与 1.20.1 一致，也不依赖注册表是否已注入。
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (Factorial.level(stack) < 3) continue;
            Item item = stack.getItem();
            if (player.getCooldowns().isOnCooldown(item)) {
                player.getCooldowns().removeCooldown(item);
            }
        }
    }

    private static boolean hasUltimateLoli(PlayerEntity player) {
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel) return true;
        }
        return false;
    }

    private static boolean hasFactorial3(PlayerEntity player) {
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (Factorial.level(stack) >= 3) return true;
        }
        return false;
    }

    /**
     * 终极（四级）萝莉防遗失：不能被放进展示框、盔甲架、运输容器等可以承载/收纳物品的实体。
     * 覆盖 EntityInteract 与 EntityInteractSpecific 两条右键路径。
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
        // 六级：展示框与盔甲架；以及任何实现 IInventory 的实体会把物品收进去。
        return target instanceof ItemFrameEntity
                || target instanceof ArmorStandEntityEntity
                || target instanceof IInventory;
    }

    /**
     * 真实伤害血量锁：目标试图回血时直接拒绝，配合 Factorial/LoliCombat 的逐 tick 强制，
     * 阻止限伤 / 死亡回血类目标把被真实伤害压低（或清零）的血量设回去。
     */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntityLiving();
        if (entity == null || entity.level.isClientSide) return;
        if (LoliCombat.isHealthLocked(entity) || DamageStore.hasActiveTrue(entity)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingUpdateEvent event) {
        LivingEntity entity = event.getEntityLiving();
        if (entity == null || entity.level.isClientSide) return;
        // 血量锁只在有锁时才有实际动作，内部已做空集合快速返回。
        LoliCombat.enforceHealthLock(entity);
    }
}
