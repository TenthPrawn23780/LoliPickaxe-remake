package com.anotherstar.lolipickaxe.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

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

    private ClientEffects() {}

    public static void show(int type, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        // 氪金萝莉持有者无视崩溃 / 蓝屏 / 无响应。
        if (mc.player != null) {
            boolean holder = mc.player.getMainHandItem().getItem()
                    instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            if (!holder) {
                holder = mc.player.getOffhandItem().getItem()
                        instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            }
            for (int i = 0; !holder && i < mc.player.getInventory().getContainerSize(); i++) {
                holder = mc.player.getInventory().getItem(i).getItem()
                        instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            }
            if (holder) return;
        }
        mc.execute(() -> {
            if (type == EXIT) {
                disconnect(mc);
            } else {
                mc.setScreen(new LockedScreen(type));
            }
        });
    }

    /** 崩溃/退出打击：真正断开与服务器的连接。 */
    private static void disconnect(Minecraft mc) {
        if (mc.getConnection() != null) {
            mc.getConnection().getConnection().disconnect(Component.literal("连接已丢失"));
        }
    }

    /** 蓝屏 / 未响应：全屏、无法关闭，ESC 与点击均无效。 */
    private static final class LockedScreen extends Screen {

        private final int type;

        private LockedScreen(int type) {
            super(Component.literal("LoliPickaxe"));
            this.type = type;
        }

        @Override
        public void tick() {
            // 永不自动关闭。
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            if (type == BLUE_SCREEN) {
                graphics.fill(0, 0, width, height, 0xFF0000AA);
                graphics.drawCenteredString(font, ":( 你的设备遇到问题，需要重新启动。", width / 2, height / 2 - 40, 0xFFFFFFFF);
                graphics.drawCenteredString(font, "错误代码: LOLI_BLUE_SCREEN", width / 2, height / 2 - 20, 0xFFDDDDFF);
                graphics.drawCenteredString(font, "氪金萝莉正在收集错误信息……", width / 2, height / 2 + 4, 0xFFBBBBFF);
                graphics.drawCenteredString(font, "此画面无法关闭，请结束游戏进程", width / 2, height / 2 + 40, 0xFF9999CC);
            } else {
                graphics.fill(0, 0, width, height, 0xFF303030);
                graphics.drawCenteredString(font, "程序未响应", width / 2, height / 2 - 20, 0xFFFFFFFF);
                graphics.drawCenteredString(font, "氪金萝莉没有响应。", width / 2, height / 2 + 4, 0xFFCCCCCC);
                long dots = (System.currentTimeMillis() / 400L) % 4L;
                graphics.drawCenteredString(font, "等待响应中" + ".".repeat((int) dots),
                        width / 2, height / 2 + 28, 0xFFAAAAAA);
                graphics.drawCenteredString(font, "此画面无法关闭，请结束游戏进程", width / 2, height / 2 + 56, 0xFF888888);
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
        public boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double delta) {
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
}
