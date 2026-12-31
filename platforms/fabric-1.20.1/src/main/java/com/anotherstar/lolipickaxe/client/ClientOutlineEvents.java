package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.UUID;

/**
 * “物体描边”：给准星指向的方块/液体绘制白色描边，方便直接挖掘。
 * 对应 Forge 的 client/ClientOutlineEvents（Fabric 用 WorldRenderEvents 适配）。
 */
public final class ClientOutlineEvents {

    private static UUID cachedPlayerId;
    private static ClientLevel cachedLevel;
    private static int cachedTick = Integer.MIN_VALUE;
    private static boolean cachedAllowed;

    private ClientOutlineEvents() {}

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ClientOutlineEvents::onRenderStage);
    }

    private static void onRenderStage(WorldRenderContext context) {
        if (!LoliConfig.objectOutline) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (!hasOutlinePickaxe(mc)) return;

        double reach = mc.gameMode == null ? 5.0D : Math.max(1.0D, mc.gameMode.getPickRange());
        float partialTick = context.tickDelta();
        Vec3 eye = mc.player.getEyePosition(partialTick);
        Vec3 look = mc.player.getViewVector(partialTick);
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

        PoseStack pose = context.matrixStack();
        Vec3 camera = context.camera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        LevelRenderer.renderVoxelShape(pose, lines, shape, pos.getX(), pos.getY(), pos.getZ(),
                1.0F, 1.0F, 1.0F, 1.0F, false);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    /** 有氪金萝莉，或者有挖掘等级 ≥ 3 的普通萝莉时才描边；按 tick 缓存避免每帧扫描背包。 */
    private static boolean hasOutlinePickaxe(Minecraft mc) {
        Player player = mc.player;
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
