package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

import java.util.Locale;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * 终极专属储藏室界面：9x9 一页 81 格，无翻页按钮。
 * 贴图顶部额外留出 14px 标题栏，标题使用流动彩虹色。
 */
public class UltimateStorageScreen extends ContainerScreen<UltimateStorageMenu> {

    /** 1.16.5 的 ContainerScreen 字段名是 container；保留 menu 别名让其余代码不变。 */
    private final UltimateStorageMenu menu;

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("lolipickaxe", "textures/gui/container/ultimate_storage.png");
    private static final int HEADER = 14;

    private TextFieldWidget searchField;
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

    public UltimateStorageScreen(UltimateStorageMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.menu = this.container;
        this.xSize = 176;
        this.ySize = 256;
    }

    @Override
    protected void init() {
        super.init();
        searchField = new TextFieldWidget(this.font, guiLeft + 8, guiTop - 20, 120, 16,
                new TranslationTextComponent("gui.lolipickaxe.search"));
        searchField.setMaxStringLength(48);
        searchField.setSuggestion(new TranslationTextComponent("gui.lolipickaxe.search").getString());
        // 窗口尺寸变化会重新 init，先把已有搜索词放回去再装 responder。
        searchField.setText(searchInput);
        searchField.setResponder(text -> {
            searchInput = text == null ? "" : text;
            search = searchInput.toLowerCase(Locale.ROOT);
        });
        addButton(searchField);
        rebuildTitle(this.title.getString());
    }

    private boolean matches(Slot slot) {
        if (slot == null) return true;
        if (search.isEmpty()) return true;
        ItemStack stack = slot.getStack();
        if (stack.isEmpty()) return false;
        int index = slot.slotNumber;
        if (index < 0 || index >= searchStacks.length) {
            return stack.getDisplayName().getString().toLowerCase(Locale.ROOT).contains(search);
        }
        if (searchStacks[index] == stack && searchNames[index] != null) {
            return searchNames[index].contains(search);
        }
        String name = stack.getDisplayName().getString().toLowerCase(Locale.ROOT);
        searchStacks[index] = stack;
        searchNames[index] = name;
        return name.contains(search);
    }


    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrixStack, float partialTick, int mouseX, int mouseY) {
        // 标题栏画在 GUI 上边界之外，槽位坐标保持不变。
        // 必须显式传入真实纹理尺寸（176x270），否则默认按 256x256 取 UV 会把贴图拉长/截断。
        GuiCompat.blit(matrixStack, TEXTURE, guiLeft, guiTop - HEADER, 0, 0, 176, 256 + HEADER, 176, 256 + HEADER);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(matrixStack);
        super.render(matrixStack, mouseX, mouseY, partialTick);
        renderSearchMask(matrixStack);
        // 1.20.1 的 ContainerScreen 不会自动绘制物品提示，必须显式调用。
        this.renderHoveredTooltip(matrixStack, mouseX, mouseY);
    }

    private void renderSearchMask(MatrixStack matrixStack) {
        if (search.isEmpty()) return;
        for (int i = 0; i < 81 && i < menu.inventorySlots.size(); i++) {
            Slot slot = menu.inventorySlots.get(i);
            if (!slot.getStack().isEmpty() && !matches(slot)) {
                GuiCompat.fill(matrixStack, guiLeft + slot.xPos, guiTop + slot.yPos,
                        guiLeft + slot.xPos + 16, guiTop + slot.yPos + 16, 0xE6000000);
            }
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrixStack, int mouseX, int mouseY) {
        drawRainbowTitle(matrixStack, 8, -10);
    }

    /** 标题变化时重建逐字符缓存，渲染阶段只做取色与绘制。 */
    private void rebuildTitle(String text) {
        int len = text.length();
        titleChars = new String[len];
        titleWidths = new int[len];
        for (int i = 0; i < len; i++) {
            titleChars[i] = String.valueOf(text.charAt(i));
            titleWidths[i] = this.font.getStringWidth(titleChars[i]);
        }
    }

    /** 与氪金萝莉名称一致的流动彩虹字。 */
    private void drawRainbowTitle(MatrixStack matrixStack, int x, int y) {
        int len = titleChars.length;
        if (len == 0) return;
        long time = System.currentTimeMillis();
        float offset = (time % 4000L) / 4000.0F;
        int drawX = x;
        for (int i = 0; i < len; i++) {
            float hue = (offset + (float) i / len) % 1.0F;
            int rgb = MathHelper.hsvToRGB(hue, 0.85F, 1.0F) & 0xFFFFFF;
            GuiCompat.drawString(this.font, matrixStack, titleChars[i], drawX, y, rgb, true);
            drawX += titleWidths[i];
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /**
     * 不调用 {@code super.tick()}。
     *
     * <p>{@code ContainerScreen.tick()} 的全部内容就是「调父类 tick + 玩家死亡/被移除时
     * {@code player.closeContainer()}」。父类 {@code Screen.tick()} 本身是空的，
     * 而本模组刻意让受保护玩家在客户端被判定为「已死亡」，
     * 一旦调用 super 就会每 tick 关掉这个界面（表现为打开后立刻消失）。</p>
     */
    @Override
    public void tick() {
    }
}
