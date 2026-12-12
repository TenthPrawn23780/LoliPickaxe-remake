package com.anotherstar.lolipickaxe.curios;

import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.ArrayList;
import java.util.List;

/** 直连 Curios API 的可靠实现；只有 Curios 已安装时才会加载本类。 */
public final class CuriosDirect {

    private CuriosDirect() {}

    public static void registerItems() {
        ICurioItem curio = new ICurioItem() {
            @Override
            public boolean canEquip(SlotContext slotContext, ItemStack stack) {
                String id = slotContext.identifier();
                return "head".equals(id) || "curio".equals(id) || "charm".equals(id) || "necklace".equals(id);
            }
        };
        CuriosApi.registerCurio(ModItems.SMALL_LOLI_PICKAXE.get(), curio);
        CuriosApi.registerCurio(ModItems.LOLI_PICKAXE.get(), curio);
    }

    private static ICuriosItemHandler handler(PlayerEntity player) {
        return CuriosApi.getCuriosInventory(player).resolve().orElse(null);
    }

    public static List<ItemStack> stacks(PlayerEntity player) {
        List<ItemStack> result = new ArrayList<>();
        ICuriosItemHandler handler = handler(player);
        if (handler == null) return result;
        for (ICurioStacksHandler stacksHandler : handler.getCurios().values()) {
            IDynamicStackHandler stacks = stacksHandler.getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                ItemStack stack = stacks.getStackInSlot(i);
                if (!stack.isEmpty()) result.add(stack);
            }
        }
        return result;
    }

    public static int slotCount(PlayerEntity player, String type) {
        var helper = CuriosApi.getSlotHelper();
        if (helper != null) return helper.getSlotsForType(player, type);
        ICuriosItemHandler handler = handler(player);
        if (handler == null) return 0;
        return handler.getStacksHandler(type).map(ICurioStacksHandler::getSlots).orElse(0);
    }

    public static void ensureSlot(PlayerEntity player, String type, int desired) {
        ICuriosItemHandler handler = handler(player);
        if (handler == null || desired <= 0) return;
        int current = handler.getStacksHandler(type).map(ICurioStacksHandler::getSlots).orElse(0);
        if (current >= desired) return;
        if (current == 0) {
            handler.unlockSlotType(type, 1, true, true);
        }
        handler.growSlotType(type, desired - current);
    }

    public static int occupied(PlayerEntity player, String type) {
        ICuriosItemHandler handler = handler(player);
        if (handler == null) return 0;
        ICurioStacksHandler stacksHandler = handler.getCurios().get(type);
        if (stacksHandler == null) return 0;
        IDynamicStackHandler stacks = stacksHandler.getStacks();
        int occupied = 0;
        for (int i = 0; i < stacks.getSlots(); i++) {
            if (!stacks.getStackInSlot(i).isEmpty()) occupied++;
        }
        return occupied;
    }

    public static void setSlotCount(PlayerEntity player, String type, int target) {
        if (player == null || target < 0) return;
        // Curios 的 handler 只有在槽位类型已存在时才 grow；直接走 SlotHelper 可以在
        // 类型初始为 0（甚至还没有 handler）时创建/设置槽位。
        var helper = CuriosApi.getSlotHelper();
        if (helper != null) {
            helper.setSlotsForType(type, player, target);
            var handler = handler(player);
            if (handler != null) handler.processSlots();
            return;
        }
        ICuriosItemHandler handler = handler(player);
        if (handler == null) return;
        int current = handler.getStacksHandler(type).map(ICurioStacksHandler::getSlots).orElse(0);
        if (current == target) return;
        if (target > current) {
            if (current == 0) {
                handler.unlockSlotType(type, 1, true, false);
                current = 1;
            }
            if (target > current) handler.growSlotType(type, target - current);
        } else {
            handler.shrinkSlotType(type, current - target);
        }
    }

    public static boolean replace(PlayerEntity player, ItemStack oldStack, ItemStack newStack) {
        ICuriosItemHandler handler = handler(player);
        if (handler == null) return false;
        for (ICurioStacksHandler stacksHandler : handler.getCurios().values()) {
            IDynamicStackHandler stacks = stacksHandler.getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                ItemStack stack = stacks.getStackInSlot(i);
                if (stack == oldStack
                        || ItemStack.areItemsEqualIgnoreDurability(stack, oldStack)
                        || ItemStack.isSameItem(stack, oldStack)) {
                    stacks.setStackInSlot(i, newStack);
                    return true;
                }
            }
        }
        return false;
    }

    public static void enforceSingleLoli(PlayerEntity player) {
        List<ItemStack> lolis = new ArrayList<>();
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) lolis.add(stack);
        }
        for (int i = 1; i < lolis.size(); i++) {
            ItemStack extra = lolis.get(i).copy();
            if (replace(player, lolis.get(i), ItemStack.EMPTY) && !player.inventory.add(extra)) {
                player.drop(extra, false);
            }
        }
    }

    public static ItemStack firstLoli(PlayerEntity player) {
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return stack;
        }
        return ItemStack.EMPTY;
    }
}
