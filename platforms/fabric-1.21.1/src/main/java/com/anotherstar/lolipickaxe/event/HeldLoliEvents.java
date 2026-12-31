package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 持有萝莉的统一入口（主工程 event/HeldLoliEvents 的 Fabric 对应实现）。
 *
 * <p>共享层 combat.Protection / combat.LoliArbiter / combat.CurseRules 直接引用此类，
 * 因此这里必须与主工程同名同 API。同一 tick 内的背包扫描结果做缓存，
 * 保证 isRemoved / getHealth 等热路径上的仲裁判定是 O(1)。</p>
 */
public final class HeldLoliEvents {

    private HeldLoliEvents() {}

    /** 光标（容器界面里鼠标携带）上的物品：整理背包时萝莉被举在光标上也要算。 */
    public static ItemStack carriedPickaxe(Player player) {
        if (player == null || player.containerMenu == null) return ItemStack.EMPTY;
        ItemStack stack = player.containerMenu.getCarried();
        if (stack != null && stack.getItem() instanceof SmallLoliPickaxeItem) return stack;
        return ItemStack.EMPTY;
    }

    public static ItemStack findPickaxe(Player player) {
        if (player == null) return ItemStack.EMPTY;
        if (player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem) return player.getMainHandItem();
        if (player.getOffhandItem().getItem() instanceof SmallLoliPickaxeItem) return player.getOffhandItem();
        ItemStack curio = CuriosCompat.firstLoli(player);
        if (!curio.isEmpty()) return curio;
        for (int i = 0; i < 36; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() instanceof SmallLoliPickaxeItem) return s;
        }
        for (ItemStack s : menuPickaxes(player)) return s;
        return carriedPickaxe(player);
    }

    private static final Map<UUID, CachedLists> TICK_CACHE = new ConcurrentHashMap<>();

    private record CachedLists(int tick, List<ItemStack> all, List<ItemStack> usable) {}

    private static void trimCache() {
        if (TICK_CACHE.size() > 64) TICK_CACHE.clear();
    }

    public static List<ItemStack> findPickaxes(Player player) {
        if (player == null) return List.of();
        CachedLists cached = TICK_CACHE.get(player.getUUID());
        if (cached != null && cached.tick() == player.tickCount) return cached.all();
        List<ItemStack> fresh = scanPickaxes(player);
        trimCache();
        TICK_CACHE.put(player.getUUID(), new CachedLists(player.tickCount, fresh, null));
        return fresh;
    }

    private static List<ItemStack> scanPickaxes(Player player) {
        if (player.getInventory() == null) return List.of();
        List<ItemStack> result = new ArrayList<>(2);
        if (player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem) {
            result.add(player.getMainHandItem());
        }
        if (player.getOffhandItem().getItem() instanceof SmallLoliPickaxeItem) {
            result.add(player.getOffhandItem());
        }
        for (int i = 0; i < 36; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() instanceof SmallLoliPickaxeItem) result.add(s);
        }
        for (ItemStack s : menuPickaxes(player)) result.add(s);
        result.addAll(CuriosCompat.stacks(player).stream()
                .filter(s -> s.getItem() instanceof SmallLoliPickaxeItem).toList());
        ItemStack carried = carriedPickaxe(player);
        if (!carried.isEmpty()) result.add(carried);
        return result;
    }

    /** 只返回真正允许该玩家使用的萝莉：非制作者且未开放他人使用时不计入任何加成。 */
    public static List<ItemStack> findUsablePickaxes(Player player) {
        if (player == null) return List.of();
        CachedLists cached = TICK_CACHE.get(player.getUUID());
        if (cached != null && cached.tick() == player.tickCount && cached.usable() != null) {
            return cached.usable();
        }
        List<ItemStack> all = findPickaxes(player);
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack stack : all) {
            if (Factorial.canUse(stack, player)) result.add(stack);
        }
        TICK_CACHE.put(player.getUUID(), new CachedLists(player.tickCount, all, result));
        return result;
    }

    public static ItemStack findUsablePickaxe(Player player) {
        for (ItemStack stack : findUsablePickaxes(player)) return stack;
        return ItemStack.EMPTY;
    }

    /** 只检测玩家自身 2x2 合成栏；3x3 合成台与合成结果格不再计入。 */
    public static List<ItemStack> menuPickaxes(Player player) {
        List<ItemStack> result = new ArrayList<>(2);
        if (player == null || player.containerMenu == null) return result;
        if (player.containerMenu instanceof CraftingMenu) return result;
        for (Slot slot : player.containerMenu.slots) {
            if (!(slot.container instanceof CraftingContainer)) continue;
            ItemStack stack = slot.getItem();
            if (stack.getItem() instanceof SmallLoliPickaxeItem) result.add(stack);
        }
        return result;
    }

    /** 任意升级已装（主工程 SmallLoliPickaxeItem.hasAnyUpgrade 的等价实现）。 */
    public static boolean hasAnyUpgrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        for (com.anotherstar.lolipickaxe.item.UpgradeType type
                : com.anotherstar.lolipickaxe.item.UpgradeType.values()) {
            if (com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(stack, type) > 0) return true;
        }
        return com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0;
    }

    /** 登出时主动清掉缓存，避免 UUID 复用导致的陈旧命中。 */
    public static void forget(UUID id) {
        if (id != null) TICK_CACHE.remove(id);
    }
}
