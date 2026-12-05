package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.ability.Factorial;
import com.anotherstar.lolipickaxe.compat.CuriosCompat;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 绑定诅咒/诅咒免疫：
 * - 持有任意一级阶乘集合萝莉：清除绑定诅咒；
 * - 持有四级及以上：清除所有诅咒附魔（例如七咒之戒附加的诅咒）。
 * 只处理玩家自己的背包、光标与 Curios 槽，不改动世界中的其它物品。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class CurseImmunityEvents {

    private CurseImmunityEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide()) return;
        if (player.tickCount % 20 != 0) return;

        int level = heldFactorialLevel(player);
        if (level <= 0) return;

        boolean allCurses = level >= 3;
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(player.getMainHandItem());
        stacks.add(player.getOffhandItem());
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) stacks.add(player.getInventory().getItem(i));
        if (player.containerMenu != null) stacks.add(player.containerMenu.getCarried());
        stacks.addAll(CuriosCompat.stacks(player));

        boolean changed = false;
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) continue;
            ItemStack updated = stripCurses(stack, allCurses);
            if (updated == stack) continue;
            changed = true;
            if (CuriosCompat.replace(player, stack, updated)) continue;
            // 背包/光标中的物品直接改原对象即可；Curios 已单独写回。
        }
        if (changed && player.containerMenu != null) player.containerMenu.broadcastChanges();
    }

    private static int heldFactorialLevel(Player player) {
        int level = 0;
        if (player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem
                && Factorial.canUse(player.getMainHandItem(), player)) {
            level = Factorial.level(player.getMainHandItem());
        }
        if (player.getOffhandItem().getItem() instanceof SmallLoliPickaxeItem
                && Factorial.canUse(player.getOffhandItem(), player)) {
            level = Math.max(level, Factorial.level(player.getOffhandItem()));
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof SmallLoliPickaxeItem && Factorial.canUse(stack, player)) {
                level = Math.max(level, Factorial.level(stack));
            }
        }
        if (player.containerMenu != null && player.containerMenu.getCarried().getItem() instanceof SmallLoliPickaxeItem) {
            level = Math.max(level, Factorial.level(player.containerMenu.getCarried()));
        }
        for (ItemStack stack : CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof SmallLoliPickaxeItem && Factorial.canUse(stack, player)) {
                level = Math.max(level, Factorial.level(stack));
            }
        }
        return level;
    }

    /** 返回移除诅咒后的物品；没有变化时返回原对象，调用方可据此跳过同步。 */
    private static ItemStack stripCurses(ItemStack stack, boolean allCurses) {
        Map<Enchantment, Integer> enchantments = new java.util.HashMap<>(EnchantmentHelper.getEnchantments(stack));
        if (enchantments.isEmpty()) return stack;
        boolean changed = false;
        Iterator<Map.Entry<Enchantment, Integer>> it = enchantments.entrySet().iterator();
        while (it.hasNext()) {
            Enchantment enchantment = it.next().getKey();
            if (enchantment == Enchantments.BINDING_CURSE || (allCurses && enchantment.isCurse())) {
                it.remove();
                changed = true;
            }
        }
        if (!changed) return stack;
        ItemStack copy = stack.copy();
        EnchantmentHelper.setEnchantments(enchantments, copy);
        // 背包里的原物品需要同步写回；Curios 由调用方 replace。
        stack.setTag(copy.getTag());
        return copy;
    }
}
