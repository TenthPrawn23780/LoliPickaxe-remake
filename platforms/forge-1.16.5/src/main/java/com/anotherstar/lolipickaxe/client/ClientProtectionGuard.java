package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.Screen;

/**
 * 受保护玩家客户端守卫（1.16.5）。
 *
 * <p>只复位死亡状态，并且只在当前界面确实是死亡界面时才关闭它，
 * 绝不关闭聊天栏等其它界面。</p>
 */
public final class ClientProtectionGuard {
    private ClientProtectionGuard() {}

    public static void tick(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        if (!Protection.isProtectedExact(mc.player)) return;

        if (mc.player.getHealth() <= 0.0F || mc.player.deathTime > 0) {
            mc.player.setHealth(mc.player.getMaxHealth());
            mc.player.deathTime = 0;
        }

        Screen screen = mc.currentScreen;
        if (screen == null) return;
        if (!isDeathScreen(screen)) return;
        mc.displayGuiScreen(null);
    }

    private static boolean isDeathScreen(Screen screen) {
        if (screen instanceof DeathScreen) return true;
        for (Class<?> c = screen.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
            if (c.getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("death")) return true;
        }
        return false;
    }
}
