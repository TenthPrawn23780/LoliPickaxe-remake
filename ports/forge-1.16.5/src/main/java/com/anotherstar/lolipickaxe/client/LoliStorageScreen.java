package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.network.packets.LoliStorageActionPacket;
import com.anotherstar.lolipickaxe.storage.LoliStore;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

import java.math.BigInteger;
import java.util.Locale;

/**
 * 萝莉储物室界面（1.16.5）。
 *
 * <p>外观沿用原来的 240×256 面板布局；但**不是 ContainerScreen**：
 * 容器要求服务端 windowId 与客户端严格配对，任何一次失配都会表现为「界面闪一下就关」。
 * 这里改用普通 {@link Screen}，数据由
 * {@link com.anotherstar.lolipickaxe.network.packets.LoliStorageSyncPacket} 同步，
 * 操作由 {@link LoliStorageActionPacket} 发回服务端。</p>
 */
public final class LoliStorageScreen extends Screen {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("lolipickaxe", "textures/gui/container/loli_pickaxe_container.png");

    private static final int COLS = 9;
    private static final int ROWS = LoliStore.SLOTS / COLS;
    private static final int CELL = 18;
    private static final int GRID_X = 8;
    private static final int GRID_Y = 8;
    private static final int PANEL_X = 172;
    private static final int TOP_BAR_HEIGHT = 22;

    private static final int X_SIZE = 240;
    private static final int Y_SIZE = 256;

    private int guiLeft;
    private int guiTop;

    private TextFieldWidget searchField;
    private TextFieldWidget pageField;
    private String searchDraft = "";
    private String searchText = "";

    public LoliStorageScreen() {
        super(new TranslationTextComponent("container.lolipickaxe.loli_pickaxe"));
    }

    @Override
    protected void init() {
        this.guiLeft = (this.width - X_SIZE) / 2;
        this.guiTop = Math.max((this.height - Y_SIZE) / 2, TOP_BAR_HEIGHT + 2);

        int barY = this.guiTop - TOP_BAR_HEIGHT;

        this.searchField = new TextFieldWidget(this.font, this.guiLeft + 4, barY + 3, 118, 16,
                new TranslationTextComponent("gui.lolipickaxe.search"));
        this.searchField.setMaxStringLength(48);
        this.searchField.setText(this.searchDraft);
        this.searchField.setResponder(text -> {
            this.searchDraft = text == null ? "" : text;
            this.searchText = this.searchDraft.trim().toLowerCase(Locale.ROOT);
        });
        addButton(this.searchField);

        addButton(new Button(this.guiLeft + 124, barY + 2, 18, 18, new StringTextComponent("×"), b -> {
            this.searchDraft = "";
            this.searchText = "";
            if (this.searchField != null) this.searchField.setText("");
        }));

        this.pageField = new TextFieldWidget(this.font, this.guiLeft + 144, barY + 3, 26, 16,
                new StringTextComponent(""));
        this.pageField.setMaxStringLength(6);
        this.pageField.setText(String.valueOf(LoliStorageClient.page() + 1));
        addButton(this.pageField);

        addButton(new Button(this.guiLeft + 172, barY + 2, 22, 18, new StringTextComponent(">"), b -> {
            int target = 0;
            try {
                target = Integer.parseInt(this.pageField.getText().trim()) - 1;
            } catch (NumberFormatException ignored) {
            }
            int max = LoliStorageClient.pageCount() - 1;
            ModNetwork.sendStorageAction(LoliStorageActionPacket.ACTION_PAGE,
                    Math.max(0, Math.min(target, max)), 0);
        }));

        addButton(new Button(this.guiLeft + 196, barY + 2, 42, 18, new StringTextComponent("关闭"),
                b -> closeScreen()));

        // 右侧翻页
        addButton(new Button(this.guiLeft + PANEL_X, this.guiTop + 28, 18, 18, new StringTextComponent("<"),
                b -> ModNetwork.sendStorageAction(LoliStorageActionPacket.ACTION_PAGE,
                        Math.max(0, LoliStorageClient.page() - 1), 0)));
        addButton(new Button(this.guiLeft + PANEL_X + 44, this.guiTop + 28, 18, 18, new StringTextComponent(">"),
                b -> ModNetwork.sendStorageAction(LoliStorageActionPacket.ACTION_PAGE,
                        Math.min(LoliStorageClient.pageCount() - 1, LoliStorageClient.page() + 1), 0)));

        // 右侧存入
        addButton(new Button(this.guiLeft + PANEL_X, this.guiTop + 52, 62, 18,
                new TranslationTextComponent("gui.lolipickaxe.store_offhand"),
                b -> ModNetwork.sendStorageAction(LoliStorageActionPacket.ACTION_STORE_OFFHAND, 0, 0)));
        addButton(new Button(this.guiLeft + PANEL_X, this.guiTop + 74, 62, 18,
                new TranslationTextComponent("gui.lolipickaxe.store_inventory"),
                b -> ModNetwork.sendStorageAction(LoliStorageActionPacket.ACTION_STORE_INVENTORY, 0, 0)));
    }

