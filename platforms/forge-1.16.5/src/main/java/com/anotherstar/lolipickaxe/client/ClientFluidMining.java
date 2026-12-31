package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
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
    public static void onMousePress(InputEvent.ClickInputEvent event) {
        if (!event.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.world == null || mc.currentScreen != null || mc.playerController == null) return;
        if (tryMineFluid(mc)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.world == null || mc.currentScreen != null || mc.playerController == null) return;
        if (!mc.gameSettings.keyBindAttack.isKeyDown()) return;
        if ((mc.player.ticksExisted & 3) != 0) return;
        tryMineFluid(mc);
    }

    private static boolean tryMineFluid(Minecraft mc) {
        ItemStack held = mc.player.getHeldItemMainhand();
        boolean canMine = held.getItem() instanceof LoliPickaxeItem
                || LoliPickaxeLevels.get(held, UpgradeType.DIAMOND) >= 3;
        if (!canMine) return false;

        double reach = Math.max(1.0D, mc.playerController.getBlockReachDistance());
        Vector3d eye = mc.player.getEyePosition(1.0F);
        Vector3d look = mc.player.getLook(1.0F);
        // 沿视线小步采样：原版 clip 会把水/岩浆当作无碰撞方块，容易直接 MISS。
        for (double d = 0.0D; d <= reach; d += 0.2D) {
            BlockPos pos = new BlockPos(eye.add(look.scale(d)));
            if (mc.world.getFluidState(pos).isEmpty()) continue;
            ModNetwork.sendMineFluid(pos);
            return true;
        }
        return false;
    }
}
