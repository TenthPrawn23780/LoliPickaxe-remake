package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * 六面 I/O 配置：仿通用机械的机器面板。
 * 左键切换模式（无 → 输入 → 输出），右键切换资源类型（物品 → 液体 → 气体 → 能量）。
 */
public class StorageLinkScreen extends AbstractContainerScreen<StorageLinkMenu> {

    private static final String[] FACES = {"下", "上", "北", "南", "西", "东"};
    private static final String[] TYPES = {"物品", "液体", "气体", "能量"};
    private static final int[] MODE_COLORS = {0xFF4A4A4A, 0xFF2E7D32, 0xFF1565C0};
    private static final int[] TYPE_COLORS = {0xFFE0A040, 0xFF40A0E0, 0xFFA040E0, 0xFFE04040};

    private static final int CARD_W = 62;
    private static final int CARD_H = 34;
    private static final int[][] CARD_POS = {
            {8, 42}, {78, 42}, {148, 42},
            {8, 84}, {78, 84}, {148, 84}
    };

    public StorageLinkScreen(StorageLinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 218;
        this.imageHeight = 176;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        // 外壳 + 标题栏
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xF0181C20);
        graphics.fill(x, y, x + imageWidth, y + 22, 0xFF2B3742);
        graphics.fill(x + 1, y + 22, x + imageWidth - 1, y + 23, 0xFF0E1114);

        // 六面卡片
        for (int i = 0; i < 6; i++) {
            int cx = x + CARD_POS[i][0];
            int cy = y + CARD_POS[i][1];
            int mode = menu.face(i);
            int type = menu.type(i);
            graphics.fill(cx, cy, cx + CARD_W, cy + CARD_H, 0xFF23282D);
            graphics.fill(cx, cy, cx + CARD_W, cy + 1, TYPE_COLORS[type]);
            graphics.fill(cx, cy, cx + 1, cy + CARD_H, MODE_COLORS[mode]);
            graphics.drawString(this.font, FACES[i] + " · " + TYPES[type], cx + 5, cy + 5, 0xFFE6EDF3, false);
            graphics.drawString(this.font, modeName(mode), cx + 5, cy + 17,
                    mode == 0 ? 0xFF8B949E : (mode == 1 ? 0xFF7EE787 : 0xFF79C0FF), false);
            // 输出/输入箭头示意
            String arrow = mode == 1 ? "→" : (mode == 2 ? "←" : "·");
            graphics.drawString(this.font, arrow, cx + CARD_W - 12, cy + 12, 0xFFFFFFFF, false);
        }

        // 底部绑定状态条
        int barY = y + imageHeight - 30;
        graphics.fill(x + 1, barY, x + imageWidth - 1, barY + 29, 0xFF161A1E);
        boolean bound = menu.bound();
        graphics.fill(x + 6, barY + 6, x + 10, barY + 22, bound ? 0xFF3FB950 : 0xFFDA3633);
        String status = bound ? "已连接" : "未连接";
        graphics.drawString(this.font, status, x + 14, barY + 6, bound ? 0xFF3FB950 : 0xFFDA3633, false);
        String detail = bound
                ? menu.ownerName() + (menu.loliName().isEmpty() ? "" : " / " + menu.loliName())
                : "手持带储物升级的萝莉右键绑定";
        graphics.drawString(this.font, detail, x + 14, barY + 17, 0xFF8B949E, false);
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
        graphics.drawString(this.font, this.title, 8, 7, 0xFFE6EDF3, false);
        graphics.drawString(this.font, "六面 I/O", imageWidth - 52, 7, 0xFF8B949E, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderCardTooltip(graphics, mouseX, mouseY);
    }

    private void renderCardTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int rx = mouseX - leftPos;
        int ry = mouseY - topPos;
        for (int i = 0; i < 6; i++) {
            int x = CARD_POS[i][0];
            int y = CARD_POS[i][1];
            if (rx < x || rx > x + CARD_W || ry < y || ry > y + CARD_H) continue;
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.literal(FACES[i] + " 面").withStyle(ChatFormatting.WHITE),
                    Component.literal("模式：" + modeName(menu.face(i))).withStyle(ChatFormatting.GRAY),
                    Component.literal("类型：" + TYPES[menu.type(i)]).withStyle(ChatFormatting.GRAY),
                    Component.literal("左键切换模式，右键切换类型").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int rx = (int) (mouseX - leftPos);
        int ry = (int) (mouseY - topPos);
        for (int i = 0; i < 6; i++) {
            int x = CARD_POS[i][0];
            int y = CARD_POS[i][1];
            if (rx < x || rx > x + CARD_W || ry < y || ry > y + CARD_H) continue;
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
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return true;
    }
}
