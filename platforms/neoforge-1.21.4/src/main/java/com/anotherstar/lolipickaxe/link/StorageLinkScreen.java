package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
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

    private static final Direction[] DIRECTIONS = Direction.values();

    /** “类型 模式”文案只有 5×3 种，预先拼好，避免每帧拼接。 */
    private static final String[][] TYPE_MODE_LABELS = new String[TYPES.length][3];

    static {
        for (int type = 0; type < TYPES.length; type++) {
            for (int mode = 0; mode < 3; mode++) {
                TYPE_MODE_LABELS[type][mode] = TYPES[type] + " " + modeName(mode);
            }
        }
    }

    /** 相邻方块信息变化很慢，最多每 10 tick 重新读取一次，渲染时只读缓存。 */
    private static final int NEIGHBOR_REFRESH_TICKS = 10;

    private boolean sideView;
    private Button sideButton;
    private Button backButton;

    private final String[] neighborNames = new String[6];
    private final ItemStack[] neighborIcons = new ItemStack[6];
    private final String[] cardTitles = new String[6];
    private long lastNeighborTick = Long.MIN_VALUE;

    /** 绑定信息缓存，绑定玩家/萝莉名字变化时才重建。 */
    private String bindText = "";
    private boolean bindBound;
    private String bindOwner;
    private String bindLoli;

    public StorageLinkScreen(StorageLinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 150;
        for (int i = 0; i < 6; i++) {
            neighborNames[i] = "";
            neighborIcons[i] = ItemStack.EMPTY;
            cardTitles[i] = FACE_NAMES[i];
        }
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
        refreshNeighbors(true);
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
        graphics.drawString(this.font, bindText, x + 8, y + 44, 0xFF404040, false);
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
            ItemStack icon = neighborIcons[i];
            if (!icon.isEmpty()) graphics.renderItem(icon, bx + 4, by + 5);
            graphics.drawString(this.font, cardTitles[i], bx + 22, by + 5, 0xFFE8E8E8, false);
            graphics.drawString(this.font, TYPE_MODE_LABELS[type][mode],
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
        refreshNeighbors(false);
        updateBindText();
        // 背景只画半透明纯色底：1.21.1 的 Screen#renderBackground 会走模糊管线，
        // 内容层（文字/列表/贴图）会被一起糊掉，这里显式 fill 保证内容清晰。
        graphics.fill(0, 0, width, height, 0xC0101010);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (sideView) renderCardTooltip(graphics, mouseX, mouseY);
    }

    /** 相邻方块信息缓存：最多每 10 tick 重读一次，避免每帧 new ItemStack / 取名字。 */
    private void refreshNeighbors(boolean force) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        if (!force && lastNeighborTick != Long.MIN_VALUE && now - lastNeighborTick < NEIGHBOR_REFRESH_TICKS) {
            return;
        }
        lastNeighborTick = now;
        for (int i = 0; i < 6; i++) {
            var state = mc.level.getBlockState(menu.pos().relative(DIRECTIONS[i]));
            if (state.isAir()) {
                neighborNames[i] = "空气";
                neighborIcons[i] = ItemStack.EMPTY;
            } else {
                String name = state.getBlock().getName().getString();
                neighborNames[i] = name.length() > 4 ? name.substring(0, 4) : name;
                neighborIcons[i] = new ItemStack(state.getBlock().asItem());
            }
            cardTitles[i] = FACE_NAMES[i] + " " + neighborNames[i];
        }
    }

    /** 绑定文案只在数据变化时重建，渲染时直接画缓存字符串。 */
    private void updateBindText() {
        boolean bound = menu.bound();
        String owner = menu.ownerName();
        String loli = menu.loliName();
        if (bound == bindBound && owner.equals(bindOwner) && loli.equals(bindLoli)) return;
        bindBound = bound;
        bindOwner = owner;
        bindLoli = loli;
        bindText = bound
                ? owner + (loli.isEmpty() ? "" : " / " + loli)
                : "手持带储物升级的萝莉右键绑定";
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
                    Component.literal("相邻方块：" + neighborNames[i]).withStyle(ChatFormatting.GRAY),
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
