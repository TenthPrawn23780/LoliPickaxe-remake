package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.config.LegacyLoliSettings;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.WorkbenchContainer;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 持有萝莉相关的查询与事件：背包扫描、同一 tick 缓存、闪避与反击。
 *
 * <p>1.16.5 把「容器」类型命名为 Container / CraftingInventory，玩家背包字段为
 * {@code player.inventory}；其余判定顺序与 1.20.1 完全一致，保证「手里/背包/饰品/
 * 光标/合成栏都算持有」的语义不变。</p>
 */
@Mod.EventBusSubscriber(modid = com.anotherstar.lolipickaxe.LoliPickaxe.MODID)
public final class HeldLoliEvents {

    /** 同一 tick 内的持有物缓存，避免防御、属性、状态、事件反复扫描背包。 */
    private static final Map<UUID, CachedLists> TICK_CACHE =
            new ConcurrentHashMap<UUID, CachedLists>();

    private HeldLoliEvents() {
    }

    /** 缓存条目；1.16.5 不能使用 record，改为等价的不可变数据类。 */
    private static final class CachedLists {
        private final int tick;
        private final List<ItemStack> all;
        private final List<ItemStack> usable;

        private CachedLists(int tick, List<ItemStack> all, List<ItemStack> usable) {
            this.tick = tick;
            this.all = all;
            this.usable = usable;
        }

        private int tick() { return tick; }
        private List<ItemStack> all() { return all; }
        private List<ItemStack> usable() { return usable; }
    }

    /** 缓存只保留最近活跃的玩家，避免长期运行后无限增长。 */
    private static void trimCache() {
        if (TICK_CACHE.size() > 64) TICK_CACHE.clear();
    }

    /** 光标（容器界面里鼠标携带）上的萝莉。 */
    public static ItemStack carriedPickaxe(PlayerEntity player) {
        if (player == null || player.inventory == null || player.containerMenu == null) return ItemStack.EMPTY;
        ItemStack stack = player.inventory.getCarried();
        if (stack != null && stack.getItem() instanceof SmallLoliPickaxeItem) return stack;
        return ItemStack.EMPTY;
    }

