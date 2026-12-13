package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliFluidContainer;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.inventory.container.PlayerContainer;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.fluids.FluidAttributes;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 萝莉储物室界面（1.16.5）。
 *
 * <p>与旧实现相比的关键点：</p>
 * <ul>
 *   <li>物品格只负责「画哪个物品」；真实数量（BigInteger）由 {@link LoliPickaxeMenu#virtualCount(int)}
 *       单独绘制，因此 1e100 这种数量既不会撑爆 ItemStack，也不会被原版 127 上限截断。</li>
 *   <li>搜索在客户端完成：只把不匹配的物品压暗并拦截点击，不重排容器、不发搜索包，
 *       所以搜索状态下取出/放入依旧是真实数据，不存在「过滤副本写回」的复制/丢失风险。</li>
 *   <li>关闭一律走 {@link #closeScreen()}。**不要覆盖 {@code onClose()}**：1.16.5 里
 *       它对应 {@code Screen#removed()}，每次切换界面都会被 Minecraft 调用；
 *       在它里面调 {@code closeScreen()} 会形成 closeScreen→setScreen→removed→closeScreen
 *       的无限递归（StackOverflowError）。ESC 本身走的就是 {@code closeScreen}。</li>
 *   <li>{@link #isPauseScreen()} 返回 false，和原版容器界面一致。</li>
 * </ul>
 */
public class LoliPickaxeScreen extends ContainerScreen<LoliPickaxeMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("lolipickaxe", "textures/gui/container/loli_pickaxe_container.png");

    private static final int SLOTS = LoliPickaxeMenu.STORAGE_SLOTS;
    private static final int PANEL_X = 172;
    private static final int TOP_BAR_HEIGHT = 22;

    private final LoliPickaxeMenu storage;
    private boolean firstRenderLogged;

    private TextFieldWidget searchField;
    private TextFieldWidget pageField;
    /** 输入框原始内容（重新 init 时恢复）。 */
    private String searchDraft = "";
    /** 归一化后的搜索词。 */
    private String searchText = "";
    private int syncedPage = Integer.MIN_VALUE;
    private String pageLabel = "";

    /** 数量文本缓存（BigInteger 实例不变就不重复格式化）。 */
    private final BigInteger[] countValue = new BigInteger[SLOTS];
    private final String[] countText = new String[SLOTS];
    private final int[] countWidth = new int[SLOTS];

    /** 名称缓存：同一格物品不变时不再重复取显示名。 */
    private final ItemStack[] nameSource = new ItemStack[SLOTS];
    private final String[] nameText = new String[SLOTS];

    private final Map<String, Fluid> fluidCache = new HashMap<>();

    public LoliPickaxeScreen(LoliPickaxeMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.storage = this.container;
        this.xSize = 240;
        this.ySize = 256;
    }

    // ------------------------------------------------------------------
    // 控件
    // ------------------------------------------------------------------

    @Override
    protected void init() {
        super.init();
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.info("[储物室] 界面 init 成功");
        // 顶部工具栏画在 GUI 上方：小窗口下把 GUI 往下挪一点，避免搜索框跑到屏幕外。
        this.guiTop = Math.max(this.guiTop, TOP_BAR_HEIGHT + 2);
        this.children.clear();
        this.buttons.clear();

        int barY = this.guiTop - TOP_BAR_HEIGHT;

        searchField = new TextFieldWidget(this.font, this.guiLeft + 4, barY + 3, 118, 16,
                new TranslationTextComponent("gui.lolipickaxe.search"));
        searchField.setMaxStringLength(48);
        searchField.setSuggestion(new TranslationTextComponent("gui.lolipickaxe.search").getString());
        searchField.setText(searchDraft);
        searchField.setResponder(this::onSearchChanged);
        addButton(searchField);

        addButton(new Button(this.guiLeft + 124, barY + 2, 18, 18, new StringTextComponent("×"),
                button -> clearSearch()));

        pageField = new TextFieldWidget(this.font, this.guiLeft + 144, barY + 3, 26, 16,
                new TranslationTextComponent("gui.lolipickaxe.page"));
        pageField.setMaxStringLength(7);
        pageField.setText(String.valueOf(storage.page() + 1));
        addButton(pageField);

        addButton(new Button(this.guiLeft + 172, barY + 2, 22, 18,
                new TranslationTextComponent("gui.lolipickaxe.go"), button -> jumpToPage()));
        addButton(new Button(this.guiLeft + 196, barY + 2, 42, 18, new StringTextComponent("关闭"),
                button -> closeScreen()));

        addButton(new Button(this.guiLeft + PANEL_X, this.guiTop + 28, 18, 18,
                new StringTextComponent("<"), button -> ModNetwork.sendChangePage(-1)));
        addButton(new Button(this.guiLeft + PANEL_X + 44, this.guiTop + 28, 18, 18,
                new StringTextComponent(">"), button -> ModNetwork.sendChangePage(1)));

        syncedPage = Integer.MIN_VALUE;
        syncPageWidgets();
    }

    private void onSearchChanged(String text) {
        searchDraft = text == null ? "" : text;
        searchText = searchDraft.trim().toLowerCase(Locale.ROOT);
    }

    private void clearSearch() {
        searchDraft = "";
        searchText = "";
        if (searchField != null) searchField.setText("");
    }

    private void jumpToPage() {
        if (pageField == null) return;
        try {
            int requested = Integer.parseInt(pageField.getText().trim());
            pageField.setFocused2(false);
            ModNetwork.sendSetPage(Math.max(0, requested - 1));
        } catch (NumberFormatException ignored) {
        }
    }

    /** 服务端翻页后同步页码输入框；用户正在输入时不抢焦点里的内容。 */
    private void syncPageWidgets() {
        int page = storage.page();
        if (page == syncedPage) return;
        syncedPage = page;
        pageLabel = new TranslationTextComponent("gui.loliPage", page + 1, totalPageText()).getString();
        if (pageField != null && !pageField.isFocused()) {
            pageField.setText(String.valueOf(page + 1));
        }
    }

    private String totalPageText() {
        int total = 1;
        try {
            total = Math.max(1, com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.pageCount(storage.pickaxe()));
        } catch (Throwable ignored) {
        }
        return total > 9999 ? "∞" : String.valueOf(total);
    }

    @Override
    public void tick() {
        super.tick();
        syncPageWidgets();
    }

    @Override
    public void onClose() {
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.info("[储物室] 界面 onClose/removed 被调用，调用栈：");
        new Exception("storage-removed").printStackTrace();
        super.onClose();
    }

    @Override
    public void closeScreen() {
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.info("[储物室] 界面 closeScreen 被调用");
        super.closeScreen();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------
    // 输入
    // ------------------------------------------------------------------

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257) { // Enter
            if (pageField != null && pageField.isFocused()) {
                jumpToPage();
                return true;
            }
            if (searchField != null && searchField.isFocused()) {
                searchField.setFocused2(false);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 搜索态下被压暗的格子不接受点击，避免点到「看不见」的物品。
        if (!searchText.isEmpty()) {
            Slot slot = slotUnderMouse(mouseX, mouseY);
            if (slot != null && slot.slotNumber < SLOTS && !matches(slot.slotNumber)) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 只找储物格；玩家背包格由原版处理。 */
    private Slot slotUnderMouse(double mouseX, double mouseY) {
        for (int index = 0; index < SLOTS; index++) {
            Slot slot = storage.getSlot(index);
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return slot;
        }
        return null;
    }

    // ------------------------------------------------------------------
    // 绘制
    // ------------------------------------------------------------------

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrixStack, float partialTick, int mouseX, int mouseY) {
        int barTop = guiTop - TOP_BAR_HEIGHT;
        GuiCompat.fill(matrixStack, guiLeft, barTop, guiLeft + xSize, guiTop - 2, 0xFFC6C6C6);
        GuiCompat.fill(matrixStack, guiLeft, barTop, guiLeft + xSize, barTop + 1, 0xFFFFFFFF);
        GuiCompat.fill(matrixStack, guiLeft, guiTop - 3, guiLeft + xSize, guiTop - 2, 0xFF555555);
        GuiCompat.blit(matrixStack, TEXTURE, guiLeft, guiTop, 0, 0, 240, 256);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrixStack, int mouseX, int mouseY) {
        String title = trim(this.title.getString(), 64);
        GuiCompat.drawString(this.font, matrixStack, title, PANEL_X, 6, 0xFF404040, false);
        GuiCompat.drawString(this.font, matrixStack, pageLabel, PANEL_X, 17, 0xFF404040, false);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        if (!firstRenderLogged) {
            firstRenderLogged = true;
            com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.info("[储物室] 界面首帧渲染");
        }
        syncPageWidgets();
        this.renderBackground(matrixStack);
        super.render(matrixStack, mouseX, mouseY, partialTick);
        renderSpecialSlots(matrixStack);
        renderCounts(matrixStack);
        renderSearchMask(matrixStack);
        renderEmptyHint(matrixStack);
        // 液体/能量格没有 ItemStack，原版 renderHoveredTooltip 不会触发，必须单独画。
        StorageSpecial special = specialUnderMouse(mouseX, mouseY);
        if (special != null) {
            this.func_243308_b(matrixStack, specialTooltip(special), mouseX, mouseY);
        } else {
            this.renderHoveredTooltip(matrixStack, mouseX, mouseY);
        }
    }

    /** 鼠标下的液体/能量格（只认当前页、且格子里没有物品）。 */
    private StorageSpecial specialUnderMouse(int mouseX, int mouseY) {
        for (int index = 0; index < SLOTS; index++) {
            StorageSpecial special = storage.specialAt(index);
            if (special == null || special.page() != storage.page()) continue;
            Slot slot = storage.getSlot(index);
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return special;
        }
        return null;
    }

    /** 特殊格：液体画流体贴图，能量画字母标记。 */
    private void renderSpecialSlots(MatrixStack matrixStack) {
        for (int index = 0; index < SLOTS; index++) {
            StorageSpecial special = storage.specialAt(index);
            if (special == null || special.page() != storage.page()) continue;
            Slot slot = storage.getSlot(index);
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;

            if (special.kind() == StorageSpecial.FLUID) {
                Fluid fluid = fluid(special.id());
                if (fluid == Fluids.EMPTY) continue;
                FluidAttributes attributes = fluid.getAttributes();
                ResourceLocation still = attributes.getStillTexture();
                if (still != null) {
                    TextureAtlasSprite sprite = Minecraft.getInstance()
                            .getAtlasSpriteGetter(PlayerContainer.LOCATION_BLOCKS_TEXTURE).apply(still);
                    int tint = attributes.getColor();
                    float alpha = ((tint >> 24) & 0xFF) / 255.0F;
                    if (alpha <= 0.0F) alpha = 1.0F;
                    RenderSystem.color4f(((tint >> 16) & 0xFF) / 255.0F,
                            ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, alpha);
                    GuiCompat.blitSprite(matrixStack, sprite, x, y, 16, 16);
                    RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
                }
                String amount = shortNumber(special.amount());
                GuiCompat.drawString(this.font, matrixStack, amount,
                        x + 17 - this.font.getStringWidth(amount), y + 9, 0xFFFFFFFF, true);
            } else {
                GuiCompat.fill(matrixStack, x, y, x + 16, y + 16, 0xFF202830);
                GuiCompat.drawCenteredString(this.font, matrixStack, "FE", x + 8, y + 4, 0xFF9FD8FF);
            }
        }
    }

    /** 真实数量画在右下角；太长时等比缩小，保证不越出格子。 */
    private void renderCounts(MatrixStack matrixStack) {
        for (int index = 0; index < SLOTS; index++) {
            Slot slot = storage.getSlot(index);
            ItemStack stack = slot.getStack();
            if (stack.isEmpty() || !matches(index)) continue;
            BigInteger count = storage.virtualCount(index);
            if (count.compareTo(BigInteger.ONE) <= 0) continue;

            String text = countText(index, count);
            int width = countWidth[index];
            float scale = width > 18 ? 18.0F / width : 1.0F;
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;
            matrixStack.push();
            matrixStack.translate(x + 17 - width * scale, y + 9 + (1.0F - scale) * 9.0F, 300.0D);
            matrixStack.scale(scale, scale, 1.0F);
            GuiCompat.drawString(this.font, matrixStack, text, 0, 0, 0xFFFFFFFF, true);
            matrixStack.pop();
        }
    }

    private void renderSearchMask(MatrixStack matrixStack) {
        if (searchText.isEmpty()) return;
        for (int index = 0; index < SLOTS; index++) {
            Slot slot = storage.getSlot(index);
            if (slot.getStack().isEmpty() || matches(index)) continue;
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;
            GuiCompat.fill(matrixStack, x, y, x + 16, y + 16, 0xE0101010);
        }
    }

    private void renderEmptyHint(MatrixStack matrixStack) {
        if (searchText.isEmpty() || hasMatch()) return;
        String hint = "没有匹配的物品";
        GuiCompat.drawCenteredString(this.font, matrixStack, hint,
                guiLeft + 84, guiTop + 84, 0xFFE0E0E0);
    }

    private boolean hasMatch() {
        for (int index = 0; index < SLOTS; index++) {
            if (!storage.getSlot(index).getStack().isEmpty() && matches(index)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // 搜索
    // ------------------------------------------------------------------

    private boolean matches(int index) {
        if (searchText.isEmpty()) return true;
        if (index < 0 || index >= SLOTS) return true;
        ItemStack stack = storage.getSlot(index).getStack();
        if (stack.isEmpty()) return false;
        return cachedName(index, stack).contains(searchText);
    }

    private String cachedName(int index, ItemStack stack) {
        ItemStack cached = nameSource[index];
        if (cached != null && !cached.isEmpty()
                && ItemStack.areItemsEqual(cached, stack)
                && ItemStack.areItemStackTagsEqual(cached, stack)
                && nameText[index] != null) {
            return nameText[index];
        }
        String name = stack.getDisplayName().getString().toLowerCase(Locale.ROOT);
        nameSource[index] = stack.copy();
        nameText[index] = name;
        return name;
    }

    // ------------------------------------------------------------------
    // 数量文本 / 悬浮提示
    // ------------------------------------------------------------------

    private String countText(int index, BigInteger count) {
        if (count == countValue[index] && countText[index] != null) return countText[index];
        String text = formatCount(count);
        countValue[index] = count;
        countText[index] = text;
        countWidth[index] = this.font.getStringWidth(text);
        return text;
    }

    /** 小于一万直接显示；更大的数字用科学记数法。 */
    private static String formatCount(BigInteger value) {
        if (value == null) return "0";
        if (value.compareTo(BigInteger.valueOf(10000)) < 0) return value.toString();
        int exponent = value.toString().length() - 1;
        double mantissa = value.doubleValue() / Math.pow(10.0D, exponent);
        return String.format(Locale.ROOT, "%.2fE%d", mantissa, exponent);
    }

    private static String shortNumber(String raw) {
        if (raw == null) return "0";
        try {
            return formatCount(new BigInteger(raw));
        } catch (NumberFormatException ignored) {
            return raw;
        }
    }

    @Override
    public List<ITextComponent> getTooltipFromItem(ItemStack stack) {
        Slot slot = this.hoveredSlot;
        if (slot == null || slot.slotNumber >= SLOTS) return super.getTooltipFromItem(stack);

        StorageSpecial special = storage.specialAt(slot.slotNumber);
        if (special != null) return specialTooltip(special);
        if (!matches(slot.slotNumber)) return Collections.emptyList();

        BigInteger real = storage.virtualCount(slot.slotNumber);
        if (real.compareTo(BigInteger.valueOf(Math.max(1, stack.getCount()))) <= 0) {
            return super.getTooltipFromItem(stack);
        }
        List<ITextComponent> lines = super.getTooltipFromItem(
                com.anotherstar.lolipickaxe.core.StackCounts.withCount(stack, 1));
        lines.add(new TranslationTextComponent("tooltip.lolipickaxe.real_count", formatCount(real))
                .mergeStyle(TextFormatting.AQUA));
        return lines;
    }

    private List<ITextComponent> specialTooltip(StorageSpecial special) {
        List<ITextComponent> lines = new ArrayList<>();
        if (special.kind() == StorageSpecial.FLUID) {
            Fluid fluid = fluid(special.id());
            if (fluid != Fluids.EMPTY) {
                FluidStack fluidStack = new FluidStack(fluid, 1);
                lines.add(fluidStack.getDisplayName());
                lines.add(fluid.getAttributes().getDisplayName(fluidStack));
                lines.add(new StringTextComponent("储量：" + shortNumber(special.amount()) + " / "
                        + LoliFluidContainer.capacity() + " mB"));
                lines.add(new TranslationTextComponent("tooltip.lolipickaxe.fluid_bucket"));
                return lines;
            }
        }
        lines.add(new StringTextComponent(special.name()));
        lines.add(new StringTextComponent("含量：" + special.amount()));
        return lines;
    }

    private Fluid fluid(String id) {
        if (id == null) return Fluids.EMPTY;
        Fluid cached = fluidCache.get(id);
        if (cached != null) return cached;
        Fluid resolved = LoliFluidStorage.byKey(id);
        if (resolved != Fluids.EMPTY) fluidCache.put(id, resolved);
        return resolved;
    }

    private String trim(String text, int maxWidth) {
        if (text == null) return "";
        if (this.font.getStringWidth(text) <= maxWidth) return text;
        return this.font.trimStringToWidth(text, Math.max(0, maxWidth - 6)) + "…";
    }
}
