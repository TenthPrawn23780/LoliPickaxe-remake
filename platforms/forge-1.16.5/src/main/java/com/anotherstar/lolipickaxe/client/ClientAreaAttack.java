package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 氪金萝莉左键范围攻击：对空气/生物左键触发，挖掘方块时不触发。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT)
public final class ClientAreaAttack {

    private static long lastAttack;

    private ClientAreaAttack() {}

    @SubscribeEvent
    public static void onAttack(InputEvent.ClickInputEvent event) {
        if (!event.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.world == null) return;
        ItemStack stack = mc.player.getHeldItemMainhand();
        // 普通萝莉与氪金萝莉都在对空/生物左键时触发范围攻击（挖掘方块时不触发）。
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        // 左键范围攻击只在「没有瞄准方块、也没有瞄准生物」时触发：
        // 瞄准方块 = 挖掘；瞄准生物 = 普通近战，两者都交给原版逻辑。
        // 注意：没瞄到任何东西时 hitResult 仍可能是 BlockRayTraceResult(Type.MISS)，
        // 因此必须按 Type 判断，不能只判断 instanceof。
        RayTraceResult hit = mc.objectMouseOver;
        if (hit != null && hit.getType() != RayTraceResult.Type.MISS) {
            // 视线前方是非实体生物（不继承 Entity 的模组生物）时，按范围攻击处理。
            try {
                net.minecraft.util.math.vector.Vector3d eye = mc.player.getEyePosition(1.0F);
                net.minecraft.util.math.vector.Vector3d look = mc.player.getLook(1.0F).normalize();
                if (!com.anotherstar.lolipickaxe.combat.LoliNonEntity.aimed(mc.world,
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
