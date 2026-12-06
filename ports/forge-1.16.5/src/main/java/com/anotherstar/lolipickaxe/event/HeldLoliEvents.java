package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 持有萝莉相关事件的 1.16.5 最小 stub。
 *
 * <p>核心层用这两个静态方法枚举玩家身上“可用萝莉镐”。这里给出一个安全、无副作用的
 * 实现：扫描背包、主手、副手与打开的容器，只保留普通/氪金萝莉，不读取外部 mod 数据。
 * 真正的事件订阅与过滤留待后续接入。</p>
 */
public final class HeldLoliEvents {

    private HeldLoliEvents() {}

    /** 玩家身上（背包 + 主副手 + 容器）所有萝莉镐，列表永不返回 null。 */
    public static List<ItemStack> findUsablePickaxes(PlayerEntity player) {
        List<ItemStack> result = new ArrayList<>();
        if (player == null || player.inventory == null) return result;
        addIfLoli(result, player.getMainHandItem());
        addIfLoli(result, player.getOffhandItem());
        for (int i = 0; i < player.inventory.getContainerSize(); i++) {
            addIfLoli(result, player.inventory.getItem(i));
        }
        result.addAll(menuPickaxes(player));
        return result;
    }

    /** 当前打开容器里的萝莉镐（含光标堆叠），列表永不返回 null。 */
    public static List<ItemStack> menuPickaxes(PlayerEntity player) {
        if (player == null || player.inventory == null || player.containerMenu == null) {
            return Collections.emptyList();
        }
        List<ItemStack> result = new ArrayList<>();
        Container menu = player.containerMenu;
        for (int i = 0; i < menu.inventorySlots.size(); i++) {
            addIfLoli(result, menu.getSlot(i).getStack());
        }
        addIfLoli(result, player.inventory.getCarried());
        return result;
    }

    private static void addIfLoli(List<ItemStack> out, ItemStack stack) {
        if (stack != null && !stack.isEmpty()
                && (stack.getItem() instanceof SmallLoliPickaxeItem
                    || stack.getItem() instanceof LoliPickaxeItem)) {
            out.add(stack);
        }
    }
}
