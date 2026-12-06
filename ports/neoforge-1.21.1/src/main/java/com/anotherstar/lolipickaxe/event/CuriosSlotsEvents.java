package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Curios 槽位扩展：
 * - 携带任意萝莉时确保有 1 个头部槽（Curios 默认 head 槽为 1）；
 * - 普通萝莉每级额外提供 1 个通用饰品槽；
 * - 氪金萝莉至少保证 1 个通用饰品槽；
 * - 只增不减，避免取下萝莉时把饰品挤掉。
 */
@EventBusSubscriber(modid = Constants.MODID)
public final class CuriosSlotsEvents {

    private CuriosSlotsEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        int normalLevel = 0;
        boolean hasPickaxe = false;
        boolean hasAnyLoli = false;
        // 与加成检测使用同一来源：主手/副手/背包/2x2 合成栏/光标/Curios。
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (!Factorial.canUse(stack, player)) continue;
            hasAnyLoli = true;
            if (stack.getItem() instanceof LoliPickaxeItem) {
                hasPickaxe = true;
            } else {
                normalLevel = Math.max(normalLevel, Factorial.level(stack));
            }
        }

        boolean hasLoli = normalLevel > 0 || hasPickaxe || hasAnyLoli;
        if (!hasLoli) return;
        // 只增不减：避免其他模组（例如诡厄巫法）已经提供的饰品格被回收，
        // 也避免 shrink 时把已佩戴的饰品挤掉/抛异常导致储物室打不开。
        try {
            int head = CuriosCompat.slotCount(player, "head");
            if (head < 1) CuriosCompat.setSlotCount(player, "head", 1);
            // 普通萝莉：至少 1 格，并按阶乘等级给格；
            // 氪金萝莉：已占用 + 1，始终保留一个空位，无限扩展。
            int desired = hasPickaxe
                    ? CuriosCompat.occupied(player, "curio") + 1
                    : Math.max(1, normalLevel);
            int current = CuriosCompat.slotCount(player, "curio");
            if (desired > current) CuriosCompat.setSlotCount(player, "curio", desired);
            CuriosCompat.enforceSingleLoli(player);
        } catch (Throwable error) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] Curios 槽位同步失败", error);
        }
    }
}
