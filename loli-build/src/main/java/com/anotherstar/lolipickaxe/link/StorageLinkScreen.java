package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * 仿 Mekanism 量子传送装置的机器面板：
 * 左侧标签栏、中央六面立方体、底部玩家背包。
 * 左键切模式（无 → 输入 → 输出），右键切资源（物品 → 液体 → 气体 → 能量）。
 */
public class StorageLinkScreen extends AbstractContainerScreen<StorageLinkMenu> {

    private static final String[] FACE_NAMES = {"上", "下", "北", "南", "西", "东"};
    private static final String[] TYPES = {"物品", "液体", "气体", "能量"};
    private static final int[] MODE_COLORS = {0xFF777777, 0xFF2E7D32, 0xFF1565C0};
    private static final int[] TYPE_COLORS = {0xFFE0A040, 0xFF40A0E0, 0xFFA040E0, 0xFFE04040};

    /** 与 FACE_NAMES 对应的按钮位置（GUI 内坐标）。 */
    private static final int[][] BUTTONS = {
            {81, 18}, {81, 56}, {56, 34}, {108, 34}, {54, 52}, {112, 52}
    };

    private int tab = 0;

    public StorageLinkScreen(StorageLinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = 74;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        // Mekanism 风格灰色机器面板 + 斜面边框
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        graphics.fill(x, y, x + imageWidth, y + 1, 0xFFFFFFFF);
        graphics.fill(x, y, x + 1, y + imageHeight, 0xFFFFFFFF);
        graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, 0xFF555555);
        graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, 0xFF555555);
        graphics.fill(x + 3, y + 3, x + imageWidth - 3, y + 16, 0xFFB0B0B0);

        // 左侧标签
        drawTab(graphics, x + 3, y + 20, "侧", tab == 0);
        drawTab(graphics, x + 3, y + 42, "绑", tab == 1);

        // 玩家背包格子底
        for (Slot slot : menu.slots) {
            if (slot.y >= 80) {
                int sx = x + slot.x - 1;
                int sy = y + slot.y - 1;
                graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF8B8B8B);
                graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF373737);
            }
        }

        if (tab == 0) {
            drawSideConfig(graphics);
        } else {
            drawBinding(graphics);
        }
    }

    private void drawTab(GuiGraphics graphics, int x, int y, String label, boolean selected) {
        graphics.fill(x, y, x + 18, y + 20, selected ? 0xFFE8E8E8 : 0xFF9A9A9A);
        graphics.fill(x, y, x + 18, y + 1, selected ? 0xFFFFFFFF : 0xFF6A6A6A);
        graphics.fill(x, y, x + 1, y + 20, selected ? 0xFFFFFFFF : 0xFF6A6A6A);
        graphics.drawCenteredString(this.font, label, x + 9, y + 6, selected ? 0xFF1A1A1A : 0xFF3A3A3A);
    }

    /** 中央立方体 + 六面按钮。 */
    private void drawSideConfig(GuiGraphics graphics) {
        int cx = leftPos + 88;
        int cy = topPos + 38;

        // 立方体三个面
        graphics.fill(cx - 14, cy - 10, cx + 14, cy + 10, 0xFF7A8794); // 粗略主体
        graphics.fill(cx - 14, cy - 10, cx + 2, cy - 2, 0xFF9AA7B4);
        graphics.fill(cx - 14, cy - 2, cx + 2, cy + 10, 0xFF6B7885);
        graphics.fill(cx + 2, cy - 10, cx + 14, cy + 10, 0xFF5C6976);
        graphics.drawCenteredString(this.font, menu.bound() ? "已连接" : "未连接",
                cx, cy - 2, menu.bound() ? 0xFF1B5E20 : 0xFF7F0000);

        for (int i = 0; i < 6; i++) {
            int bx = leftPos + BUTTONS[i][0];
            int by = topPos + BUTTONS[i][1];
            int mode = menu.face(i);
            int type = menu.type(i);
            graphics.fill(bx, by, bx + 16, by + 16, 0xFF6E6E6E);
            graphics.fill(bx + 1, by + 1, bx + 15, by + 15, 0xFF3C3C3C);
            graphics.fill(bx + 1, by + 1, bx + 15, by + 3, TYPE_COLORS[type]);
            graphics.fill(bx + 1, by + 3, bx + 3, by + 15, MODE_COLORS[mode]);
            graphics.drawCenteredString(this.font, FACE_NAMES[i], bx + 8, by + 5, 0xFFF0F0F0);
        }
    }

    /** 绑定标签：显示状态和说明。 */
    private void drawBinding(GuiGraphics graphics) {
        int x = leftPos + 26;
        int y = topPos + 24;
        boolean bound = menu.bound();
        graphics.fill(x, y, x + 144, y + 4, bound ? 0xFF2E7D32 : 0xFFB71C1C);
        graphics.drawString(this.font, bound ? "已绑定储物室" : "尚未绑定", x, y + 8,
                bound ? 0xFF1B5E20 : 0xFF7F0000, false);
        if (bound) {
            graphics.drawString(this.font, "玩家：" + menu.ownerName(), x, y + 22, 0xFF1A1A1A, false);
            graphics.drawString(this.font, "萝莉：" + menu.loliName(), x, y + 34, 0xFF1A1A1A, false);
        } else {
            graphics.drawString(this.font, "手持带储物升级的萝莉", x, y + 22, 0xFF3A3A3A, false);
            graphics.drawString(this.font, "右键方块即可绑定", x, y + 34, 0xFF3A3A3A, false);
        }
        graphics.drawString(this.font, "空手右键打开本界面", x, y + 50, 0xFF555555, false);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 8, 6, 0xFF1A1A1A, false);
        graphics.drawString(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        menu.refresh();
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderFaceTooltip(graphics, mouseX, mouseY);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderFaceTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (tab != 0) return;
        int rx = mouseX - leftPos;
        int ry = mouseY - topPos;
        for (int i = 0; i < 6; i++) {
            int bx = BUTTONS[i][0];
            int by = BUTTONS[i][1];
            if (rx < bx || rx > bx + 16 || ry < by || ry > by + 16) continue;
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.literal(FACE_NAMES[i] + " 面").withStyle(ChatFormatting.WHITE),
                    Component.literal("模式：" + modeName(menu.face(i))).withStyle(ChatFormatting.GRAY),
                    Component.literal("类型：" + TYPES[menu.type(i)]).withStyle(ChatFormatting.GRAY),
                    Component.literal("左键模式 / 右键类型").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int rx = (int) (mouseX - leftPos);
        int ry = (int) (mouseY - topPos);

        if (rx >= 3 && rx <= 21) {
            if (ry >= 20 && ry <= 40) { tab = 0; return true; }
            if (ry >= 42 && ry <= 62) { tab = 1; return true; }
        }

        if (tab == 0) {
            for (int i = 0; i < 6; i++) {
                int bx = BUTTONS[i][0];
                int by = BUTTONS[i][1];
                if (rx < bx || rx > bx + 16 || ry < by || ry > by + 16) continue;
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
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
