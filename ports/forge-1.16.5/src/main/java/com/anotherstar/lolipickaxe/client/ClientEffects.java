package com.anotherstar.lolipickaxe.client;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;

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
            boolean holder = mc.player.getHeldItemMainhand().getItem()
                    instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            if (!holder) {
                holder = mc.player.getHeldItemOffhand().getItem()
                        instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            }
            for (int i = 0; !holder && i < mc.player.inventory.getSizeInventory(); i++) {
                holder = mc.player.inventory.getStackInSlot(i).getItem()
                        instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            }
            if (holder) return;
        }
        mc.execute(() -> {
            if (type == EXIT) {
                disconnect(mc);
            } else {
                mc.displayGuiScreen(new LockedScreen(type));
            }
        });
    }

    /** 崩溃/退出打击：真正断开与服务器的连接。 */
    private static void disconnect(Minecraft mc) {
        if (mc.getConnection() != null) {
            mc.getConnection().getNetworkManager().closeChannel(new StringTextComponent("连接已丢失"));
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
}
