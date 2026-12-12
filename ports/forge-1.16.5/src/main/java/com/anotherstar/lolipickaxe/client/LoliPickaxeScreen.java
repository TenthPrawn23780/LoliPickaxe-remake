package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.util.text.TextFormatting;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.inventory.container.PlayerContainer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 储藏室：与原版一致 240x256 贴图、9x9 储藏格与右上角翻页按钮。 */
public class LoliPickaxeScreen extends ContainerScreen<LoliPickaxeMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("lolipickaxe", "textures/gui/container/loli_pickaxe_container.png");

    /** 1.16.5 的 ContainerScreen 字段名是 container；保留 menu 别名让其余代码不变。 */
    private final LoliPickaxeMenu menu;

    private TextFieldWidget searchField;
    private TextFieldWidget pageField;
    /** 归一化后的搜索词，用于名称匹配。 */
    private String search = "";
    /** 输入框里的原始文本，重新 init 时原样恢复。 */
    private String searchInput = "";

    /** 页码输入框上次同步到的页码；-1 表示尚未同步。 */
    private int syncedPage = -1;
    /** 标题栏页码文案缓存，只在页码变化时重建。 */
    private int labelPage = -1;
    private ITextComponent pageLabel = StringTextComponent.EMPTY;

    /** 数量文本缓存：BigInteger 不变时不再每帧 format。 */
    private final BigInteger[] countValues = new BigInteger[LoliPickaxeMenu.STORAGE_SLOTS];
    private final String[] countTexts = new String[LoliPickaxeMenu.STORAGE_SLOTS];
    private final int[] countWidths = new int[LoliPickaxeMenu.STORAGE_SLOTS];

    /** EMC 总计文本缓存：真实数量与单价不变时不再每帧格式化大整数。 */
    private final BigInteger[] emcValues = new BigInteger[LoliPickaxeMenu.STORAGE_SLOTS];
    private final long[] emcUnits = new long[LoliPickaxeMenu.STORAGE_SLOTS];
    private final String[] emcTexts = new String[LoliPickaxeMenu.STORAGE_SLOTS];

    /** 液体 id → Fluid 缓存，避免每帧新建 ResourceLocation。 */
    private final java.util.Map<String, net.minecraft.fluid.Fluid> fluidCache = new java.util.HashMap<>();

    public LoliPickaxeScreen(LoliPickaxeMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.menu = this.container;
        this.xSize = 240;
        this.ySize = 256;
    }

    @Override
    protected void init() {
        super.init();
        this.children.clear();
        this.buttons.clear();
        // 界面初始化里任何一处出错都不应该让界面打不开：整段兜底。
        try {
            buildWidgets();
        } catch (Throwable t) {
            com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.error("[LoliPickaxe] 储物室界面初始化失败", t);
        }
    }

    private void buildWidgets() {
        addButton(new Button(guiLeft + 173, guiTop + 22, 20, 20,
                new StringTextComponent("<"), b -> ModNetwork.sendChangePage(-1)));
        addButton(new Button(guiLeft + 213, guiTop + 22, 20, 20,
                new StringTextComponent(">"), b -> ModNetwork.sendChangePage(1)));

        searchField = new TextFieldWidget(this.font, guiLeft + 8, guiTop - 18, 110, 16,
                new TranslationTextComponent("gui.lolipickaxe.search"));
        searchField.setMaxStringLength(48);
        searchField.setSuggestion(new TranslationTextComponent("gui.lolipickaxe.search").getString());
        // 窗口尺寸变化会重新 init，先把已有搜索词放回去再装 responder，避免清空或重复发包。
        searchField.setText(searchInput);
        searchField.setResponder(text -> {
            searchInput = text == null ? "" : text;
            search = searchInput.trim().toLowerCase(Locale.ROOT);
            ModNetwork.sendSearch(searchInput);
        });
        addButton(searchField);

        pageField = new TextFieldWidget(this.font, guiLeft + 148, guiTop - 18, 38, 16,
                new TranslationTextComponent("gui.lolipickaxe.page"));
        pageField.setMaxStringLength(6);
        pageField.setText(String.valueOf(menu.page() + 1));
        syncedPage = menu.page();
        addButton(pageField);
        addButton(new Button(guiLeft + 190, guiTop - 20, 42, 18, new TranslationTextComponent("gui.lolipickaxe.go"), b -> {
            try {
                ModNetwork.sendSetPage(Math.max(0, Integer.parseInt(pageField.getText().trim()) - 1));
            } catch (NumberFormatException ignored) {
            }
        }));
    }

    /** 搜索匹配：直接复用调用方已经取到的 ItemStack，避免再触发一次 Slot.getItem 的复制。 */
    private boolean matches(int index, ItemStack stack) {
        if (index >= LoliPickaxeMenu.STORAGE_SLOTS) return true;
        if (search.isEmpty()) return true;
        if (stack.isEmpty()) return false;
        return stack.getDisplayName().getString().toLowerCase(Locale.ROOT).contains(search);
    }

    @Override
    public void tick() {
        super.tick();
        syncPageField();
    }

    /** 服务端翻页后同步页码输入框；用户正在输入时不抢焦点里的内容。 */
    private void syncPageField() {
        if (pageField == null) return;
        int page = menu.page();
        if (page == syncedPage) return;
        if (pageField.isFocused()) return;
        syncedPage = page;
        pageField.setText(String.valueOf(page + 1));
    }

    /** 只认当前页的特殊条目；菜单侧已按页过滤，界面侧再兜底一次，避免翻页瞬间画出幽灵格。 */
    private com.anotherstar.lolipickaxe.storage.StorageSpecial specialAt(int slot) {
        StorageSpecial special = menu.specialAt(slot);
        return special != null && special.page() == menu.page() ? special : null;
    }

    /** 液体查表按 id 缓存：LoliFluidStorage.byKey 每次都新建 ResourceLocation。 */
    private net.minecraft.fluid.Fluid fluid(String id) {
        return fluidCache.computeIfAbsent(id, com.anotherstar.lolipickaxe.storage.LoliFluidStorage::byKey);
    }


    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrixStack, float partialTick, int mouseX, int mouseY) {
        GuiCompat.blit(matrixStack, TEXTURE, guiLeft, guiTop, 0, 0, 240, 256);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrixStack, int mouseX, int mouseY) {
        GuiCompat.drawString(this.font, matrixStack, this.title, 173, 8, 0xFF404040, false);
        int page = menu.page();
        if (labelPage != page) {
            labelPage = page;
            pageLabel = new StringTextComponent(String.valueOf(page + 1));
        }
        GuiCompat.drawCenteredString(this.font, matrixStack, pageLabel, 203, 27, 0xFF404040);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        // tick 之外再兜底一次：页码同步只做一次 int 比较，不会带来额外开销。
        syncPageField();
        // 渲染期间把储藏格显示为 1 个，让原版不再画 127；真实数量由本类单独绘制一次。
        menu.setRenderCountOne(true);
        try {
            this.renderBackground(matrixStack);
            super.render(matrixStack, mouseX, mouseY, partialTick);
            renderFluidSlots(matrixStack);
            this.renderCounts(matrixStack);
            StorageSpecial hovered = specialUnderMouse(mouseX, mouseY);
            if (hovered != null) {
                this.func_243308_b(matrixStack, specialTooltip(hovered), mouseX, mouseY);
            } else {
                this.renderHoveredTooltip(matrixStack, mouseX, mouseY);
            }
        } finally {
            menu.setRenderCountOne(false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        StorageSpecial special = specialUnderMouse((int) mouseX, (int) mouseY);
        if (special != null) {
            ModNetwork.sendSpecialClick(special.slot(), button);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private com.anotherstar.lolipickaxe.storage.StorageSpecial specialUnderMouse(int mouseX, int mouseY) {
        for (StorageSpecial special : menu.specials()) {
            int index = special.slot();
            if (index < 0 || index >= LoliPickaxeMenu.STORAGE_SLOTS) continue;
            if (special.page() != menu.page()) continue;
            Slot slot = menu.getSlot(index);
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return special;
        }
        return null;
    }

    private java.util.List<ITextComponent> specialTooltip(com.anotherstar.lolipickaxe.storage.StorageSpecial special) {
        if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
            net.minecraft.fluid.Fluid fluid = fluid(special.id());
            if (fluid != net.minecraft.fluid.Fluids.EMPTY) {
                return java.util.Arrays.asList(
                        new net.minecraftforge.fluids.FluidStack(fluid, 1).getDisplayName(),
                        fluid.getAttributes().getDisplayName(new net.minecraftforge.fluids.FluidStack(fluid, 1)),
                        new StringTextComponent("储量：" + special.amount() + " / "
                                + com.anotherstar.lolipickaxe.storage.LoliFluidContainer.capacity() + " mB"),
                        new TranslationTextComponent("tooltip.lolipickaxe.fluid_bucket"));
            }
        }
        String unit = "";
        if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.GAS) {
            unit = " mB";
        } else if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.HEAT) {
            unit = " J";
        }
        return java.util.Arrays.asList(
                new StringTextComponent(special.name()),
                new StringTextComponent("含量：" + special.amount() + unit));
    }

    private void renderSearchMask(MatrixStack matrixStack) {
        if (search.isEmpty()) return;
        for (int i = 0; i < LoliPickaxeMenu.STORAGE_SLOTS; i++) {
            Slot slot = menu.getSlot(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && !matches(i, stack)) {
                GuiCompat.fill(matrixStack, guiLeft + slot.xPos, guiTop + slot.yPos,
                        guiLeft + slot.xPos + 16, guiTop + slot.yPos + 16, 0xE6000000);
            }
        }
    }

    /** 特殊条目与物品共用 81 格：液体画纹理，气体/热量/能量画字母符号。 */
    private void renderFluidSlots(MatrixStack matrixStack) {
        for (StorageSpecial special : menu.specials()) {
            int slotIndex = special.slot();
            if (slotIndex < 0 || slotIndex >= LoliPickaxeMenu.STORAGE_SLOTS) continue;
            if (special.page() != menu.page()) continue;
            Slot slot = menu.getSlot(slotIndex);
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;

            if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
                net.minecraft.fluid.Fluid fluid = fluid(special.id());
                if (fluid == net.minecraft.fluid.Fluids.EMPTY) continue;
                // 1.16.5：流体属性在 IFluidAttributes 上（1.20 的 IClientFluidTypeExtensions 不存在）。
                net.minecraftforge.fluids.FluidAttributes attributes = fluid.getAttributes();
                net.minecraft.util.ResourceLocation still = attributes.getStillTexture();
                if (still != null) {
                    TextureAtlasSprite sprite = net.minecraft.client.Minecraft.getInstance()
                            .getAtlasSpriteGetter(PlayerContainer.LOCATION_BLOCKS_TEXTURE).apply(still);
                    int tint = attributes.getColor();
                    float a = ((tint >> 24) & 0xFF) / 255.0F;
                    if (a <= 0.0F) a = 1.0F;
                    RenderSystem.color4f(((tint >> 16) & 0xFF) / 255.0F,
                            ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, a);
                    GuiCompat.blitSprite(matrixStack, sprite, x, y, 16, 16);
                    RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
                }
            } else {
                String symbol = "FE";
                if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.GAS) {
                    symbol = "气";
                } else if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.HEAT) {
                    symbol = "热";
                }
                GuiCompat.fill(matrixStack, x, y, x + 16, y + 16, 0xFF2A2A2A);
                GuiCompat.drawCenteredString(this.font, matrixStack, symbol, x + 8, y + 4, 0xFFB0E0FF);
            }
        }
    }

    /** 直接在储藏格右下角绘制真实数量，长数字自动缩小以保持在格子内。 */
    private void renderCounts(MatrixStack matrixStack) {
        for (int i = 0; i < LoliPickaxeMenu.STORAGE_SLOTS; i++) {
            Slot slot = menu.getSlot(i);
            ItemStack stack = slot.getStack();
            if (stack.isEmpty() || !matches(i, stack)) continue;
            BigInteger count = menu.virtualCount(i);
            if (count.compareTo(BigInteger.ONE) <= 0) continue;

            String text = countText(i, count);
            int width = countWidths[i];
            // 短数字与原版同大小；长数字（科学记数法）等比缩小，避免重叠和溢出。
            float scale = width > 20 ? 20.0F / width : 1.0F;
            int x = guiLeft + slot.xPos;
            int y = guiTop + slot.yPos;

            matrixStack.push();
            matrixStack.translate(x + 17 - width * scale, y + 9 + (1.0F - scale) * 9.0F, 300.0F);
            matrixStack.scale(scale, scale, 1.0F);
            GuiCompat.drawString(this.font, matrixStack, text, 0, 0, 0xFFFFFFFF, true);
            matrixStack.pop();
        }
    }

    /** 数量文本按 BigInteger 实例缓存：数量没变时不再每帧 toString/format。 */
    private String countText(int slot, BigInteger count) {
        if (count == countValues[slot] && countTexts[slot] != null) return countTexts[slot];
        String text = format(count);
        countValues[slot] = count;
        countTexts[slot] = text;
        countWidths[slot] = this.font.getStringWidth(text);
        return text;
    }

    /**
     * 原版 ItemStack 的 Count 是 byte，储藏格最多只能同步 127，
     * ProjectE 会按 127 计算“整组 EMC”。这里改为按真实 BigInteger 数量显示总价。
     */
    @Override
    public List<ITextComponent> getTooltipFromItem(ItemStack stack) {
        Slot slot = this.hoveredSlot;
        if (slot != null && slot.slotNumber < LoliPickaxeMenu.STORAGE_SLOTS) {
            StorageSpecial special = specialAt(slot.slotNumber);
            if (special != null) {
                String amount = special.amount();
                if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
                    net.minecraft.fluid.Fluid fluid = fluid(special.id());
                    if (fluid != net.minecraft.fluid.Fluids.EMPTY) {
                        return java.util.Arrays.asList(
                                new net.minecraftforge.fluids.FluidStack(fluid, 1).getDisplayName(),
                                fluid.getAttributes().getDisplayName(new net.minecraftforge.fluids.FluidStack(fluid, 1)),
                                new StringTextComponent("储量：" + amount + " / "
                                        + com.anotherstar.lolipickaxe.storage.LoliFluidContainer.capacity() + " mB"),
                                new TranslationTextComponent("tooltip.lolipickaxe.fluid_bucket"));
                    }
                }
                String unit = "";
        if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.GAS) {
            unit = " mB";
        } else if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.HEAT) {
            unit = " J";
        }
                return java.util.Arrays.asList(
                        new StringTextComponent(special.name()),
                        new StringTextComponent("含量：" + amount + unit));
            }
        }
        if (slot == null || slot.slotNumber >= LoliPickaxeMenu.STORAGE_SLOTS || stack.isEmpty()) {
            return super.getTooltipFromItem(stack);
        }
        if (!matches(slot.slotNumber, stack)) return java.util.Collections.<ITextComponent>emptyList();
        BigInteger real = menu.virtualCount(slot.slotNumber);
        if (real.compareTo(BigInteger.valueOf(stack.getCount())) <= 0) {
            return super.getTooltipFromItem(stack);
        }
        ItemStack one = com.anotherstar.lolipickaxe.core.StackCounts.withCount(stack, 1);
        List<ITextComponent> lines = super.getTooltipFromItem(one);
        lines.add(new TranslationTextComponent("tooltip.lolipickaxe.real_count", countText(slot.slotNumber, real))
                .mergeStyle(TextFormatting.AQUA));
        long unit = projecteValue(one);
        if (unit > 0L) {
            lines.add(new TranslationTextComponent("tooltip.lolipickaxe.emc_total", emcTotalText(slot.slotNumber, real, unit))
                    .mergeStyle(TextFormatting.YELLOW));
        }
        return lines;
    }

    /** 同一格的真实数量/单价不变时复用 EMC 总计字符串。 */
    private String emcTotalText(int slot, BigInteger real, long unit) {
        if (real == emcValues[slot] && unit == emcUnits[slot] && emcTexts[slot] != null) {
            return emcTexts[slot];
        }
        String text = formatExact(BigInteger.valueOf(unit).multiply(real));
        emcValues[slot] = real;
        emcUnits[slot] = unit;
        emcTexts[slot] = text;
        return text;
    }

    /** ProjectE 反射句柄只解析一次，避免悬停时每帧 Class.forName。 */
    private static boolean projecteResolved;
    private static Object projecteProxy;
    private static Method projecteGetValue;

    /** 通过反射读取 ProjectE 的单价，未安装时返回 -1。 */
    private static long projecteValue(ItemStack stack) {
        if (!projecteResolved) {
            projecteResolved = true;
            try {
                Class<?> proxyClass = Class.forName("moze_intel.projecte.api.proxy.IEMCProxy");
                projecteProxy = proxyClass.getField("INSTANCE").get(null);
                projecteGetValue = proxyClass.getMethod("getValue", ItemStack.class);
            } catch (Throwable ignored) {
                projecteProxy = null;
                projecteGetValue = null;
            }
        }
        if (projecteProxy == null || projecteGetValue == null) return -1L;
        try {
            return (Long) projecteGetValue.invoke(projecteProxy, stack);
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private static String formatExact(BigInteger value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    /** 小数字正常显示，大数字用科学记数法，例如 9.22E18 / 1.00E100。 */
    private static String format(BigInteger value) {
        if (value.compareTo(BigInteger.valueOf(10000)) < 0) return value.toString();
        int exponent = value.toString().length() - 1;
        double mantissa = value.doubleValue() / Math.pow(10.0D, exponent);
        return String.format(Locale.ROOT, "%.2fE%d", mantissa, exponent);
    }
}
