package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliStore;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

import java.math.BigInteger;
import java.util.Locale;

/**
 * 萝莉储物室界面（1.16.5 自己实现，**不是** ContainerScreen）。
 *
 * <p>为什么不用 ContainerScreen：容器要求服务端 {@code openContainer} 与客户端
 * {@code windowId} 严格配对，任何一次失配都会表现为「界面闪一下就关」；
 * 而普通 {@link Screen} 没有这套生命周期。数据全部由
 * {@link com.anotherstar.lolipickaxe.network.packets.LoliStorageSyncPacket} 同步，
 * 操作由 {@link com.anotherstar.lolipickaxe.network.packets.LoliStorageActionPacket} 发回服务端。</p>
 */
public final class LoliStorageScreen extends Screen {

    private static final int COLS = LoliStore.COLS;
    private static final int ROWS = LoliStore.SLOTS / COLS;
    private static final int CELL = 18;
    private static final int GRID_W = COLS * CELL;
    private static final int GRID_H = ROWS * CELL;

    private static final int COLOR_PANEL = 0xF0101010;
    private static final int COLOR_SLOT = 0xFF2B2B2B;
    private static final int COLOR_SLOT_HOVER = 0xFF3F3F6F;
    private static final int COLOR_BORDER = 0xFF555555;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_DIM = 0xFF808080;

    private int left;
    private int top;

    private TextFieldWidget searchField;
    private String search = "";

    public LoliStorageScreen() {
        super(new TranslationTextComponent("container.lolipickaxe.loli_pickaxe"));
    }

    @Override
    protected void init() {
        this.left = this.width / 2 - GRID_W / 2;
        this.top = this.height / 2 - GRID_H / 2 + 10;

        int barY = this.top - 26;

        this.searchField = new TextFieldWidget(this.font, this.left, barY, 110, 18,
                new TranslationTextComponent("gui.lolipickaxe.search"));
        this.searchField.setMaxStringLength(48);
        this.searchField.setText(this.search);
        this.searchField.setResponder(text -> {
            this.search = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        });
        addButton(this.searchField);

        addButton(new Button(this.left + 114, barY, 18, 18, new StringTextComponent("<"),
                b -> ModNetwork.sendStorageAction(
                        com.anotherstar.lolipickaxe.network.packets.LoliStorageActionPacket.ACTION_PAGE,
                        Math.max(0, LoliStorageClient.page() - 1), 0)));
        addButton(new Button(this.left + 134, barY, 18, 18, new StringTextComponent(">"),
                b -> ModNetwork.sendStorageAction(
                        com.anotherstar.lolipickaxe.network.packets.LoliStorageActionPacket.ACTION_PAGE,
                        Math.min(LoliStorageClient.pageCount() - 1, LoliStorageClient.page() + 1), 0)));

        int bottomY = this.top + GRID_H + 6;
        addButton(new Button(this.left, bottomY, 78, 18, new TranslationTextComponent("gui.lolipickaxe.store_offhand"),
                b -> ModNetwork.sendStorageAction(
                        com.anotherstar.lolipickaxe.network.packets.LoliStorageActionPacket.ACTION_STORE_OFFHAND, 0, 0)));
        addButton(new Button(this.left + 82, bottomY, 78, 18, new TranslationTextComponent("gui.lolipickaxe.store_inventory"),
                b -> ModNetwork.sendStorageAction(
                        com.anotherstar.lolipickaxe.network.packets.LoliStorageActionPacket.ACTION_STORE_INVENTORY, 0, 0)));
        addButton(new Button(this.left + GRID_W - 62, bottomY, 62, 18, new TranslationTextComponent("gui.done"),
                b -> closeScreen()));
    }

    /** 服务端推来新数据后刷新（页码输入框之类不需要重建）。 */
    void refresh() {
        // 数据在 LoliStorageClient 里，渲染时直接读；这里只需要保证界面还在。
    }

