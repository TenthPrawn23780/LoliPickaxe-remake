package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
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
        // 头部槽：有萝莉时提供 1 个；没有萝莉时回收，连带把头部饰品退回背包。
        CuriosCompat.setSlotCount(player, "head", hasLoli ? 1 : 0);
        // 通用槽：
        // - 普通萝莉：每个阶乘等级 1 格；
        // - 氪金萝莉：已占用格数 + 1，永远保留一个空位；填满后自动再加，无限提供。
        // 氪金萝莉：已占用 + 1，始终只保留一个空位；装满后自动再加，无限扩展。
        // 普通萝莉：固定为阶乘等级数量。
        int desired = hasPickaxe ? CuriosCompat.occupied(player, "curio") + 1 : Math.max(1, normalLevel);
        CuriosCompat.setSlotCount(player, "curio", desired);
        // 同一时间只允许一个萝莉在饰品栏里。
        CuriosCompat.enforceSingleLoli(player);
    }

}
