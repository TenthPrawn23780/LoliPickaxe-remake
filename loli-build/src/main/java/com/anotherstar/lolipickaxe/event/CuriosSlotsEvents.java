package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.ability.Factorial;
import com.anotherstar.lolipickaxe.compat.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Curios 槽位扩展：
 * - 携带任意萝莉时确保有 1 个头部槽（Curios 默认 head 槽为 1）；
 * - 普通萝莉每级额外提供 1 个通用饰品槽；
 * - 氪金萝莉至少保证 1 个通用饰品槽；
 * - 只增不减，避免取下萝莉时把饰品挤掉。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class CuriosSlotsEvents {

    private CuriosSlotsEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide()) return;
        if (player.tickCount % 5 != 0) return;

        int normalLevel = 0;
        boolean hasPickaxe = false;
        for (ItemStack stack : ownedStacks(player)) {
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (!Factorial.canUse(stack, player)) continue;
            if (stack.getItem() instanceof LoliPickaxeItem) {
                hasPickaxe = true;
            } else {
                normalLevel = Math.max(normalLevel, Factorial.level(stack));
            }
        }

        // 头部槽：有萝莉时提供 1 个；没有萝莉时回收，连带把头部饰品退回背包。
        CuriosCompat.setSlotCount(player, "head", (normalLevel > 0 || hasPickaxe) ? 1 : 0);
        // 通用槽：基础 1 个 + 普通萝莉每级 1 个 + 氪金萝莉额外 1 个。
        // 实时增减：萝莉放进专属储物室/分页仓库后，额外槽立即回收。
        int extra = normalLevel + (hasPickaxe ? 1 : 0);
        CuriosCompat.setSlotCount(player, "curio", 1 + extra);
        // 同一时间只允许一个萝莉在饰品栏里。
        CuriosCompat.enforceSingleLoli(player);
    }

    private static java.util.List<ItemStack> ownedStacks(Player player) {
        java.util.List<ItemStack> stacks = new java.util.ArrayList<>();
        stacks.add(player.getMainHandItem());
        stacks.add(player.getOffhandItem());
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) stacks.add(player.getInventory().getItem(i));
        stacks.addAll(CuriosCompat.stacks(player));
        return stacks;
    }
}
