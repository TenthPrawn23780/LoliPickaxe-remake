package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientWorld;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/** “物体描边”：给准星指向的方块/液体绘制白色描边，方便直接挖掘。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientOutlineEvents {

    /** 只描准星实际能够到的距离；不再固定 128 格。 */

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
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (!LoliConfig.objectOutline) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (!hasOutlinePickaxe(mc)) return;

        double reach = mc.gameMode == null ? 5.0D : Math.max(1.0D, mc.gameMode.getPickRange());
        Vector3d eye = mc.player.getEyePosition(event.getPartialTick());
        Vector3d look = mc.player.getViewVector(event.getPartialTick());
        Vector3d end = eye.add(look.scale(reach));
        RayTraceResult hit = mc.level.clip(new net.minecraft.util.math.RayTraceContext(
                eye, end, net.minecraft.util.math.RayTraceContext.Block.OUTLINE,
                net.minecraft.util.math.RayTraceContext.Fluid.SOURCE_ONLY, mc.player));
        if (!(hit instanceof BlockRayTraceResult)) return;
        BlockRayTraceResult blockHit = (BlockRayTraceResult) hit;
        if (hit.getType() == RayTraceResult.Type.MISS) return;

        BlockPos pos = blockHit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        VoxelShape shape = state.getShape(mc.level, pos);
        if (shape.isEmpty()) shape = state.getFluidState().getShape(mc.level, pos);
        if (shape.isEmpty()) return;

        PoseStack pose = event.getPoseStack();
        Vector3d camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        LevelRenderer.renderVoxelShape(pose, lines, shape, pos.getX(), pos.getY(), pos.getZ(),
                1.0F, 1.0F, 1.0F, 1.0F, false);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    /**
     * 有氪金萝莉，或者有挖掘等级 ≥ 3 的普通萝莉时才描边。
     * 结果按（玩家 + 世界 + tickCount）缓存，同一 tick 内的多帧直接命中缓存。
     */
    private static boolean hasOutlinePickaxe(Minecraft mc) {
        PlayerEntity player = mc.player;
        if (player == null) return false;
        if (player.getUUID().equals(cachedPlayerId) && mc.level == cachedLevel && player.tickCount == cachedTick) {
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
        cachedPlayerId = player.getUUID();
        cachedLevel = mc.level;
        cachedTick = player.tickCount;
        cachedAllowed = allowed;
        return allowed;
    }
}
