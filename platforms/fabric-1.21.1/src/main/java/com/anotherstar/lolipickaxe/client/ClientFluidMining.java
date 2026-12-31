package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 左键液体：原版准星不把液体当方块，这里补一次液体射线检测。
 *
 * <p>1.20.1 用 {@code InputEvent.MouseButton.Pre} 与客户端 tick 事件；
 * Fabric 侧由 {@code MinecraftMixin#startAttack}（按下左键）与客户端 tick 调用，
 * 判定逻辑与 1.20.1 完全一致。</p>
 */
public final class ClientFluidMining {

    private ClientFluidMining() {}

    /** 左键按下时先拦截：液体优先于攻击代码。 */
    public static boolean onMousePress() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.gameMode == null) return false;
        return tryMineFluid(mc);
    }

    public static void onClientTick() {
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

        double reach = Math.max(1.0D, mc.player.blockInteractionRange());
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0F);
        // 沿视线小步采样：原版 clip 会把水/岩浆当作无碰撞方块，容易直接 MISS。
        for (double d = 0.0D; d <= reach; d += 0.2D) {
            BlockPos pos = BlockPos.containing(eye.add(look.scale(d)));
            if (mc.level.getFluidState(pos).isEmpty()) continue;
            ModNetwork.sendMineFluid(pos);
            return true;
        }
        return false;
    }
}
