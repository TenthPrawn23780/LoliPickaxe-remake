package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 左键液体：原版准星不把液体当方块，这里补一次液体射线检测。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientFluidMining {

    private ClientFluidMining() {}

    /** 左键按下时先拦截：液体优先于攻击代码。 */
    @SubscribeEvent
    public static void onMousePress(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != 0 || event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.gameMode == null) return;
        if (tryMineFluid(mc)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.gameMode == null) return;
        if (!mc.options.keyAttack.isDown()) return;
        if ((mc.player.tickCount & 3) != 0) return;
        tryMineFluid(mc);
    }

    private static boolean tryMineFluid(Minecraft mc) {
        ItemStack held = mc.player.getMainHandItem();
        boolean canMine = held.getItem() instanceof LoliPickaxeItem
                || LoliPickaxeLevels.get(held, UpgradeType.DIAMOND) >= 3;
        if (!canMine) return false;

        double reach = Math.max(1.0D, mc.gameMode.getPickRange());
        Vec3 eye = mc.player.getEyePosition();
        Vec3 end = eye.add(mc.player.getViewVector(1.0F).scale(reach));
        BlockHitResult hit = mc.level.clip(new ClipContext(eye, end,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, mc.player));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = hit.getBlockPos();
        if (!mc.level.getBlockState(pos).liquid()) return false;
        ModNetwork.sendMineFluid(pos);
        return true;
    }
}
