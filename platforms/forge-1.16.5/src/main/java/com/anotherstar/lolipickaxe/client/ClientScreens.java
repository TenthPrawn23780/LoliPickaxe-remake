package com.anotherstar.lolipickaxe.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;

/**
 * 打开模组界面（1.16.5）。
 *
 * <p>触摸端一次点击会被重复上报：同一个按键在一小段时间内连续触发多次
 * {@code isPressed()}；物品的右键使用也会每隔 4 tick 再触发一次。
 * 直接调用 {@code displayGuiScreen} 就会出现「刚被返回 / 完成关掉，下一 tick 又被重新打开」，
 * 表现就是这两个按钮点了没反应。</p>
 *
 * <p>这里统一做两件事：已有界面时不覆盖；刚打开过的短时间内忽略后续触发。</p>
 */
public final class ClientScreens {

    /** 去抖窗口，覆盖触摸重复上报与右键的 4 tick 间隔。 */
    private static final long COOLDOWN_MS = 400L;

    private static long lastOpen;

    /** 打开界面；已有界面或刚刚打开过则忽略。 */
    public static void open(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.currentScreen != null) return;
        if (!allow()) return;
        mc.displayGuiScreen(screen);
    }

    /** 网络触发的打开（开容器）：只做去抖，不检查当前界面。 */
    public static boolean allow() {
        long now = System.currentTimeMillis();
        if (now - lastOpen < COOLDOWN_MS) return false;
        lastOpen = now;
        return true;
    }

    private ClientScreens() {}
}
