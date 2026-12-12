package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/**
 * “物体描边”：给准星指向的方块/液体绘制白色描边，方便直接挖掘。
 *
 * <p>1.16.5 的渲染事件是 {@link RenderWorldLastEvent}（1.20 是
 * {@code RenderLevelStageEvent}），矩阵是 {@link MatrixStack}，缓冲区是
 * {@link IRenderTypeBuffer}，线段层是 {@code RenderType.getLines()}。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientOutlineEvents {

    /**
     * “是否持有可描边的萝莉”每 tick 只重算一次。
     * 判定本身要遍历背包里的萝莉，不能放在每帧执行的渲染阶段里。
     */
    private static UUID cachedPlayerId;
    private static ClientWorld cachedLevel;
    private static int cachedTick = Integer.MIN_VALUE;
    private static boolean cachedAllowed;

    private ClientOutlineEvents() {}

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!LoliConfig.objectOutline) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.world == null || mc.player == null) return;
        if (!hasOutlinePickaxe(mc)) return;

        float partial = event.getPartialTicks();
        double reach = mc.playerController == null
                ? 5.0D : Math.max(1.0D, mc.playerController.getBlockReachDistance());
        Vector3d eye = mc.player.getEyePosition(partial);
        Vector3d look = mc.player.getLook(partial);
        Vector3d end = eye.add(look.scale(reach));
        RayTraceResult hit = mc.world.rayTraceBlocks(new RayTraceContext(
                eye, end, RayTraceContext.BlockMode.OUTLINE,
                RayTraceContext.FluidMode.SOURCE_ONLY, mc.player));
        if (!(hit instanceof BlockRayTraceResult)) return;
        BlockRayTraceResult blockHit = (BlockRayTraceResult) hit;
        if (hit.getType() == RayTraceResult.Type.MISS) return;

        BlockPos pos = blockHit.getPos();
        BlockState state = mc.world.getBlockState(pos);
        VoxelShape shape = state.getShape(mc.world, pos);
        if (shape.isEmpty()) shape = state.getFluidState().getShape(mc.world, pos);
        if (shape.isEmpty()) return;

        MatrixStack matrixStack = event.getMatrixStack();
        // 1.16.5 的 ActiveRenderInfo 直接暴露相机坐标字段；语义与源本 getCamera().getPosition() 一致。
        net.minecraft.client.renderer.ActiveRenderInfo info = mc.gameRenderer.getActiveRenderInfo();
        Vector3d camera = new Vector3d(info.posX, info.posY, info.posZ);
        IRenderTypeBuffer.Impl buffers = mc.getRenderTypeBuffers().getBufferSource();
        IVertexBuilder lines = buffers.getBuffer(RenderType.getLines());
        matrixStack.push();
        matrixStack.translate(-camera.x, -camera.y, -camera.z);
        drawBoxOutline(matrixStack, lines, shape.getBoundingBox().offset(pos).grow(0.002D));
        matrixStack.pop();
        buffers.finish(RenderType.getLines());
    }

    /** 用 12 条边把包围盒画成线框（1.16.5 没有现成的 VoxelShape 线框绘制入口）。 */
    private static void drawBoxOutline(MatrixStack matrixStack, IVertexBuilder buffer, AxisAlignedBB box) {
        float minX = (float) box.minX, minY = (float) box.minY, minZ = (float) box.minZ;
        float maxX = (float) box.maxX, maxY = (float) box.maxY, maxZ = (float) box.maxZ;
        float[][] edges = {
                {minX, minY, minZ, maxX, minY, minZ},
                {maxX, minY, minZ, maxX, minY, maxZ},
                {maxX, minY, maxZ, minX, minY, maxZ},
                {minX, minY, maxZ, minX, minY, minZ},
                {minX, maxY, minZ, maxX, maxY, minZ},
                {maxX, maxY, minZ, maxX, maxY, maxZ},
                {maxX, maxY, maxZ, minX, maxY, maxZ},
                {minX, maxY, maxZ, minX, maxY, minZ},
                {minX, minY, minZ, minX, maxY, minZ},
                {maxX, minY, minZ, maxX, maxY, minZ},
                {maxX, minY, maxZ, maxX, maxY, maxZ},
                {minX, minY, maxZ, minX, maxY, maxZ}
        };
        MatrixStack.Entry entry = matrixStack.getLast();
        for (float[] e : edges) {
            buffer.pos(entry.getMatrix(), e[0], e[1], e[2]).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
            buffer.pos(entry.getMatrix(), e[3], e[4], e[5]).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
        }
    }

    /**
     * 有氪金萝莉，或者有挖掘等级 ≥ 3 的普通萝莉时才描边。
     * 结果按（玩家 + 世界 + tickCount）缓存，同一 tick 内的多帧直接命中缓存。
     */
    private static boolean hasOutlinePickaxe(Minecraft mc) {
        PlayerEntity player = mc.player;
        if (player == null) return false;
        if (player.getUniqueID().equals(cachedPlayerId) && mc.world == cachedLevel
                && player.ticksExisted == cachedTick) {
            return cachedAllowed;
        }
        boolean allowed = false;
        List<ItemStack> pickaxes = HeldLoliEvents.findUsablePickaxes(player);
        for (ItemStack stack : pickaxes) {
            if (stack.getItem() instanceof LoliPickaxeItem
                    || LoliPickaxeLevels.get(stack, UpgradeType.DIAMOND) >= 3) {
                allowed = true;
                break;
            }
        }
        cachedPlayerId = player.getUniqueID();
        cachedLevel = mc.world;
        cachedTick = player.ticksExisted;
        cachedAllowed = allowed;
        return allowed;
    }
}
