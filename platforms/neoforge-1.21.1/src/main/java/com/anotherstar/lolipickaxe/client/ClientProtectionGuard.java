package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * 受保护玩家客户端守卫。
 *
 * <p>只做两件事：</p>
 * <ol>
 *   <li>把客户端侧的死亡/假死状态（血量为 0、死亡计时）复位；</li>
 *   <li>只有在当前界面<strong>确实是死亡界面</strong>时才关闭它。</li>
 * </ol>
 *
 * <p>绝不关闭聊天栏、背包、配置界面等其它界面——之前无条件
 * {@code setScreen(null)} 会把刚打开的聊天栏立刻关掉。</p>
 */
public final class ClientProtectionGuard {
    private ClientProtectionGuard() {}

    public static void tick(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        if (!Protection.isProtectedExact(mc.player)) return;

        // ① 复位客户端侧的死亡状态（血量与死亡计时）。
        if (mc.player.getHealth() <= 0.0F || mc.player.deathTime > 0) {
            mc.player.setHealth(mc.player.getMaxHealth());
            mc.player.deathTime = 0;
        }

        // ② 只在当前界面确实是「死亡界面」时才关闭它。
        Screen screen = mc.screen;
        if (screen == null) return;
        if (!isDeathScreen(screen)) return;
        mc.setScreen(null);
    }

    /**
     * 判断界面是否是死亡界面。
     *
     * <p>沿继承链查找 {@link DeathScreen}，并检查类名中是否含 death，
     * 以覆盖运行期定义的死亡界面子类。只依据「是否是死亡界面」这一通用条件。</p>
     */
    private static boolean isDeathScreen(Screen screen) {
        if (screen instanceof DeathScreen) return true;
        for (Class<?> c = screen.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
            if (c.getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("death")) return true;
        }
        return false;
    }
}
