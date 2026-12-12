package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Direction;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import com.mojang.blaze3d.matrix.MatrixStack;

/**
 * 仿 Mekanism 量子传送装置的“传输配置”面板：
 * 六个方向同时显示模式与资源类型，底部显示绑定。保持简洁，不显示频率/安全度。
 */
public class StorageLinkScreen extends ContainerScreen<StorageLinkMenu> {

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
    private String bindOwner = "";
    private String bindLoli = "";

    public StorageLinkScreen(StorageLinkMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.xSize = 176;
        this.ySize = 150;
        for (int i = 0; i < 6; i++) {
            neighborNames[i] = "";
            neighborIcons[i] = ItemStack.EMPTY;
            cardTitles[i] = FACE_NAMES[i];
        }
    }

    @Override
    protected void init() {
        super.init();
        sideButton = addButton(new Button(guiLeft + 58, guiTop + 92, 60, 18,
                new StringTextComponent("侧配置"), b -> {
                    sideView = true;
                    updateButtons();
                }));
        backButton = addButton(new Button(guiLeft + 58, guiTop + 126, 60, 18,
                new StringTextComponent("返回"), b -> {
                    sideView = false;
                    updateButtons();
                }));
        updateButtons();
        refreshNeighbors(true);
    }

    private void updateButtons() {
        if (sideButton != null) sideButton.visible = !sideView;
        if (backButton != null) backButton.visible = sideView;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrixStack, float partialTick, int mouseX, int mouseY) {
        int x = guiLeft;
        int y = guiTop;
        this.fill(matrixStack, x, y, x + xSize, y + ySize, 0xFFC6C6C6);
        this.fill(matrixStack, x, y, x + xSize, y + 1, 0xFFFFFFFF);
        this.fill(matrixStack, x, y, x + 1, y + ySize, 0xFFFFFFFF);
        this.fill(matrixStack, x + xSize - 1, y, x + xSize, y + ySize, 0xFF555555);
        this.fill(matrixStack, x, y + ySize - 1, x + xSize, y + ySize, 0xFF555555);

        if (sideView) {
            drawCards(matrixStack, x, y);
        } else {
            drawMain(matrixStack, x, y);
        }
    }

    private void drawMain(MatrixStack matrixStack, int x, int y) {
        this.fill(matrixStack, x + 4, y + 20, x + xSize - 4, y + 32, 0xFF3F3F3F);
        this.font.drawString(matrixStack, container.bound() ? "已绑定" : "未绑定",
                x + xSize / 2 - this.font.getStringWidth(container.bound() ? "已绑定" : "未绑定") / 2, y + 24,
                container.bound() ? 0xFF9CFF9C : 0xFFFF9C9C);
        this.font.drawString(matrixStack, bindText, x + 8, y + 44, 0xFF404040);
        this.font.drawString(matrixStack, "六面传输配置：物品 / 液体 / 气体 / 能量 / 热量",
                x + 8, y + 62, 0xFF555555);
    }

