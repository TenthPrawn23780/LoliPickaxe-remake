package com.anotherstar.lolipickaxe.curios;

import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CuriosDirect::onCurioUnequip);
    }

    /**
     * 绑定诅咒免疫：Curios 从饰品槽取出物品前会发 CurioUnequipEvent，
     * 结果 ALLOW 可绕过其内部的绑定诅咒检查（DynamicStackHandler.extractItem）。
     */
    private static void onCurioUnequip(top.theillusivec4.curios.api.event.CurioUnequipEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!com.anotherstar.lolipickaxe.combat.CurseRules.ignoresBindingCurse(player)) return;
        ItemStack stack = event.getStack();
        if (stack.isEmpty()) return;
        if (net.minecraft.world.item.enchantment.EnchantmentHelper.hasBindingCurse(stack)) {
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
        }
    }

    private static ICuriosItemHandler handler(Player player) {
        return CuriosApi.getCuriosInventory(player).resolve().orElse(null);
    }

    public static List<ItemStack> stacks(Player player) {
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

    public static int slotCount(Player player, String type) {
        var helper = CuriosApi.getSlotHelper();
        if (helper != null) return helper.getSlotsForType(player, type);
        ICuriosItemHandler handler = handler(player);
        if (handler == null) return 0;
        return handler.getStacksHandler(type).map(ICurioStacksHandler::getSlots).orElse(0);
    }

    public static void ensureSlot(Player player, String type, int desired) {
        ICuriosItemHandler handler = handler(player);
        if (handler == null || desired <= 0) return;
        int current = handler.getStacksHandler(type).map(ICurioStacksHandler::getSlots).orElse(0);
        if (current >= desired) return;
        if (current == 0) {
            handler.unlockSlotType(type, 1, true, true);
        }
        handler.growSlotType(type, desired - current);
    }

    public static int occupied(Player player, String type) {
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

    public static void setSlotCount(Player player, String type, int target) {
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

    public static boolean replace(Player player, ItemStack oldStack, ItemStack newStack) {
        ICuriosItemHandler handler = handler(player);
        if (handler == null) return false;
        for (ICurioStacksHandler stacksHandler : handler.getCurios().values()) {
            IDynamicStackHandler stacks = stacksHandler.getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                ItemStack stack = stacks.getStackInSlot(i);
                if (stack == oldStack
                        || ItemStack.isSameItemSameTags(stack, oldStack)
                        || ItemStack.isSameItem(stack, oldStack)) {
                    stacks.setStackInSlot(i, newStack);
                    return true;
                }
            }
        }
        return false;
    }

    public static void enforceSingleLoli(Player player) {
        List<ItemStack> lolis = new ArrayList<>();
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) lolis.add(stack);
        }
        for (int i = 1; i < lolis.size(); i++) {
            ItemStack extra = lolis.get(i).copy();
            if (replace(player, lolis.get(i), ItemStack.EMPTY) && !player.getInventory().add(extra)) {
                player.drop(extra, false);
            }
        }
    }

    public static ItemStack firstLoli(Player player) {
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return stack;
        }
        return ItemStack.EMPTY;
    }
}
