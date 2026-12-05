package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** 仿 Mekanism 量子传送装置：公开/私有、绑定列表、频率输入、设定/删除、玩家物品栏。 */
public class StorageLinkScreen extends AbstractContainerScreen<StorageLinkMenu> {

    private static final String[] FACE_NAMES = {"上", "下", "北", "南", "西", "东"};
    private static final String[] TYPES = {"物品", "液体", "气体", "能量"};
    private static final int[] MODE_COLORS = {0xFF777777, 0xFF2E7D32, 0xFF1565C0};
    private static final int[] TYPE_COLORS = {0xFFE0A040, 0xFF40A0E0, 0xFFA040E0, 0xFFE04040};

    /** 六面按钮（侧配置视图）位置。 */
    private static final int[][] BUTTONS = {
            {78, 40}, {78, 96}, {54, 66}, {102, 66}, {54, 92}, {102, 92}
    };

    private boolean publicMode = true;
    private boolean sideView;
    private EditBox frequencyField;

    public StorageLinkScreen(StorageLinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 250;
        this.inventoryLabelY = 158;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        addRenderableWidget(Button.builder(Component.literal("公开"), b -> publicMode = true)
                .bounds(leftPos + 8, topPos + 18, 64, 18).build());
        addRenderableWidget(Button.builder(Component.literal("私有"), b -> publicMode = false)
                .bounds(leftPos + 76, topPos + 18, 64, 18).build());
        addRenderableWidget(Button.builder(Component.literal("配置"), b -> sideView = !sideView)
                .bounds(leftPos + 144, topPos + 18, 24, 18).build());

        frequencyField = new EditBox(this.font, leftPos + 8, topPos + 120, 160, 16,
                Component.literal("频率"));
        frequencyField.setMaxLength(32);
        frequencyField.setValue(menu.bound() ? menu.loliName() : "");
        addRenderableWidget(frequencyField);

        addRenderableWidget(Button.builder(Component.literal("设定"), b -> frequencyField.setValue(menu.loliName()))
                .bounds(leftPos + 8, topPos + 140, 78, 18).build());
        addRenderableWidget(Button.builder(Component.literal("删除"), b -> ModNetwork.sendUnbindLink(menu.pos()))
                .bounds(leftPos + 90, topPos + 140, 78, 18).build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        graphics.fill(x, y, x + imageWidth, y + 1, 0xFFFFFFFF);
        graphics.fill(x, y, x + 1, y + imageHeight, 0xFFFFFFFF);
        graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, 0xFF555555);
        graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, 0xFF555555);

        // 玩家物品栏格子底
        for (Slot slot : menu.slots) {
            if (slot.y >= 160) {
                int sx = x + slot.x - 1;
                int sy = y + slot.y - 1;
                graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF8B8B8B);
                graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF373737);
            }
        }

        if (sideView) {
            drawSideConfig(graphics);
        } else {
            drawMain(graphics);
        }
    }

    private void drawMain(GuiGraphics graphics) {
        int x = leftPos;
        int y = topPos;

        // 深色频率列表
        graphics.fill(x + 8, y + 40, x + 168, y + 84, 0xFF2B2B2B);
        graphics.fill(x + 9, y + 41, x + 167, y + 83, 0xFF3F3F3F);
        graphics.fill(x + 160, y + 42, x + 166, y + 82, 0xFF5A5A5A);
        graphics.fill(x + 162, y + 44, x + 164, y + 64, 0xFF8A8A8A);
        boolean bound = menu.bound();
        String line1 = bound ? menu.ownerName() : "无";
        String line2 = bound ? menu.loliName() : "未绑定";
        graphics.drawString(this.font, "频率：" + (bound ? "已连接" : "无"),
                x + 12, y + 46, bound ? 0xFF3FB950 : 0xFFDA3633, false);
        graphics.drawString(this.font, "拥有者：" + line1, x + 12, y + 60, 0xFFE0E0E0, false);
        graphics.drawString(this.font, "萝莉：" + line2, x + 12, y + 72, 0xFFE0E0E0, false);

        graphics.drawString(this.font, "安全度：私有", x + 8, y + 92, 0xFF404040, false);
        graphics.drawString(this.font, "状态：" + (bound ? "已连接" : "未连接"),
                x + 8, y + 104, bound ? 0xFF2E7D32 : 0xFFB71C1C, false);

        graphics.drawString(this.font, "物品栏", x + 8, y + 158, 0xFF404040, false);
    }

    private void drawSideConfig(GuiGraphics graphics) {
        int x = leftPos;
        int y = topPos;
        graphics.drawString(this.font, "传输配置", x + 8, y + 40, 0xFF404040, false);
        graphics.fill(x + 8, y + 54, x + 168, y + 72, 0xFF3F3F3F);
        graphics.drawString(this.font, "精确定位：关", x + 12, y + 60, 0xFF80FF80, false);

        // 中央方块与十字
        graphics.fill(x + 72, y + 78, x + 104, y + 110, 0xFF6E7B88);
        graphics.fill(x + 76, y + 82, x + 100, y + 106, 0xFF8794A1);

        for (int i = 0; i < 6; i++) {
            int bx = x + BUTTONS[i][0];
            int by = y + BUTTONS[i][1];
            int mode = menu.face(i);
            int type = menu.type(i);
            graphics.fill(bx, by, bx + 22, by + 22, 0xFF6E6E6E);
            graphics.fill(bx + 1, by + 1, bx + 21, by + 21, 0xFF3C3C3C);
            graphics.fill(bx + 1, by + 1, bx + 21, by + 4, TYPE_COLORS[type]);
            graphics.fill(bx + 1, by + 4, bx + 4, by + 21, MODE_COLORS[mode]);
            graphics.drawCenteredString(this.font, FACE_NAMES[i], bx + 11, by + 7, 0xFFF0F0F0);
        }

        graphics.drawCenteredString(this.font, "输入", x + 88, y + 124, 0xFF404040);
        graphics.drawCenteredString(this.font, "输出", x + 150, y + 124, 0xFF404040);
        graphics.drawString(this.font, "左键模式 / 右键类型", x + 8, y + 144, 0xFF555555, false);

        graphics.fill(x + 84, y + 80, x + 92, y + 108, 0xFF5599FF);
        graphics.fill(x + 76, y + 92, x + 100, y + 100, 0xFF5599FF);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(this.font, this.title, this.imageWidth / 2, 6, 0xFF1A1A1A);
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
        if (!sideView) return;
        int rx = mouseX - leftPos;
        int ry = mouseY - topPos;
        for (int i = 0; i < 6; i++) {
            int bx = BUTTONS[i][0];
            int by = BUTTONS[i][1];
            if (rx < bx || rx > bx + 22 || ry < by || ry > by + 22) continue;
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.literal(FACE_NAMES[i] + " 面").withStyle(ChatFormatting.WHITE),
                    Component.literal("模式：" + modeName(menu.face(i))).withStyle(ChatFormatting.GRAY),
                    Component.literal("类型：" + TYPES[menu.type(i)]).withStyle(ChatFormatting.GRAY)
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
        if (sideView) {
            int rx = (int) (mouseX - leftPos);
            int ry = (int) (mouseY - topPos);
            for (int i = 0; i < 6; i++) {
                int bx = BUTTONS[i][0];
                int by = BUTTONS[i][1];
                if (rx < bx || rx > bx + 22 || ry < by || ry > by + 22) continue;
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