    private void drawCards(MatrixStack matrixStack, int x, int y) {
        for (int i = 0; i < 6; i++) {
            int bx = x + CARDS[i][0];
            int by = y + CARDS[i][1];
            int mode = container.face(i);
            int type = container.type(i);
            this.fill(matrixStack, bx, by, bx + CARD_W, by + CARD_H, 0xFF6E6E6E);
            this.fill(matrixStack, bx + 1, by + 1, bx + CARD_W - 1, by + CARD_H - 1, 0xFF3C3C3C);
            this.fill(matrixStack, bx + 1, by + 1, bx + CARD_W - 1, by + 4, TYPE_COLORS[type]);
            this.fill(matrixStack, bx + 1, by + 4, bx + 4, by + CARD_H - 1, MODE_COLORS[mode]);
            ItemStack icon = neighborIcons[i];
            if (!icon.isEmpty()) this.itemRenderer.renderItemAndEffectIntoGUI(icon, bx + 4, by + 5);
            this.font.drawString(matrixStack, cardTitles[i], bx + 22, by + 5, 0xFFE8E8E8);
            this.font.drawString(matrixStack, TYPE_MODE_LABELS[type][mode],
                    bx + 22, by + 17, mode == 0 ? 0xFF9A9A9A : (mode == 1 ? 0xFF7EE787 : 0xFF79C0FF));
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrixStack, int mouseX, int mouseY) {
        this.font.drawString(matrixStack, this.title.getString(), 6, 6, 0xFF1A1A1A);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        container.refresh();
        refreshNeighbors(false);
        updateBindText();
        // 1.16.5 的 ContainerScreen.render 内部已经调用了 renderBackground，这里不要再调一次。
        super.render(matrixStack, mouseX, mouseY, partialTick);
        if (sideView) renderCardTooltip(matrixStack, mouseX, mouseY);
    }

    /** 相邻方块信息缓存：最多每 10 tick 重读一次，避免每帧 new ItemStack / 取名字。 */
    private void refreshNeighbors(boolean force) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.world == null) return;
        long now = mc.world.getGameTime();
        if (!force && lastNeighborTick != Long.MIN_VALUE && now - lastNeighborTick < NEIGHBOR_REFRESH_TICKS) {
            return;
        }
        lastNeighborTick = now;
        for (int i = 0; i < 6; i++) {
            BlockState state = mc.world.getBlockState(container.pos().offset(DIRECTIONS[i]));
            if (state.isAir()) {
                neighborNames[i] = "空气";
                neighborIcons[i] = ItemStack.EMPTY;
            } else {
                ItemStack icon = new ItemStack(state.getBlock().asItem());
                neighborIcons[i] = icon;
                String name = icon.getDisplayName().getString();
                neighborNames[i] = name.length() > 4 ? name.substring(0, 4) : name;
            }
            cardTitles[i] = FACE_NAMES[i] + " " + neighborNames[i];
        }
    }

    /** 绑定文案只在数据变化时重建，渲染时直接画缓存字符串。 */
    private void updateBindText() {
        boolean bound = container.bound();
        String owner = container.ownerName();
        String loli = container.loliName();
        if (bound == bindBound && owner.equals(bindOwner) && loli.equals(bindLoli)) return;
        bindBound = bound;
        bindOwner = owner;
        bindLoli = loli;
        bindText = bound
                ? owner + (loli.isEmpty() ? "" : " / " + loli)
                : "手持带储物升级的萝莉右键绑定";
    }

    private void renderCardTooltip(MatrixStack matrixStack, int mouseX, int mouseY) {
        int rx = mouseX - guiLeft;
        int ry = mouseY - guiTop;
        for (int i = 0; i < 6; i++) {
            int bx = CARDS[i][0];
            int by = CARDS[i][1];
            if (rx < bx || rx > bx + CARD_W || ry < by || ry > by + CARD_H) continue;
            net.minecraftforge.fml.client.gui.GuiUtils.drawHoveringText(
                    java.util.Arrays.<net.minecraft.util.text.ITextProperties>asList(
                    new StringTextComponent(FACE_NAMES[i] + " 面").mergeStyle(TextFormatting.WHITE),
                    new StringTextComponent("模式：" + modeName(container.face(i))).mergeStyle(TextFormatting.GRAY),
                    new StringTextComponent("类型：" + TYPES[container.type(i)]).mergeStyle(TextFormatting.GRAY),
                    new StringTextComponent("相邻方块：" + neighborNames[i]).mergeStyle(TextFormatting.GRAY),
                    new StringTextComponent("左键模式 / 右键类型").mergeStyle(TextFormatting.DARK_GRAY)
            ), mouseX, mouseY, this.width, this.height, -1, this.font);
            return;
        }
    }

    private static String modeName(int mode) {
        if (mode == StorageLinkBlockEntity.FACE_INPUT) return "输入";
        if (mode == StorageLinkBlockEntity.FACE_OUTPUT) return "输出";
        return "无";
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!sideView) return super.mouseClicked(mouseX, mouseY, button);
        int rx = (int) (mouseX - guiLeft);
        int ry = (int) (mouseY - guiTop);
        for (int i = 0; i < 6; i++) {
            int bx = CARDS[i][0];
            int by = CARDS[i][1];
            if (rx < bx || rx > bx + CARD_W || ry < by || ry > by + CARD_H) continue;
            if (button == 0) {
                int next = (container.face(i) + 1) % 3;
                container.setFaceLocal(i, next);
                ModNetwork.sendLinkFace(container.pos(), i, next, container.type(i));
            } else if (button == 1) {
                int next = (container.type(i) + 1) % 5;
                container.setTypeLocal(i, next);
                ModNetwork.sendLinkFace(container.pos(), i, container.face(i), next);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
