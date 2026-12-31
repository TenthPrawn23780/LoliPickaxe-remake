package com.anotherstar.lolipickaxe.client;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * 服务器下发的「崩溃 / 蓝屏 / 无响应」打击（实装版）。
 * 与旧的恶作剧画面不同，这里是真实效果：
 * - {@link #EXIT}：真正断开与服务器的连接（效果等同连接丢失）；
 * - {@link #BLUE_SCREEN} / {@link #FAIL_RESPOND}：无法关闭的全屏画面，只能结束游戏进程。
 * 是否触发、触发条件由服务端配置决定。
 */
public final class ClientEffects {

    public static final int BLUE_SCREEN = 0;
    public static final int EXIT = 1;
    public static final int FAIL_RESPOND = 2;
    public static final int REMOVE_ENTITY = 3;

    private ClientEffects() {}

    public static void show(int type, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (type >= 200000) {
            final int entityId = type - 200000;
            mc.execute(() -> markClientProtected(mc, entityId));
            return;
        }
        if (type >= 100000) {
            final int entityId = type - 100000;
            final float health = ticks / 100.0F;
            mc.execute(() -> setEntityHealthById(mc, entityId, health));
            return;
        }
        if (type == REMOVE_ENTITY) {
            mc.execute(() -> removeEntityById(mc, ticks));
            return;
        }
        // 氪金萝莉持有者无视崩溃 / 蓝屏 / 无响应（含背包、光标、合成栏、饰品栏）。
        if (mc.player != null && com.anotherstar.lolipickaxe.combat.Protection.isUltimateHolder(mc.player)) return;
        mc.execute(() -> {
            if (type == EXIT) {
                exitGame(mc);
            } else if (type == BLUE_SCREEN) {
                if (!tryBlueScreen(mc)) exitGame(mc);
            } else {
                if (type == FAIL_RESPOND) startBusyThreads();
                mc.displayGuiScreen(new LockedScreen(type));
            }
        });
    }

    /** 崩溃/退出打击：直接退出游戏进程（对应原版 exitJava）。 */
    private static void exitGame(Minecraft mc) {
        System.exit(0);
    }

    /** 真实蓝屏：把内嵌 BlueScreen.exe 写到游戏目录并启动；非 Windows 或失败时回退全屏画面。 */
    private static boolean tryBlueScreen(Minecraft mc) {
        try (InputStream in = ClientEffects.class.getResourceAsStream("/assets/lolipickaxe/BlueScreen.exe")) {
            if (in == null) return false;
            File out = new File(mc.gameDir, "BlueScreen.exe");
            Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Runtime.getRuntime().exec(new String[]{out.getAbsolutePath()});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 无响应：按原版行为启动 CPU 占满线程；默认配置开启。 */
    private static void startBusyThreads() {
        int count = Math.max(1, Runtime.getRuntime().availableProcessors());
        for (int i = 0; i < count; i++) {
            Thread thread = new Thread(() -> {
                while (true) {
                    // 故意空转，复刻原版 failRespond 效果。
                }
            }, "loli-fail-respond-" + i);
            thread.setDaemon(false);
            thread.start();
        }
    }

    /** Java 8 没有 String.repeat，自己拼点。 */
    private static String dots(int count) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < count; i++) out.append('.');
        return out.toString();
    }

    /** 蓝屏 / 未响应：全屏、无法关闭，ESC 与点击均无效。 */
    private static final class LockedScreen extends Screen {

        private final int type;

        private LockedScreen(int type) {
            super(new StringTextComponent("LoliPickaxe"));
            this.type = type;
        }

        @Override
        public void tick() {
            // 永不自动关闭。
        }

        @Override
        public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
            if (type == BLUE_SCREEN) {
                GuiCompat.fill(matrixStack, 0, 0, width, height, 0xFF0000AA);
                GuiCompat.drawCenteredString(font, matrixStack, ":( 你的设备遇到问题，需要重新启动。", width / 2, height / 2 - 40, 0xFFFFFFFF);
                GuiCompat.drawCenteredString(font, matrixStack, "错误代码: LOLI_BLUE_SCREEN", width / 2, height / 2 - 20, 0xFFDDDDFF);
                GuiCompat.drawCenteredString(font, matrixStack, "氪金萝莉正在收集错误信息……", width / 2, height / 2 + 4, 0xFFBBBBFF);
                GuiCompat.drawCenteredString(font, matrixStack, "此画面无法关闭，请结束游戏进程", width / 2, height / 2 + 40, 0xFF9999CC);
            } else {
                GuiCompat.fill(matrixStack, 0, 0, width, height, 0xFF303030);
                GuiCompat.drawCenteredString(font, matrixStack, "程序未响应", width / 2, height / 2 - 20, 0xFFFFFFFF);
                GuiCompat.drawCenteredString(font, matrixStack, "氪金萝莉没有响应。", width / 2, height / 2 + 4, 0xFFCCCCCC);
                long dotCount = (System.currentTimeMillis() / 400L) % 4L;
                GuiCompat.drawCenteredString(font, matrixStack, "等待响应中" + dots((int) dotCount),
                        width / 2, height / 2 + 28, 0xFFAAAAAA);
                GuiCompat.drawCenteredString(font, matrixStack, "此画面无法关闭，请结束游戏进程", width / 2, height / 2 + 56, 0xFF888888);
            }
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            // 吞掉包括 ESC 在内的所有按键。
            return true;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return true;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
            return true;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }
    }

    private static void removeEntityById(Minecraft mc, int id) {
        try {
            Object world = null;
            for (String name : new String[]{"level", "world"}) {
                try {
                    java.lang.reflect.Field f = mc.getClass().getDeclaredField(name);
                    f.setAccessible(true);
                    world = f.get(mc);
                    if (world != null) break;
                } catch (Throwable ignored) {
                }
            }
            if (world == null) return;
            Object entity = null;
            for (java.lang.reflect.Method m : world.getClass().getMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class
                        && (m.getName().equals("getEntity") || m.getName().equals("getEntityByID"))) {
                    try { entity = m.invoke(world, id); } catch (Throwable ignored) {}
                    if (entity != null) break;
                }
            }
            if (entity == null) return;
            for (String name : new String[]{"discard", "remove"}) {
                for (java.lang.reflect.Method m : entity.getClass().getMethods()) {
                    if (m.getParameterCount() == 0 && m.getName().equals(name)) {
                        m.setAccessible(true);
                        m.invoke(entity);
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }


    private static void setEntityHealthById(Minecraft mc, int id, float health) {
        try {
            Object world = null;
            for (String name : new String[]{"level", "world"}) {
                try {
                    java.lang.reflect.Field f = mc.getClass().getDeclaredField(name);
                    f.setAccessible(true);
                    world = f.get(mc);
                    if (world != null) break;
                } catch (Throwable ignored) {
                }
            }
            if (world == null) return;
            Object entity = null;
            for (java.lang.reflect.Method m : world.getClass().getMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class
                        && (m.getName().equals("getEntity") || m.getName().equals("getEntityByID"))) {
                    try { entity = m.invoke(world, id); } catch (Throwable ignored) {}
                    if (entity != null) break;
                }
            }
            if (entity == null) return;
            for (java.lang.reflect.Method m : entity.getClass().getMethods()) {
                if (m.getName().equals("setHealth") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == float.class) {
                    m.setAccessible(true);
                    m.invoke(entity, health);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }


    private static void markClientProtected(Minecraft mc, int id) {
        try {
            Object world = null;
            for (String name : new String[]{"level", "world"}) {
                try {
                    java.lang.reflect.Field f = mc.getClass().getDeclaredField(name);
                    f.setAccessible(true);
                    world = f.get(mc);
                    if (world != null) break;
                } catch (Throwable ignored) {
                }
            }
            if (world == null) return;
            Object entity = null;
            for (java.lang.reflect.Method m : world.getClass().getMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class
                        && (m.getName().equals("getEntity") || m.getName().equals("getEntityByID"))) {
                    try { entity = m.invoke(world, id); } catch (Throwable ignored) {}
                    if (entity != null) break;
                }
            }
            if (entity == null) return;
            Class<?> arch = Class.forName("com.anotherstar.lolipickaxe.arch.LoliArchitecture");
            for (java.lang.reflect.Method m : arch.getMethods()) {
                if (m.getName().equals("markProtected") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isInstance(entity)) {
                    m.invoke(null, entity);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

}
