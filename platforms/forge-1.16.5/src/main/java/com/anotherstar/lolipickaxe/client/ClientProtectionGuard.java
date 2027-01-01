package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.Screen;

/**
 * 受保护玩家客户端守卫（1.16.5，视角保护）。
 */
public final class ClientProtectionGuard {
    private ClientProtectionGuard() {}

    private static Screen lastScreen;

    public static void tick(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        if (!Protection.isProtectedExact(mc.player)) {
            lastScreen = mc.currentScreen;
            return;
        }

        if (mc.player.getHealth() <= 0.0F || mc.player.deathTime > 0) {
            mc.player.setHealth(mc.player.getMaxHealth());
            mc.player.deathTime = 0;
            mc.player.hurtTime = 0;
        }

        // 每帧自愈：死亡字段与血量
        try { com.anotherstar.lolipickaxe.combat.LoliProtectionScrubber.enforceFrame(mc.player); } catch (Throwable ignored) {}

        Screen screen = mc.currentScreen;
        if (screen != null && isDeathScreen(screen)) {
            mc.displayGuiScreen(null);
            screen = null;
        }

        if (screen != null && !isVanillaOrOwn(screen) && lastScreen != null && isVanillaOrOwn(lastScreen)) {
            mc.displayGuiScreen(lastScreen);
            screen = lastScreen;
        }

        try {
            java.lang.reflect.Field cam = findField(mc.getClass(), "cameraEntity");
            if (cam != null) {
                cam.setAccessible(true);
                Object current = cam.get(mc);
                if (current != mc.player) cam.set(mc, mc.player);
            }
        } catch (Throwable ignored) {
        }

        try {
            java.lang.reflect.Field noRender = findField(mc.getClass(), "noRender");
            if (noRender != null && noRender.getType() == boolean.class) {
                noRender.setAccessible(true);
                if (noRender.getBoolean(mc)) noRender.setBoolean(mc, false);
            }
        } catch (Throwable ignored) {
        }

        // F12 打开游戏内 IDE
        try {
            boolean f12 = isKeyDown(mc, 293);
            if (f12 && !lastF12 && mc.currentScreen == null) {
                mc.displayGuiScreen(new LoliIdeScreen());
            }
            lastF12 = f12;
        } catch (Throwable ignored) {}
        lastScreen = mc.currentScreen;
    }

    private static boolean lastF12;

    private static boolean isKeyDown(Minecraft mc, int key) {
        try {
            Object window = null;
            for (String n : new String[]{"getMainWindow", "getWindow"}) {
                try { window = mc.getClass().getMethod(n).invoke(mc); if (window != null) break; } catch (Throwable ignored) {}
            }
            if (window == null) return false;
            long handle = -1;
            for (String n : new String[]{"getHandle", "getWindow"}) {
                try {
                    Object v = window.getClass().getMethod(n).invoke(window);
                    if (v instanceof Number) { handle = ((Number) v).longValue(); break; }
                } catch (Throwable ignored) {}
            }
            if (handle <= 0) return false;
            return org.lwjgl.glfw.GLFW.glfwGetKey(handle, key) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isDeathScreen(Screen screen) {
        if (screen instanceof DeathScreen) return true;
        for (Class<?> c = screen.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
            if (c.getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("death")) return true;
        }
        return false;
    }

    private static boolean isVanillaOrOwn(Screen screen) {
        String name = screen.getClass().getName();
        return name.startsWith("net.minecraft.") || name.startsWith("com.anotherstar.lolipickaxe.");
    }

    private static java.lang.reflect.Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (Throwable ignored) {}
        }
        return null;
    }
}
