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
 * 对应 Forge 的 client/ClientFluidMining。
 */
public final class ClientFluidMining {

    private static long lastPress;

    private ClientFluidMining() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientFluidMining::onClientTick);
    }

    /** 由 MinecraftMixin 的 startAttack 注入调用（左键按下）。 */
    public static void onAttack() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        if (System.currentTimeMillis() - lastPress < 150L) return;
        if (tryMineFluid(mc)) lastPress = System.currentTimeMillis();
    }

    private static void onClientTick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || mc.gameMode == null) return;
        if (!mc.options.keyAttack.isDown()) return;
        if ((mc.player.tickCount & 3) != 0) return;
        tryMineFluid(mc);
    }

    private static boolean tryMineFluid(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return false;
        ItemStack held = mc.player.getMainHandItem();
        boolean canMine = held.getItem() instanceof LoliPickaxeItem
                || LoliPickaxeLevels.get(held, UpgradeType.DIAMOND) >= 3;
        if (!canMine) return false;

        double reach = Math.max(1.0D, mc.gameMode.getPickRange());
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
