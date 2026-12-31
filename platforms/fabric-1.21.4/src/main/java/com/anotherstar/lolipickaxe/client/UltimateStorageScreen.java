package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import net.minecraft.client.renderer.RenderType;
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
            ResourceLocation.fromNamespaceAndPath("lolipickaxe", "textures/gui/container/ultimate_storage.png");
    private static final int HEADER = 14;

    private EditBox searchField;
    /** 归一化后的搜索词，用于名称匹配。 */
    private String search = "";
    /** 输入框里的原始文本，重新 init 时原样恢复。 */
    private String searchInput = "";

    /** 彩虹标题每个字符的文本与宽度只在标题变化时重建。 */
    private String[] titleChars = new String[0];
    private int[] titleWidths = new int[0];

    /** 搜索遮罩的名称缓存：同一个 ItemStack 实例不重复取显示名。 */
    private final ItemStack[] searchStacks = new ItemStack[UltimateStorageMenu.STORAGE_SLOTS];
    private final String[] searchNames = new String[UltimateStorageMenu.STORAGE_SLOTS];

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
        // 窗口尺寸变化会重新 init，先把已有搜索词放回去再装 responder。
        searchField.setValue(searchInput);
        searchField.setResponder(text -> {
            searchInput = text == null ? "" : text;
            search = searchInput.toLowerCase(Locale.ROOT);
        });
        addRenderableWidget(searchField);
        rebuildTitle(this.title.getString());
    }

    private boolean matches(Slot slot) {
        if (slot == null) return true;
        if (search.isEmpty()) return true;
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return false;
        int index = slot.index;
        if (index < 0 || index >= searchStacks.length) {
            return stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(search);
        }
        if (searchStacks[index] == stack && searchNames[index] != null) {
            return searchNames[index].contains(search);
        }
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        searchStacks[index] = stack;
        searchNames[index] = name;
        return name.contains(search);
    }


    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // 标题栏画在 GUI 上边界之外，槽位坐标保持不变。
        // 必须显式传入真实纹理尺寸（176x270），否则默认按 256x256 取 UV 会把贴图拉长/截断。
        graphics.blit(RenderType::guiTextured, TEXTURE, leftPos, topPos - HEADER, 0.0F, 0.0F, 176, 256 + HEADER, 176, 256 + HEADER);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 与 1.20.1 源本一致：背景只画半透明渐变底，不做 1.21 的世界模糊；面板贴图仍由 renderBg 绘制。
        graphics.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);
        this.renderBg(graphics, partialTick, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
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
        drawRainbowTitle(graphics, 8, -10);
    }

    /** 标题变化时重建逐字符缓存，渲染阶段只做取色与绘制。 */
    private void rebuildTitle(String text) {
        int len = text.length();
        titleChars = new String[len];
        titleWidths = new int[len];
        for (int i = 0; i < len; i++) {
            titleChars[i] = String.valueOf(text.charAt(i));
            titleWidths[i] = this.font.width(titleChars[i]);
        }
    }

    /** 与氪金萝莉名称一致的流动彩虹字。 */
    private void drawRainbowTitle(GuiGraphics graphics, int x, int y) {
        int len = titleChars.length;
        if (len == 0) return;
        long time = System.currentTimeMillis();
        float offset = (time % 4000L) / 4000.0F;
        int drawX = x;
        for (int i = 0; i < len; i++) {
            float hue = (offset + (float) i / len) % 1.0F;
            int rgb = Mth.hsvToRgb(hue, 0.85F, 1.0F) & 0xFFFFFF;
            graphics.drawString(this.font, titleChars[i], drawX, y, rgb, true);
            drawX += titleWidths[i];
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