    /** 服务端推来新数据：同步页码输入框。 */
    void refresh() {
        if (this.pageField != null && !this.pageField.isFocused()) {
            this.pageField.setText(String.valueOf(LoliStorageClient.page() + 1));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.searchField != null) this.searchField.tick();
        if (this.pageField != null) this.pageField.tick();
    }

    private int slotAt(double mouseX, double mouseY) {
        double x = mouseX - (this.guiLeft + GRID_X);
        double y = mouseY - (this.guiTop + GRID_Y);
        if (x < 0 || y < 0) return -1;
        int col = (int) (x / CELL);
        int row = (int) (y / CELL);
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) return -1;
        return row * COLS + col;
    }

    private boolean visible(int slot) {
        if (this.searchText.isEmpty()) return true;
        LoliStore.Page data = LoliStorageClient.data();
        if (data.empty(slot)) return false;
        return data.items[slot].getDisplayName().getString().toLowerCase(Locale.ROOT)
                .contains(this.searchText);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(matrixStack);

        LoliStore.Page data = LoliStorageClient.data();

        // 面板底图（沿用原界面贴图）
        GuiCompat.blit(matrixStack, TEXTURE, this.guiLeft, this.guiTop, 0, 0, X_SIZE, Y_SIZE);

        // 顶部工具栏
        int barTop = this.guiTop - TOP_BAR_HEIGHT;
        GuiCompat.fill(matrixStack, this.guiLeft, barTop, this.guiLeft + X_SIZE, this.guiTop - 2, 0xFFC6C6C6);
        GuiCompat.fill(matrixStack, this.guiLeft, barTop, this.guiLeft + X_SIZE, barTop + 1, 0xFFFFFFFF);
        GuiCompat.fill(matrixStack, this.guiLeft, this.guiTop - 3, this.guiLeft + X_SIZE, this.guiTop - 2, 0xFF555555);

        // 物品与数量
        Minecraft mc = Minecraft.getInstance();
        for (int slot = 0; slot < LoliStore.SLOTS; slot++) {
            if (data.empty(slot)) continue;
            int x = this.guiLeft + GRID_X + (slot % COLS) * CELL;
            int y = this.guiTop + GRID_Y + (slot / COLS) * CELL;
            boolean dim = !visible(slot);
            mc.getItemRenderer().renderItemAndEffectIntoGUI(data.items[slot], x, y);
            if (dim) {
                GuiCompat.fill(matrixStack, x, y, x + 16, y + 16, 0xB0000000);
            }
            String count = format(data.counts[slot]);
            this.font.drawStringWithShadow(matrixStack, count,
                    x + 17 - this.font.getStringWidth(count), y + 9, dim ? 0xFF808080 : 0xFFFFFFFF);
        }

        // 标题与页码
        GuiCompat.drawString(this.font, matrixStack, this.title.getString(),
                this.guiLeft + PANEL_X, this.guiTop + 6, 0xFF404040, false);
        String pageLabel = (LoliStorageClient.page() + 1) + " / " + LoliStorageClient.pageCount();
        GuiCompat.drawString(this.font, matrixStack, pageLabel,
                this.guiLeft + PANEL_X, this.guiTop + 17, 0xFF404040, false);

        super.render(matrixStack, mouseX, mouseY, partialTick);

        // 悬停物品名
        int hovered = slotAt(mouseX, mouseY);
        if (hovered >= 0 && !data.empty(hovered)) {
            GuiCompat.drawString(this.font, matrixStack,
                    data.items[hovered].getDisplayName().getString(),
                    this.guiLeft + PANEL_X, this.guiTop + 100, 0xFF000000, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int slot = slotAt(mouseX, mouseY);
        if (slot < 0) return false;
        LoliStore.Page data = LoliStorageClient.data();
        if (data.empty(slot) || !visible(slot)) return true;
        // 左键取整格，右键取 1 个
        ModNetwork.sendStorageAction(LoliStorageActionPacket.ACTION_TAKE,
                slot, button == 1 ? 1 : 0);
        return true;
    }

    private static String format(BigInteger value) {
        if (value == null) return "0";
        String s = value.toString();
        if (s.length() <= 6) return s;
        return s.charAt(0) + "." + s.substring(1, 3) + "e" + (s.length() - 1);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
