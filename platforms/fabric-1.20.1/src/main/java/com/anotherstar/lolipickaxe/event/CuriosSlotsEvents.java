package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Curios 槽位扩展（主工程 event/CuriosSlotsEvents 的 Fabric 对应实现）。
 * Curios 未安装时 CuriosCompat 返回空，整个处理器自然 no-op。
 */
public final class CuriosSlotsEvents {

    private CuriosSlotsEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide()) return;
        int normalLevel = 0;
        boolean hasPickaxe = false;
        boolean hasAnyLoli = false;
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
        try {
            int head = CuriosCompat.slotCount(player, "head");
            if (head < 1) CuriosCompat.setSlotCount(player, "head", 1);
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
