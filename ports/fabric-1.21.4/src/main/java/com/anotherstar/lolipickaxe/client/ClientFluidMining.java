package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 左键液体：原版准星不把液体当方块，这里补一次液体射线检测。
 *
 * <p>Fabric 没有 Forge 的 InputEvent.MouseButton，改用每 tick 检测「攻击键是否按住」，
 * 每 4 tick 采样一次（与原 Forge 版 tick 分支一致），并保留单击时的即时检测。</p>
 */
public final class ClientFluidMining {

    /** 上一 tick 攻击键是否按下，用于识别「刚按下」的瞬间。 */
    private static boolean wasAttackDown;

    private ClientFluidMining() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientFluidMining::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || mc.gameMode == null) {
            wasAttackDown = false;
            return;
        }
        boolean down = mc.options.keyAttack.isDown();
        boolean justPressed = down && !wasAttackDown;
        wasAttackDown = down;
        if (!down) return;
        // 刚按下立即检测一次（液体优先于攻击），之后每 4 tick 采样。
        if (justPressed || (mc.player.tickCount & 3) == 0) tryMineFluid(mc);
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
