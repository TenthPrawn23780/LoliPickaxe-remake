package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;

/** 氪金萝莉左键范围攻击：对空气/生物左键触发，挖掘方块时不触发。 */
public final class ClientAreaAttack {

    private static long lastAttack;

    private ClientAreaAttack() {}

    /** 由 Minecraft#startAttack 的 Mixin 在按下左键时调用。 */
    public static void onAttack() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        // 瞄准方块 = 挖掘；瞄准生物 = 普通近战，两者都交给原版逻辑。
        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() != HitResult.Type.MISS) return;

        long now = System.currentTimeMillis();
        if (now - lastAttack < 150L) return;
        lastAttack = now;
        ModNetwork.sendLeftAreaAttack();
    }
}
