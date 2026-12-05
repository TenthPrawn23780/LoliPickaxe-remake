package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 仿 Mekanism 量子传送装置的“传输配置”面板：
 * 六个方向同时显示模式与资源类型，底部显示绑定。保持简洁，不显示频率/安全度。
 */
public class StorageLinkScreen extends AbstractContainerScreen<StorageLinkMenu> {

    /** 与 Direction.values() 顺序一致：下、上、北、南、西、东。 */
    private static final String[] FACE_NAMES = {"下", "上", "北", "南", "西", "东"};
    private static final String[] TYPES = {"物品", "液体", "气体", "能量", "热量"};
    private static final int[] MODE_COLORS = {0xFF777777, 0xFF2E7D32, 0xFF1565C0};
    private static final int[] TYPE_COLORS = {0xFFE0A040, 0xFF40A0E0, 0xFFA040E0, 0xFFE04040, 0xFFFF7043};

    private static final int CARD_W = 52;
    private static final int CARD_H = 38;
    private static final int[][] CARDS = {
            {8, 40}, {62, 40}, {116, 40},
            {8, 82}, {62, 82}, {116, 82}
    };

    private boolean sideView;
    private Button sideButton;
    private Button backButton;

    public StorageLinkScreen(StorageLinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 150;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        sideButton = addRenderableWidget(Button.builder(Component.literal("侧配置"), b -> {
            sideView = true;
            updateButtons();
        }).bounds(leftPos + 58, topPos + 92, 60, 18).build());
        backButton = addRenderableWidget(Button.builder(Component.literal("返回"), b -> {
            sideView = false;
            updateButtons();
        }).bounds(leftPos + 58, topPos + 126, 60, 18).build());
        updateButtons();
    }

    private void updateButtons() {
        if (sideButton != null) sideButton.visible = !sideView;
        if (backButton != null) backButton.visible = sideView;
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

        if (sideView) {
            drawCards(graphics, x, y);
        } else {
            drawMain(graphics, x, y);
        }
    }

    private void drawMain(GuiGraphics graphics, int x, int y) {
        graphics.fill(x + 4, y + 20, x + imageWidth - 4, y + 32, 0xFF3F3F3F);
        graphics.drawCenteredString(this.font, menu.bound() ? "已绑定" : "未绑定",
                x + imageWidth / 2, y + 24, menu.bound() ? 0xFF9CFF9C : 0xFFFF9C9C);
        String bind = menu.bound()
                ? menu.ownerName() + (menu.loliName().isEmpty() ? "" : " / " + menu.loliName())
                : "手持带储物升级的萝莉右键绑定";
        graphics.drawString(this.font, bind, x + 8, y + 44, 0xFF404040, false);
        graphics.drawString(this.font, "六面传输配置：物品 / 液体 / 气体 / 能量 / 热量",
                x + 8, y + 62, 0xFF555555, false);
    }

    private void drawCards(GuiGraphics graphics, int x, int y) {
        for (int i = 0; i < 6; i++) {
            int bx = x + CARDS[i][0];
            int by = y + CARDS[i][1];
            int mode = menu.face(i);
            int type = menu.type(i);
            graphics.fill(bx, by, bx + CARD_W, by + CARD_H, 0xFF6E6E6E);
            graphics.fill(bx + 1, by + 1, bx + CARD_W - 1, by + CARD_H - 1, 0xFF3C3C3C);
            graphics.fill(bx + 1, by + 1, bx + CARD_W - 1, by + 4, TYPE_COLORS[type]);
            graphics.fill(bx + 1, by + 4, bx + 4, by + CARD_H - 1, MODE_COLORS[mode]);
            String blockName = neighborName(i);
            ItemStack icon = neighborIcon(i);
            if (!icon.isEmpty()) graphics.renderItem(icon, bx + 4, by + 5);
            graphics.drawString(this.font, FACE_NAMES[i] + " " + blockName,
                    bx + 22, by + 5, 0xFFE8E8E8, false);
            graphics.drawString(this.font, TYPES[type] + " " + modeName(mode),
                    bx + 22, by + 17, mode == 0 ? 0xFF9A9A9A : (mode == 1 ? 0xFF7EE787 : 0xFF79C0FF), false);
        }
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
        if (sideView) renderCardTooltip(graphics, mouseX, mouseY);
    }

    private void renderCardTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int rx = mouseX - leftPos;
        int ry = mouseY - topPos;
        for (int i = 0; i < 6; i++) {
            int bx = CARDS[i][0];
            int by = CARDS[i][1];
            if (rx < bx || rx > bx + CARD_W || ry < by || ry > by + CARD_H) continue;
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.literal(FACE_NAMES[i] + " 面").withStyle(ChatFormatting.WHITE),
                    Component.literal("模式：" + modeName(menu.face(i))).withStyle(ChatFormatting.GRAY),
                    Component.literal("类型：" + TYPES[menu.type(i)]).withStyle(ChatFormatting.GRAY),
                    Component.literal("相邻方块：" + neighborName(i)).withStyle(ChatFormatting.GRAY),
                    Component.literal("左键模式 / 右键类型").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        }
    }

    private ItemStack neighborIcon(int index) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return ItemStack.EMPTY;
        var state = level.getBlockState(menu.pos().relative(net.minecraft.core.Direction.values()[index]));
        return state.isAir() ? ItemStack.EMPTY : new ItemStack(state.getBlock().asItem());
    }

    private String neighborName(int index) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return "";
        var state = level.getBlockState(menu.pos().relative(net.minecraft.core.Direction.values()[index]));
        if (state.isAir()) return "空气";
        String name = state.getBlock().getName().getString();
        return name.length() > 4 ? name.substring(0, 4) : name;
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
        if (!sideView) return super.mouseClicked(mouseX, mouseY, button);
        int rx = (int) (mouseX - leftPos);
        int ry = (int) (mouseY - topPos);
        for (int i = 0; i < 6; i++) {
            int bx = CARDS[i][0];
            int by = CARDS[i][1];
            if (rx < bx || rx > bx + CARD_W || ry < by || ry > by + CARD_H) continue;
            if (button == 0) {
                int next = (menu.face(i) + 1) % 3;
                menu.setFaceLocal(i, next);
                ModNetwork.sendLinkFace(menu.pos(), i, next, menu.type(i));
            } else if (button == 1) {
                int next = (menu.type(i) + 1) % 5;
                menu.setTypeLocal(i, next);
                ModNetwork.sendLinkFace(menu.pos(), i, menu.face(i), next);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
