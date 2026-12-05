package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.block.StorageLinkBlockEntity;
import com.anotherstar.lolipickaxe.menu.StorageLinkMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * 六面 I/O 配置：仿通用机械的侧配置面板。
 * 左键切换模式（无 → 输入 → 输出），右键切换资源类型（物品 → 液体 → 气体 → 能量）。
 */
public class StorageLinkScreen extends AbstractContainerScreen<StorageLinkMenu> {

    private static final String[] FACES = {"下", "上", "北", "南", "西", "东"};
    private static final String[] TYPES = {"物品", "液体", "气体", "能量"};
    private static final int[] MODE_COLORS = {0xFF555555, 0xFF2E7D32, 0xFF1565C0};
    private static final int[] TYPE_COLORS = {0xFFE0A040, 0xFF40A0E0, 0xFFA040E0, 0xFFE04040};

    /** 每个面的卡片位置（相对 GUI 左上角），仿通用机械围绕中心排列。 */
    private static final int[][] CARD = {
            {64, 92}, {64, 20}, {8, 56}, {120, 56}, {8, 92}, {120, 92}
    };

    public StorageLinkScreen(StorageLinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 190;
        this.imageHeight = 150;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // 面板
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF0202020);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + 18, 0xFF3A3A3A);
        // 中心方块示意
        int cx = leftPos + 74;
        int cy = topPos + 56;
        graphics.fill(cx, cy, cx + 42, cy + 30, 0xFF2C2C2C);
        graphics.fill(cx + 2, cy + 2, cx + 40, cy + 28, 0xFF4A4A4A);
        graphics.drawCenteredString(this.font, menu.bound() ? "已连接" : "未连接",
                cx + 21, cy + 11, menu.bound() ? 0xFF66DD66 : 0xFFDD6666);

        for (int i = 0; i < 6; i++) {
            int x = leftPos + CARD[i][0];
            int y = topPos + CARD[i][1];
            int mode = menu.face(i);
            int type = menu.type(i);
            graphics.fill(x, y, x + 52, y + 26, 0xFF2A2A2A);
            graphics.fill(x, y, x + 3, y + 26, MODE_COLORS[mode]);
            graphics.fill(x + 3, y, x + 52, y + 2, TYPE_COLORS[type]);
            graphics.drawString(this.font, FACES[i] + " " + TYPES[type], x + 6, y + 5, 0xFFE0E0E0, false);
            graphics.drawString(this.font, modeName(mode), x + 6, y + 15,
                    mode == 0 ? 0xFF999999 : (mode == 1 ? 0xFF7CD67C : 0xFF7CB8F0), false);
        }
    }

    private static String modeName(int mode) {
        return switch (mode) {
            case StorageLinkBlockEntity.FACE_INPUT -> "输入";
            case StorageLinkBlockEntity.FACE_OUTPUT -> "输出";
            default -> "无";
        };
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 8, 5, 0xFFFFFFFF, false);
        String info = menu.bound()
                ? "绑定: " + menu.ownerName() + (menu.loliName().isEmpty() ? "" : " / " + menu.loliName())
                : "手持带储物升级的萝莉右键方块绑定";
        graphics.drawString(this.font, info, 8, imageHeight - 14, 0xFFAAAAAA, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int rx = (int) (mouseX - leftPos);
        int ry = (int) (mouseY - topPos);
        for (int i = 0; i < 6; i++) {
            int x = CARD[i][0];
            int y = CARD[i][1];
            if (rx < x || rx > x + 52 || ry < y || ry > y + 26) continue;
            if (button == 0) {
                int next = (menu.face(i) + 1) % 3;
                menu.setFaceLocal(i, next);
                ModNetwork.sendLinkFace(menu.pos(), i, next, menu.type(i));
            } else if (button == 1) {
                int next = (menu.type(i) + 1) % 4;
                menu.setTypeLocal(i, next);
                ModNetwork.sendLinkFace(menu.pos(), i, menu.face(i), next);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
