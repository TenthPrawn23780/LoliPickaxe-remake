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
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            // 视线前方是非实体生物（不继承 Entity 的模组生物）时，按范围攻击处理。
            try {
                net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition(1.0F);
                net.minecraft.world.phys.Vec3 look = mc.player.getViewVector(1.0F).normalize();
                if (!com.anotherstar.lolipickaxe.combat.LoliNonEntity.aimed(mc.level,
                        eye.x, eye.y, eye.z, look.x, look.y, look.z,
                        Math.max(64.0D, com.anotherstar.lolipickaxe.config.LoliConfig.killRange))) {
                    return;
                }
            } catch (Throwable ignored) {
                return;
            }
        }

        long now = System.currentTimeMillis();
        if (now - lastAttack < 150L) return;
        lastAttack = now;
        ModNetwork.sendLeftAreaAttack();
    }
}
