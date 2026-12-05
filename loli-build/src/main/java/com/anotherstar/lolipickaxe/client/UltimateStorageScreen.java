package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * 终极专属储藏室界面：9x9 一页 81 格，无翻页按钮。
 * 贴图顶部额外留出 14px 标题栏，标题使用流动彩虹色。
 */
public class UltimateStorageScreen extends AbstractContainerScreen<UltimateStorageMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("lolipickaxe", "textures/gui/container/ultimate_storage.png");
    private static final int HEADER = 14;

    private EditBox searchField;
    private String search = "";

    public UltimateStorageScreen(UltimateStorageMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 256;
    }

    @Override
    protected void init() {
        super.init();
        searchField = new EditBox(this.font, leftPos + 8, topPos - 20, 120, 16,
                Component.translatable("gui.lolipickaxe.search"));
        searchField.setMaxLength(48);
        searchField.setHint(Component.translatable("gui.lolipickaxe.search"));
        searchField.setResponder(text -> search = text == null ? "" : text.toLowerCase(Locale.ROOT));
        addRenderableWidget(searchField);
    }

    private boolean matches(Slot slot) {
        if (slot == null) return true;
        if (search.isEmpty()) return true;
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return false;
        return stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(search);
    }


    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // 标题栏画在 GUI 上边界之外，槽位坐标保持不变。
        // 必须显式传入真实纹理尺寸（176x270），否则默认按 256x256 取 UV 会把贴图拉长/截断。
        graphics.blit(TEXTURE, leftPos, topPos - HEADER, 0, 0, 176, 256 + HEADER, 176, 256 + HEADER);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderSearchMask(graphics);
        // 1.20.1 的 AbstractContainerScreen 不会自动绘制物品提示，必须显式调用。
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderSearchMask(GuiGraphics graphics) {
        if (search.isEmpty()) return;
        for (int i = 0; i < 81 && i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (!slot.getItem().isEmpty() && !matches(slot)) {
                graphics.fill(leftPos + slot.x, topPos + slot.y,
                        leftPos + slot.x + 16, topPos + slot.y + 16, 0xE6000000);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        drawRainbowTitle(graphics, this.title.getString(), 8, -10);
    }

    /** 与氪金萝莉名称一致的流动彩虹字。 */
    private void drawRainbowTitle(GuiGraphics graphics, String text, int x, int y) {
        if (text.isEmpty()) return;
        long time = System.currentTimeMillis();
        float offset = (time % 4000L) / 4000.0F;
        int drawX = x;
        int len = text.length();
        for (int i = 0; i < len; i++) {
            String ch = String.valueOf(text.charAt(i));
            float hue = (offset + (float) i / len) % 1.0F;
            int rgb = Mth.hsvToRgb(hue, 0.85F, 1.0F) & 0xFFFFFF;
            graphics.drawString(this.font, ch, drawX, y, rgb, true);
            drawX += this.font.width(ch);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
