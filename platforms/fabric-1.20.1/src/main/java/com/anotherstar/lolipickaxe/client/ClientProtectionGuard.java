package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * 受保护玩家客户端守卫（视角保护）：
 * <ol>
 *   <li>复位客户端死亡/假死状态；</li>
 *   <li>只在当前界面确实是死亡界面时才关闭它（不关聊天栏/背包/配置）；</li>
 *   <li>阻止外部模组强制替换当前正常界面；</li>
 *   <li>镜头锁定到玩家、恢复渲染开关。</li>
 * </ol>
 */
public final class ClientProtectionGuard {
    private ClientProtectionGuard() {}

    private static Screen lastScreen;
    private static volatile long clientDeathScreenLog;

    public static void tick(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        if (!Protection.isProtectedExact(mc.player)) {
            lastScreen = mc.screen;
            return;
        }

        // ① 复位死亡/假死状态
        // 必须读原始血量：虚拟读层可能把被外部直接写入的异常血量掩盖成满血。
        float safeMax = mc.player.getMaxHealth();
        if (!Float.isFinite(safeMax) || safeMax < 1.0F) safeMax = 20.0F;
        float raw = com.anotherstar.lolipickaxe.combat.Execution.readHealthRaw(mc.player);
        // 四路终态修复：直接修复 DataItem + 同步数据 + 原版 setHealth + 死亡字段。
        com.anotherstar.lolipickaxe.combat.LoliHealthSink.enforce(mc.player);
        if (!Float.isFinite(raw) || raw <= 0.0F || mc.player.deathTime > 0) {
            boolean previous = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
            try {
                mc.player.setHealth(safeMax);
            } catch (Throwable ignored) {
            } finally {
                com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(previous);
            }
            try {
                com.anotherstar.lolipickaxe.combat.LoliSynchedData.setHealth(mc.player, safeMax);
            } catch (Throwable ignored) {
            }
            mc.player.deathTime = 0;
            mc.player.hurtTime = 0;
        }

        // 每帧自愈：死亡字段与血量
        try { com.anotherstar.lolipickaxe.combat.LoliDefensePipeline.frame(mc.player); } catch (Throwable ignored) {}

        // ② 死亡界面关闭
        Screen screen = mc.screen;
        if (screen != null && isDeathScreen(screen)) {
            long now = System.currentTimeMillis();
            if (now - clientDeathScreenLog > 5000L) {
                clientDeathScreenLog = now;
                try {
                    System.out.println("[LoliPickaxe] client death screen closed: raw="
                            + com.anotherstar.lolipickaxe.combat.Execution.readHealthRaw(mc.player)
                            + " deathTime=" + mc.player.deathTime
                            + " health=" + mc.player.getHealth()
                            + " screen=" + screen.getClass().getName());
                } catch (Throwable ignored) {
                }
            }
            // 关闭前先把本地玩家状态复位为存活，避免 Minecraft 每 tick 重建死亡界面（按钮前 20 tick 是灰的）。
            try {
                boolean previous = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
                try {
                    mc.player.setHealth(safeMax);
                } catch (Throwable ignored) {
                } finally {
                    com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(previous);
                }
                try {
                    com.anotherstar.lolipickaxe.combat.LoliSynchedData.setHealth(mc.player, safeMax);
                } catch (Throwable ignored) {
                }
                mc.player.deathTime = 0;
                mc.player.hurtTime = 0;
                try {
                    com.anotherstar.lolipickaxe.combat.Execution.clearRemoved(mc.player);
                } catch (Throwable ignored) {
                }
            } catch (Throwable ignored) {
            }
            mc.setScreen(null);
            screen = null;
        }

        // ③ 外部界面替换保护：新界面是非原版/非本模组，而上一个界面是正常界面 → 恢复上一个
        if (screen != null && !isVanillaOrOwn(screen) && lastScreen != null && isVanillaOrOwn(lastScreen)) {
            mc.setScreen(lastScreen);
            screen = lastScreen;
        }

        // ④ 镜头锁定到玩家
        try {
            java.lang.reflect.Field cam = findField(mc.getClass(), "cameraEntity", "f_91075_", "field_71451_h");
            if (cam != null) {
                cam.setAccessible(true);
                Object current = cam.get(mc);
                if (current != mc.player) cam.set(mc, mc.player);
            }
        } catch (Throwable ignored) {
        }

        // ⑤ 恢复渲染开关（防止外部把 noRender 打开导致黑屏）
        try {
            java.lang.reflect.Field noRender = findField(mc.getClass(), "noRender", "f_91079_", "field_71441_e");
            if (noRender != null && noRender.getType() == boolean.class) {
                noRender.setAccessible(true);
                if (noRender.getBoolean(mc)) noRender.setBoolean(mc, false);
            }
        } catch (Throwable ignored) {
        }

        lastScreen = mc.screen;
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

    private static java.lang.reflect.Field findField(Class<?> type, String... names) {
        for (String name : names) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                try { return c.getDeclaredField(name); } catch (Throwable ignored) {}
            }
        }
        return null;
    }
}