    /** 优先返回主手、副手、饰品栏、背包、合成栏、光标中的第一把萝莉。 */
    public static ItemStack findPickaxe(PlayerEntity player) {
        if (player == null || player.inventory == null) return ItemStack.EMPTY;
        if (player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem) return player.getMainHandItem();
        if (player.getOffhandItem().getItem() instanceof SmallLoliPickaxeItem) return player.getOffhandItem();
        for (ItemStack curio : CuriosCompat.stacks(player)) {
            if (curio.getItem() instanceof SmallLoliPickaxeItem) return curio;
        }
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.inventory.getItem(i);
            if (stack.getItem() instanceof SmallLoliPickaxeItem) return stack;
        }
        for (ItemStack stack : menuPickaxes(player)) return stack;
        return carriedPickaxe(player);
    }

    /** 背包里所有萝莉镐：状态/药水效果不再只取第一把，非手持也能生效；光标上的也计入。 */
    public static List<ItemStack> findPickaxes(PlayerEntity player) {
        if (player == null) return Collections.emptyList();
        CachedLists cached = TICK_CACHE.get(player.getUUID());
        if (cached != null && cached.tick() == player.tickCount) return cached.all();
        List<ItemStack> fresh = scanPickaxes(player);
        trimCache();
        TICK_CACHE.put(player.getUUID(), new CachedLists(player.tickCount, fresh, null));
        return fresh;
    }

    private static List<ItemStack> scanPickaxes(PlayerEntity player) {
        // 构造期（LivingEntity.<init>）背包还没初始化，直接返回空表。
        if (player.inventory == null) return Collections.emptyList();
        List<ItemStack> result = new ArrayList<ItemStack>(2);
        if (player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem) {
            result.add(player.getMainHandItem());
        }
        if (player.getOffhandItem().getItem() instanceof SmallLoliPickaxeItem) {
            result.add(player.getOffhandItem());
        }
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.inventory.getItem(i);
            if (stack.getItem() instanceof SmallLoliPickaxeItem) result.add(stack);
        }
        result.addAll(menuPickaxes(player));
        for (ItemStack curio : CuriosCompat.stacks(player)) {
            if (curio.getItem() instanceof SmallLoliPickaxeItem) result.add(curio);
        }
        ItemStack carried = carriedPickaxe(player);
        if (!carried.isEmpty()) result.add(carried);
        return result;
    }

    /** 只返回真正允许该玩家使用的萝莉：非制作者且未开放他人使用时不计入任何加成。 */
    public static List<ItemStack> findUsablePickaxes(PlayerEntity player) {
        if (player == null) return Collections.emptyList();
        CachedLists cached = TICK_CACHE.get(player.getUUID());
        if (cached != null && cached.tick() == player.tickCount && cached.usable() != null) {
            return cached.usable();
        }
        List<ItemStack> all = findPickaxes(player);
        List<ItemStack> result = new ArrayList<ItemStack>();
        for (ItemStack stack : all) {
            if (Factorial.canUse(stack, player)) result.add(stack);
        }
        TICK_CACHE.put(player.getUUID(), new CachedLists(player.tickCount, all, result));
        return result;
    }

    public static ItemStack findUsablePickaxe(PlayerEntity player) {
        for (ItemStack stack : findUsablePickaxes(player)) return stack;
        return ItemStack.EMPTY;
    }

    /** 只检测玩家自身 2x2 合成栏；3x3 合成台与合成结果格不计入。 */
    public static List<ItemStack> menuPickaxes(PlayerEntity player) {
        List<ItemStack> result = new ArrayList<ItemStack>(2);
        if (player == null || player.containerMenu == null) return result;
        if (player.containerMenu instanceof WorkbenchContainer) return result;
        Container menu = player.containerMenu;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (!(slot.container instanceof CraftingInventory)) continue;
            ItemStack stack = slot.getItem();
            if (stack.getItem() instanceof SmallLoliPickaxeItem) result.add(stack);
        }
        return result;
    }

    /**
     * 闪避：摔落伤害在拥有飞行升级时完全抵消；煤升级按等级给概率闪避。
     * 1.16.5 没有伤害类型标签，用 DamageSource.FALL 与 msgId 双重判断。
     */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntityLiving() instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) event.getEntityLiving();
        if (player.level.isClientSide) return;
        ItemStack stack = findUsablePickaxe(player);
        if (stack.isEmpty()) return;
        if (isFall(event.getSource()) && PassiveBonusEvents.hasFlightUpgrade(player)) {
            event.setCanceled(true);
            return;
        }
        int coal = LoliPickaxeLevels.get(stack, UpgradeType.COAL);
        double chance = LoliValues.dodge(coal);
        if (coal > 0 && player.getRandom().nextDouble() < chance) {
            event.setCanceled(true);
        }
    }

    private static boolean isFall(DamageSource source) {
        if (source == null) return false;
        if (source == DamageSource.FALL) return true;
        return "fall".equals(source.getMsgId());
    }

    /**
     * 反击：装了黑曜石升级后，只要被攻击就反击；哪怕伤害被完全抵消（未掉血）也触发。
     * 普通萝莉走真伤储存；氪金萝莉与近战同强度，直接走 hitWithLoli。
     */
    @SubscribeEvent(receiveCanceled = true)
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntityLiving() instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) event.getEntityLiving();
        if (player.level.isClientSide) return;
        ItemStack stack = findUsablePickaxe(player);
        if (stack.isEmpty()) return;
        int level = LoliPickaxeLevels.get(stack, UpgradeType.OBSIDIAN);
        if (level <= 0) return;
        Entity source = event.getSource().getEntity();
        if (!(source instanceof LivingEntity) || source == player) return;
        LivingEntity attacker = (LivingEntity) source;
        if (!(stack.getItem() instanceof LoliPickaxeItem)) {
            LegacyLoliSettings settings = LegacyLoliSettings.read(stack);
            if (!settings.counterAttack) return;
            if (player.distanceTo(attacker) > Math.max(1, settings.attackRange)) return;
        } else {
            if (!EventSettings.getBoolean("counterAttack", true)) return;
            // 氪金萝莉的反伤与近战同强度：直接判定攻击者死亡（同样结算掉落）。
            LoliCombat.hitWithLoli(attacker, player, true);
            return;
        }
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        // 反伤写入目标的 NBT 真伤储存，由 DamageStore 每 tick 结算。
        DamageStore.submit(player, attacker, BigDecimal.ZERO,
                BigDecimal.valueOf(Math.max(1.0D, damage)));
        player.heal(Math.min(damage * 0.5F, player.getMaxHealth() - player.getHealth()));
    }
}
