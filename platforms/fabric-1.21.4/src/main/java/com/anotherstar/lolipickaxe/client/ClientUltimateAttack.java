package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 完全体左键：主手氪金萝莉 + 光标指向的实体。
 * 外部模组可能让实体不可被准星选中（没有碰撞箱/不可拾取），
 * 因此命中失败时按「视线夹角最小」在客户端挑一个目标，仍只打一个。
 *
 * <p>Fabric 无 InputEvent.MouseButton，用每 tick 检测攻击键的「按下沿」触发一次。</p>
 */
public final class ClientUltimateAttack {

    /** 视线夹角容差：约 10 度，只覆盖「光标基本压在目标身上」的情况。 */
    private static final double MAX_COS = Math.cos(Math.toRadians(10.0D));
    private static final double MAX_DISTANCE_SQR = 64.0D * 64.0D;

    private static boolean wasAttackDown;

    private ClientUltimateAttack() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientUltimateAttack::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) {
            wasAttackDown = false;
            return;
        }
        boolean down = mc.options.keyAttack.isDown();
        boolean justPressed = down && !wasAttackDown;
        wasAttackDown = down;
        if (!justPressed) return;
        // 只认主手氪金萝莉；背包/饰品/光标里的不触发。
        if (!(mc.player.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
        Entity target = aimTarget(mc);
        // 没有实体目标时也发包：服务端会对视线上的非实体生物（不继承 Entity 的模组生物）做清除。
        ModNetwork.sendUltimateAttack(target == null ? -1 : target.getId());
    }

    private static Entity aimTarget(Minecraft mc) {
        // 正常准星命中优先。
        if (mc.hitResult instanceof EntityHitResult hit) {
            Entity entity = hit.getEntity();
            if (entity != null && entity != mc.player && entity.isAlive()) return entity;
        }
        Vec3 eye = mc.player.getEyePosition(1.0F);
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        Entity best = null;
        double bestCos = -1.0D;
        double bestDist = Double.MAX_VALUE;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || entity == mc.player) continue;
            if (!living.isAlive()) continue;
            Vec3 center = living.getBoundingBox().getCenter();
            double distSqr = eye.distanceToSqr(center);
            if (distSqr > MAX_DISTANCE_SQR || distSqr <= 0.0D) continue;
            double cos = look.dot(center.subtract(eye).normalize());
            if (cos < MAX_COS) continue;
            // 夹角更小优先；夹角几乎相同时取更近的。
            if (cos > bestCos + 1.0E-4D || (cos > bestCos - 1.0E-4D && distSqr < bestDist)) {
                bestCos = cos;
                bestDist = distSqr;
                best = living;
            }
        }
        return best;
    }
}