    @Override
    public void tick() {
        super.tick();
        if (this.searchField != null) this.searchField.tick();
    }

    private boolean visible(int slot) {
        if (this.search.isEmpty()) return true;
        LoliStore.Page data = LoliStorageClient.data();
        if (data.empty(slot)) return false;
        ItemStack stack = data.items[slot];
        String name = stack.getDisplayName().getString().toLowerCase(Locale.ROOT);
        return name.contains(this.search);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(matrixStack);

        LoliStore.Page data = LoliStorageClient.data();

        // 面板
        GuiCompat.fill(matrixStack, this.left - 6, this.top - 32,
                this.left + GRID_W + 6, this.top + GRID_H + 28, COLOR_PANEL);

        // 格子
        for (int slot = 0; slot < LoliStore.SLOTS; slot++) {
            int col = slot % COLS;
            int row = slot / COLS;
            int x = this.left + col * CELL;
            int y = this.top + row * CELL;
            boolean hover = mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL;
            GuiCompat.fill(matrixStack, x, y, x + CELL - 1, y + CELL - 1,
                    hover && !data.empty(slot) && visible(slot) ? COLOR_SLOT_HOVER : COLOR_SLOT);
        }

        // 物品与数量
        Minecraft mc = Minecraft.getInstance();
        for (int slot = 0; slot < LoliStore.SLOTS; slot++) {
            if (data.empty(slot)) continue;
            int col = slot % COLS;
            int row = slot / COLS;
            int x = this.left + col * CELL;
            int y = this.top + row * CELL;
            ItemStack stack = data.items[slot];
            boolean dim = !visible(slot);
            if (dim) {
                GuiCompat.fill(matrixStack, x, y, x + CELL - 1, y + CELL - 1, 0xB0000000);
            }
            mc.getItemRenderer().renderItemAndEffectIntoGUI(stack, x + 1, y + 1);
            String count = format(data.counts[slot]);
            this.font.drawStringWithShadow(matrixStack, count,
                    x + CELL - 1 - this.font.getStringWidth(count), y + CELL - 9,
                    dim ? COLOR_DIM : COLOR_TEXT);
        }

        // 标题与页码
        String page = (LoliStorageClient.page() + 1) + " / " + LoliStorageClient.pageCount();
        this.font.drawStringWithShadow(matrixStack, page,
                this.left + GRID_W - this.font.getStringWidth(page), this.top - 21, COLOR_TEXT);

        super.render(matrixStack, mouseX, mouseY, partialTick);

        // 悬停物品名（纯文字，避免依赖 Screen 上没有的 tooltip 重载）
        int hovered = slotAt(mouseX, mouseY);
        if (hovered >= 0 && !data.empty(hovered)) {
            String name = data.items[hovered].getDisplayName().getString();
            this.font.drawStringWithShadow(matrixStack, name,
                    this.left, this.top + GRID_H + 28, COLOR_TEXT);
        }
    }

    private int slotAt(double mouseX, double mouseY) {
        if (mouseX < this.left || mouseX >= this.left + GRID_W) return -1;
        if (mouseY < this.top || mouseY >= this.top + GRID_H) return -1;
        int col = (int) ((mouseX - this.left) / CELL);
        int row = (int) ((mouseY - this.top) / CELL);
        int slot = row * COLS + col;
        return slot >= 0 && slot < LoliStore.SLOTS ? slot : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int slot = slotAt(mouseX, mouseY);
        if (slot < 0) return false;
        LoliStore.Page data = LoliStorageClient.data();
        if (data.empty(slot) || !visible(slot)) return true;
        // 左键取整格，右键取 1 个。
        int amount = button == 1 ? 1 : 0;
        ModNetwork.sendStorageAction(
                com.anotherstar.lolipickaxe.network.packets.LoliStorageActionPacket.ACTION_TAKE, slot, amount);
        return true;
    }

    /** 大数量用科学计数，避免把格子撑爆。 */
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
