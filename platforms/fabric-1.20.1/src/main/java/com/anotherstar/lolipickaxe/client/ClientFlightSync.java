package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.event.LegacyLivingEvents;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * 飞行状态以客户端为准：
 * - 只有“玩家双击空格”会改变期望飞行状态，其余变化（服务端/Boss 改包）都会被覆盖回来；
 * - 客户端把期望状态实时上报，服务端只按该状态设置，因此玩家可以正常双击停下飞行。
 */
public final class ClientFlightSync {

    private static boolean wasHolding;
    private static boolean desiredFlying;
    private static boolean jumpWasDown;
    private static long lastJumpPress;
    private static boolean lastSentFlying;

    private ClientFlightSync() {}

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            wasHolding = false;
            return;
        }
        boolean hasFly = LoliConfig.flyEnabled && hasFlightUpgrade(mc.player);
        if (!hasFly) {
            wasHolding = false;
            return;
        }

        var abilities = mc.player.getAbilities();
        if (!wasHolding) {
            wasHolding = true;
            desiredFlying = abilities.flying;
        }

        // 双击空格 = 玩家主动切换飞行；其它 flying 变化一律视为外部修改并还原。
        boolean jumpDown = mc.options.keyJump.isDown();
        if (jumpDown && !jumpWasDown) {
            long now = System.currentTimeMillis();
            if (now - lastJumpPress < 250L) desiredFlying = !desiredFlying;
            lastJumpPress = now;
        }
        jumpWasDown = jumpDown;

        abilities.mayfly = true;
        abilities.flying = desiredFlying;
        // 不需要每 tick 发包：状态变化时立刻发，否则每 20 tick 补一次，避免持续占用网络/服务端。
        if (desiredFlying != lastSentFlying || (mc.player.tickCount % 20) == 0) {
            lastSentFlying = desiredFlying;
            ModNetwork.sendFlightSync(desiredFlying);
        }
    }

    private static boolean hasFlightUpgrade(net.minecraft.world.entity.player.Player player) {
        for (ItemStack bag : LegacyLivingEvents.findPickaxes(player)) {
            if (LoliPickaxeLevels.get(bag, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }
}
