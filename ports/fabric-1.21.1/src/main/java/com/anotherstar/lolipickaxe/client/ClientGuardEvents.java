package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 氪金萝莉持有者：客户端禁止死亡界面和死亡动画。
 *
 * <p>1.20.1 用 {@code ScreenEvent.Opening} 与 {@code RenderLivingEvent.Pre}；
 * Fabric 侧由 {@code MinecraftMixin#setScreen}（取消死亡界面）与客户端 tick
 * （清零 deathTime）调用，行为与 1.20.1 一致。</p>
 */
public final class ClientGuardEvents {

    private ClientGuardEvents() {}

    public static boolean isHolder(Player player) {
        if (player == null) return false;
        if (player.getMainHandItem().getItem() instanceof LoliPickaxeItem) return true;
        if (player.getOffhandItem().getItem() instanceof LoliPickaxeItem) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof LoliPickaxeItem) return true;
        }
        for (ItemStack stack : CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }

    /** 打开界面时拦截死亡界面。 */
    public static boolean shouldBlockScreen(Screen screen) {
        return screen instanceof DeathScreen && isHolder(Minecraft.getInstance().player);
    }

    /** 死亡动画由 deathTime 驱动；持有者在客户端也不进入倒地姿态。 */
    public static void onRenderLiving(Player player) {
        if (!isHolder(player)) return;
        player.deathTime = 0;
    }

    /** 客户端每 tick 对世界里所有持有者清零 deathTime（等价 1.20.1 的渲染事件钩子）。 */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (Player player : mc.level.players()) onRenderLiving(player);
    }
}
