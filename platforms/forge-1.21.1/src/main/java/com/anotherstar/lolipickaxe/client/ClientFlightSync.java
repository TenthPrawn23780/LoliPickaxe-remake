package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 飞行状态以客户端为准：
 * - 只有“玩家双击空格”会改变期望飞行状态，其余变化（服务端/Boss 改包）都会被覆盖回来；
 * - 客户端把期望状态实时上报，服务端只按该状态设置，因此玩家可以正常双击停下飞行。
 * 仅当持有氪金萝莉或普通萝莉且带飞行升级时生效。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT)
public final class ClientFlightSync {

    private static boolean wasHolding;
    private static boolean desiredFlying;
    private static boolean jumpWasDown;
    private static long lastJumpPress;

    private ClientFlightSync() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            com.anotherstar.lolipickaxe.api.Registries121.set(mc.level.registryAccess());
        }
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
        ModNetwork.sendFlightSync(desiredFlying);
    }

    /** 身上任意一把萝莉带飞行升级即视为拥有飞行。 */
    private static boolean hasFlightUpgrade(net.minecraft.world.entity.player.Player player) {
        for (ItemStack bag : HeldLoliEvents.findPickaxes(player)) {
            if (LoliPickaxeLevels.get(bag, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }
}
