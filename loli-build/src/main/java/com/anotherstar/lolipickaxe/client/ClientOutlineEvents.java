package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** “物体描边”：给准星指向的方块/液体绘制白色描边，方便直接挖掘。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientOutlineEvents {

    /** 只描准星实际能够到的距离；不再固定 128 格。 */

    private ClientOutlineEvents() {}

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (!LoliConfig.objectOutline) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean allowed = false;
        for (var stack : com.anotherstar.lolipickaxe.event.HeldLoliEvents.findUsablePickaxes(mc.player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                    || com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                            stack, com.anotherstar.lolipickaxe.item.UpgradeType.DIAMOND) >= 3) {
                allowed = true;
                break;
            }
        }
        if (!allowed) return;

        double reach = mc.gameMode == null ? 5.0D : Math.max(1.0D, mc.gameMode.getPickRange());
        Vec3 eye = mc.player.getEyePosition(event.getPartialTick());
        Vec3 look = mc.player.getViewVector(event.getPartialTick());
        Vec3 end = eye.add(look.scale(reach));
        HitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(
                eye, end, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY, mc.player));
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() == HitResult.Type.MISS) return;

        BlockPos pos = blockHit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        VoxelShape shape = state.getShape(mc.level, pos);
        if (shape.isEmpty()) shape = state.getFluidState().getShape(mc.level, pos);
        if (shape.isEmpty()) return;

        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        LevelRenderer.renderVoxelShape(pose, lines, shape, pos.getX(), pos.getY(), pos.getZ(),
                1.0F, 1.0F, 1.0F, 1.0F, false);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }
}
