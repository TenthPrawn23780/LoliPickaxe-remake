package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.event.PassiveBonusEvents;
import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.inventory.container.WorkbenchContainer;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.combat.LoliCombat;

/** 免伤、反打、常驻效果。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class HeldLoliEvents {

    private HeldLoliEvents() {}

    /**
     * 光标（容器界面里鼠标携带）上的物品：整理背包时萝莉被举在光标上，
     * 也应当继续被检测到，避免加成与「是否持有」判定出现瞬间断档。
     */
    public static ItemStack carriedPickaxe(PlayerEntity player) {
        if (player == null || player.openContainer == null) return ItemStack.EMPTY;
        ItemStack stack = player.inventory.getItemStack();
        if (stack != null && stack.getItem() instanceof SmallLoliPickaxeItem) return stack;
        return ItemStack.EMPTY;
    }

    public static ItemStack findPickaxe(PlayerEntity player) {
        if (player.getHeldItemMainhand().getItem() instanceof SmallLoliPickaxeItem) return player.getHeldItemMainhand();
        if (player.getHeldItemOffhand().getItem() instanceof SmallLoliPickaxeItem) return player.getHeldItemOffhand();
        // 空手时优先饰品栏中的萝莉，保证打开储物室时客户端/服务端目标一致。
        ItemStack curio = com.anotherstar.lolipickaxe.curios.CuriosCompat.firstLoli(player);
        if (!curio.isEmpty()) return curio;
        for (int i = 0; i < 36; i++) {
            ItemStack s = player.inventory.getStackInSlot(i);
            if (s.getItem() instanceof SmallLoliPickaxeItem) return s;
        }
        // 合成栏 / 工作台 / 合成结果格里的萝莉也要被检测到。
        for (ItemStack s : menuPickaxes(player)) return s;
        return carriedPickaxe(player);
    }

    /**
     * 同一 tick 内的持有物缓存。
     * findPickaxes 会被防御、属性、状态、事件反复调用，同一 tick 结果一致，
     * 缓存一份可以避免每 tick 几十次背包扫描。
     */
    private static final java.util.Map<java.util.UUID, CachedLists> TICK_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 1.16.5 是 Java 8，没有 record，用不可变小类代替。 */
    private static final class CachedLists {
        private final int tick;
        private final java.util.List<ItemStack> all;
        private final java.util.List<ItemStack> usable;

        private CachedLists(int tick, java.util.List<ItemStack> all, java.util.List<ItemStack> usable) {
            this.tick = tick;
            this.all = all;
            this.usable = usable;
        }

        private int tick() { return tick; }

        private java.util.List<ItemStack> all() { return all; }

        private java.util.List<ItemStack> usable() { return usable; }
    }

    /** 缓存只保留最近活跃的玩家，避免长期运行后无限增长。 */
    private static void trimCache() {
        if (TICK_CACHE.size() > 64) TICK_CACHE.clear();
    }

    /** 背包里所有萝莉镐：状态/药水效果不再只取第一把，非手持也能生效；光标上的也计入。 */
    public static java.util.List<ItemStack> findPickaxes(PlayerEntity player) {
        if (player == null) return java.util.Collections.<ItemStack>emptyList();
        CachedLists cached = TICK_CACHE.get(player.getUniqueID());
        if (cached != null && cached.tick() == player.ticksExisted) return cached.all();
        java.util.List<ItemStack> fresh = scanPickaxes(player);
        trimCache();
        TICK_CACHE.put(player.getUniqueID(), new CachedLists(player.ticksExisted, fresh, null));
        return fresh;
    }

    private static java.util.List<ItemStack> scanPickaxes(PlayerEntity player) {
        // 构造期（LivingEntity.<init>）背包还没初始化，直接返回空表。
        if (player.inventory == null) return java.util.Collections.<ItemStack>emptyList();
        java.util.List<ItemStack> result = new java.util.ArrayList<>(2);
        if (player.getHeldItemMainhand().getItem() instanceof SmallLoliPickaxeItem) {
            result.add(player.getHeldItemMainhand());
        }
        if (player.getHeldItemOffhand().getItem() instanceof SmallLoliPickaxeItem) {
            result.add(player.getHeldItemOffhand());
        }
        for (int i = 0; i < 36; i++) {
            ItemStack s = player.inventory.getStackInSlot(i);
            if (s.getItem() instanceof SmallLoliPickaxeItem) result.add(s);
        }
        for (ItemStack s : menuPickaxes(player)) result.add(s);
        result.addAll(com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player).stream()
                .filter(s -> s.getItem() instanceof SmallLoliPickaxeItem)
                .collect(java.util.stream.Collectors.<ItemStack>toList()));
        ItemStack carried = carriedPickaxe(player);
        if (!carried.isEmpty()) result.add(carried);
        return result;
    }

    /** 只返回真正允许该玩家使用的萝莉：非制作者且未开放他人使用时不计入任何加成。 */
    public static java.util.List<ItemStack> findUsablePickaxes(PlayerEntity player) {
        if (player == null) return java.util.Collections.<ItemStack>emptyList();
        CachedLists cached = TICK_CACHE.get(player.getUniqueID());
        if (cached != null && cached.tick() == player.ticksExisted && cached.usable() != null) {
            return cached.usable();
        }
        java.util.List<ItemStack> all = findPickaxes(player);
        java.util.List<ItemStack> result = new java.util.ArrayList<>();
        for (ItemStack stack : all) {
            if (com.anotherstar.lolipickaxe.core.Factorial.canUse(stack, player)) result.add(stack);
        }
        TICK_CACHE.put(player.getUniqueID(), new CachedLists(player.ticksExisted, all, result));
        return result;
    }

    public static ItemStack findUsablePickaxe(PlayerEntity player) {
        for (ItemStack stack : findUsablePickaxes(player)) return stack;
        return ItemStack.EMPTY;
    }

    /** 只检测玩家自身 2x2 合成栏；3x3 合成台与合成结果格不再计入。 */
    public static java.util.List<ItemStack> menuPickaxes(PlayerEntity player) {
        java.util.List<ItemStack> result = new java.util.ArrayList<>(2);
        if (player.openContainer == null) return result;
        if (player.openContainer instanceof WorkbenchContainer) return result;
        for (Slot slot : player.openContainer.inventorySlots) {
            if (!(slot.inventory instanceof CraftingInventory)) continue;
            ItemStack stack = slot.getStack();
            if (stack.getItem() instanceof SmallLoliPickaxeItem) result.add(stack);
        }
        return result;
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntityLiving() instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) event.getEntityLiving();
        if (player.world.isRemote) return;
        ItemStack stack = findUsablePickaxe(player);
        if (stack.isEmpty()) return;
        if (event.getSource() == DamageSource.FALL
                && PassiveBonusEvents.hasFlightUpgrade(player)) {
            event.setCanceled(true);
            return;
        }
        double chance = LoliValues.dodge(LoliPickaxeLevels.get(stack, UpgradeType.COAL));
        if (LoliPickaxeLevels.get(stack, UpgradeType.COAL) > 0 && player.world.rand.nextDouble() < chance) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntityLiving() instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) event.getEntityLiving();
        if (player.world.isRemote) return;
        ItemStack stack = findUsablePickaxe(player);
        if (stack.isEmpty()) return;
        // 反击：装了黑曜石升级后，只要被攻击就反击；哪怕伤害被完全抵消（未掉血）也触发。
        int level = LoliPickaxeLevels.get(stack, UpgradeType.OBSIDIAN);
        if (level <= 0) return;
        Entity src = event.getSource().getTrueSource();
        if (!(src instanceof LivingEntity)) return;
        LivingEntity attacker = (LivingEntity) src;
        if (attacker == player) return;
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) {
            com.anotherstar.lolipickaxe.config.LegacyLoliSettings settings =
                    com.anotherstar.lolipickaxe.config.LegacyLoliSettings.read(stack);
            if (!settings.counterAttack) return;
            if (player.getDistance(attacker) > Math.max(1, settings.attackRange)) return;
        } else {
            if (!com.anotherstar.lolipickaxe.config.LoliConfig.counterAttack) return;
            // 氪金萝莉的反伤与近战同强度：直接判定攻击者死亡（同样结算掉落）。
            LoliCombat.hitWithLoli(attacker, player, true);
            return;
        }
        float dmg = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        // 反伤写入目标的 NBT 真伤储存，由 DamageStore 每 tick 结算。
        com.anotherstar.lolipickaxe.combat.DamageStore.submit(player, attacker,
                java.math.BigDecimal.ZERO,
                java.math.BigDecimal.valueOf(Math.max(1.0D, dmg)));
        player.heal(Math.min(dmg * 0.5F, player.getMaxHealth() - player.getHealth()));
    }
}
