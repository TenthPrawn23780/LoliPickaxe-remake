package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * 完全体左键：主手氪金萝莉 + 光标指向的实体。
 * 外部模组可能让实体不可被准星选中（没有碰撞箱/不可拾取），
 * 因此命中失败时按“视线夹角最小”在客户端挑一个目标，仍只打一个。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientUltimateAttack {

    /** 视线夹角容差：约 10 度，只覆盖“光标基本压在目标身上”的情况。 */
    private static final double MAX_COS = Math.cos(Math.toRadians(10.0D));
    private static final double MAX_DISTANCE_SQR = 64.0D * 64.0D;

    private ClientUltimateAttack() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onMouse(InputEvent.ClickInputEvent event) {
        if (!event.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        // 只认主手氪金萝莉；背包/饰品/光标里的不触发。
        if (!(mc.player.getHeldItemMainhand().getItem() instanceof LoliPickaxeItem)) return;
        Entity target = aimTarget(mc);
        // 没有实体目标时也发包：服务端会对视线上的非实体生物（不继承 Entity 的模组生物）做清除。
        ModNetwork.sendUltimateAttack(target == null ? -1 : target.getEntityId());
    }

    private static Entity aimTarget(Minecraft mc) {
        // 正常准星命中优先。
        if (mc.objectMouseOver instanceof EntityRayTraceResult) { EntityRayTraceResult hit = (EntityRayTraceResult) mc.objectMouseOver;
            Entity entity = hit.getEntity();
            if (entity != null && entity != mc.player && entity.isAlive()) return entity;
        }
        Vector3d eye = mc.player.getEyePosition(1.0F);
        Vector3d look = mc.player.getLook(1.0F).normalize();
        Entity best = null;
        double bestCos = -1.0D;
        double bestDist = Double.MAX_VALUE;
        for (Entity entity : mc.world.getAllEntities()) {
            if (!(entity instanceof LivingEntity)) continue;
            LivingEntity living = (LivingEntity) entity;
            if (entity == mc.player) continue;
            if (!living.isAlive()) continue;
            Vector3d center = living.getBoundingBox().getCenter();
            double distSqr = eye.squareDistanceTo(center);
            if (distSqr > MAX_DISTANCE_SQR || distSqr <= 0.0D) continue;
            double cos = look.dotProduct(center.subtract(eye).normalize());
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
