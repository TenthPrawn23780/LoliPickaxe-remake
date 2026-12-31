package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.List;
import java.util.Locale;

/** 储藏室：与原版一致 240x256 贴图、9x9 储藏格与右上角翻页按钮。 */
public class LoliPickaxeScreen extends AbstractContainerScreen<LoliPickaxeMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("lolipickaxe", "textures/gui/container/loli_pickaxe_container.png");

    private EditBox searchField;
    private EditBox pageField;
    /** 归一化后的搜索词，用于名称匹配。 */
    private String search = "";
    /** 输入框里的原始文本，重新 init 时原样恢复。 */
    private String searchInput = "";

    /** 页码输入框上次同步到的页码；-1 表示尚未同步。 */
    private int syncedPage = -1;
    /** 标题栏页码文案缓存，只在页码变化时重建。 */
    private int labelPage = -1;
    private Component pageLabel = Component.empty();

    /** 数量文本缓存：BigInteger 不变时不再每帧 format。 */
    private final BigInteger[] countValues = new BigInteger[LoliPickaxeMenu.STORAGE_SLOTS];
    private final String[] countTexts = new String[LoliPickaxeMenu.STORAGE_SLOTS];
    private final int[] countWidths = new int[LoliPickaxeMenu.STORAGE_SLOTS];

    /** EMC 总计文本缓存：真实数量与单价不变时不再每帧格式化大整数。 */
    private final BigInteger[] emcValues = new BigInteger[LoliPickaxeMenu.STORAGE_SLOTS];
    private final long[] emcUnits = new long[LoliPickaxeMenu.STORAGE_SLOTS];
    private final String[] emcTexts = new String[LoliPickaxeMenu.STORAGE_SLOTS];

    /** 液体 id → Fluid 缓存，避免每帧新建 ResourceLocation。 */
    private final java.util.Map<String, net.minecraft.world.level.material.Fluid> fluidCache = new java.util.HashMap<>();

    public LoliPickaxeScreen(LoliPickaxeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 240;
        this.imageHeight = 256;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        addRenderableWidget(Button.builder(Component.literal("<"), b -> ModNetwork.sendChangePage(-1))
                .bounds(leftPos + 173, topPos + 22, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> ModNetwork.sendChangePage(1))
                .bounds(leftPos + 213, topPos + 22, 20, 20).build());

        searchField = new EditBox(this.font, leftPos + 8, topPos - 18, 110, 16,
                Component.translatable("gui.lolipickaxe.search"));
        searchField.setMaxLength(48);
        searchField.setHint(Component.translatable("gui.lolipickaxe.search"));
        // 窗口尺寸变化会重新 init，先把已有搜索词放回去再装 responder，避免清空或重复发包。
        searchField.setValue(searchInput);
        searchField.setResponder(text -> {
            searchInput = text == null ? "" : text;
            search = searchInput.trim().toLowerCase(Locale.ROOT);
            ModNetwork.sendSearch(searchInput);
        });
        addRenderableWidget(searchField);

        pageField = new EditBox(this.font, leftPos + 148, topPos - 18, 38, 16,
                Component.translatable("gui.lolipickaxe.page"));
        pageField.setMaxLength(6);
        pageField.setValue(String.valueOf(menu.page() + 1));
        syncedPage = menu.page();
        addRenderableWidget(pageField);
        addRenderableWidget(Button.builder(Component.translatable("gui.lolipickaxe.go"), b -> {
            try {
                ModNetwork.sendSetPage(Math.max(0, Integer.parseInt(pageField.getValue().trim()) - 1));
            } catch (NumberFormatException ignored) {
            }
        }).bounds(leftPos + 190, topPos - 20, 42, 18).build());
    }

    /** 搜索匹配：直接复用调用方已经取到的 ItemStack，避免再触发一次 Slot.getItem 的复制。 */
    private boolean matches(int index, ItemStack stack) {
        if (index >= LoliPickaxeMenu.STORAGE_SLOTS) return true;
        if (search.isEmpty()) return true;
        if (stack.isEmpty()) return false;
        return stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(search);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        syncPageField();
    }

    /** 服务端翻页后同步页码输入框；用户正在输入时不抢焦点里的内容。 */
    private void syncPageField() {
        if (pageField == null) return;
        int page = menu.page();
        if (page == syncedPage) return;
        if (pageField.isFocused()) return;
        syncedPage = page;
        pageField.setValue(String.valueOf(page + 1));
    }

    /** 只认当前页的特殊条目；菜单侧已按页过滤，界面侧再兜底一次，避免翻页瞬间画出幽灵格。 */
    private com.anotherstar.lolipickaxe.storage.StorageSpecial specialAt(int slot) {
        var special = menu.specialAt(slot);
        return special != null && special.page() == menu.page() ? special : null;
    }

    /** 液体查表按 id 缓存：LoliFluidStorage.byKey 每次都新建 ResourceLocation。 */
    private net.minecraft.world.level.material.Fluid fluid(String id) {
        return fluidCache.computeIfAbsent(id, com.anotherstar.lolipickaxe.storage.LoliFluidStorage::byKey);
    }


    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(RenderType::guiTextured, TEXTURE, leftPos, topPos, 0.0F, 0.0F, 240, 256, 256, 256);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 173, 8, 0xFF404040, false);
        int page = menu.page();
        if (labelPage != page) {
            labelPage = page;
            pageLabel = Component.literal(String.valueOf(page + 1));
        }
        graphics.drawCenteredString(this.font, pageLabel, 203, 27, 0xFF404040);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 与 1.20.1 源本一致：背景只画半透明渐变底，不做 1.21 的世界模糊；面板贴图仍由 renderBg 绘制。
        graphics.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);
        this.renderBg(graphics, partialTick, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // tick 之外再兜底一次：页码同步只做一次 int 比较，不会带来额外开销。
        syncPageField();
        // 渲染期间把储藏格显示为 1 个，让原版不再画 127；真实数量由本类单独绘制一次。
        menu.setRenderCountOne(true);
        try {
            super.render(graphics, mouseX, mouseY, partialTick);
            renderFluidSlots(graphics);
            renderSearchMask(graphics);
            this.renderCounts(graphics);
            var hovered = specialUnderMouse(mouseX, mouseY);
            if (hovered != null) {
                graphics.renderComponentTooltip(this.font, specialTooltip(hovered), mouseX, mouseY);
            } else {
                this.renderTooltip(graphics, mouseX, mouseY);
            }
        } finally {
            menu.setRenderCountOne(false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var special = specialUnderMouse((int) mouseX, (int) mouseY);
        if (special != null) {
            ModNetwork.sendSpecialClick(special.slot(), button);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private com.anotherstar.lolipickaxe.storage.StorageSpecial specialUnderMouse(int mouseX, int mouseY) {
        for (var special : menu.specials()) {
            int index = special.slot();
            if (index < 0 || index >= LoliPickaxeMenu.STORAGE_SLOTS) continue;
            if (special.page() != menu.page()) continue;
            Slot slot = menu.getSlot(index);
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return special;
        }
        return null;
    }

    private List<Component> specialTooltip(com.anotherstar.lolipickaxe.storage.StorageSpecial special) {
        if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
            var fluid = fluid(special.id());
            if (fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
                return List.of(
                        fluidName(fluid),
                        fluidName(fluid),
                        Component.literal("储量：" + special.amount() + " / "
                                + com.anotherstar.lolipickaxe.storage.LoliFluidContainer.capacity() + " mB"),
                        Component.translatable("tooltip.lolipickaxe.fluid_bucket"));
            }
        }
        String unit = switch (special.kind()) {
            case com.anotherstar.lolipickaxe.storage.StorageSpecial.GAS -> " mB";
            case com.anotherstar.lolipickaxe.storage.StorageSpecial.HEAT -> " J";
            default -> "";
        };
        return List.of(
                Component.literal(special.name()),
                Component.literal("含量：" + special.amount() + unit));
    }

    /**
     * 液体显示名。1.21.1 原版没有 Forge 的 FluidType，用流体对应的桶物品名代替
     * （水 → “水桶”），语义与 1.20.1 的 FluidStack#getDisplayName 一致。
     */
    private static Component fluidName(net.minecraft.world.level.material.Fluid fluid) {
        net.minecraft.world.item.Item bucket = fluid.getBucket();
        if (bucket == null || bucket == net.minecraft.world.item.Items.AIR) {
            return Component.literal(String.valueOf(
                    net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid)));
        }
        return new ItemStack(bucket).getHoverName();
    }

    private void renderSearchMask(GuiGraphics graphics) {
        if (search.isEmpty()) return;
        for (int i = 0; i < LoliPickaxeMenu.STORAGE_SLOTS; i++) {
            Slot slot = menu.getSlot(i);
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && !matches(i, stack)) {
                graphics.fill(leftPos + slot.x, topPos + slot.y,
                        leftPos + slot.x + 16, topPos + slot.y + 16, 0xE6000000);
            }
        }
    }

    /** 特殊条目与物品共用 81 格：液体画纹理，气体/热量/能量画字母符号。 */
    private void renderFluidSlots(GuiGraphics graphics) {
        for (var special : menu.specials()) {
            int slotIndex = special.slot();
            if (slotIndex < 0 || slotIndex >= LoliPickaxeMenu.STORAGE_SLOTS) continue;
            if (special.page() != menu.page()) continue;
            Slot slot = menu.getSlot(slotIndex);
            int x = leftPos + slot.x;
            int y = topPos + slot.y;

            if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
                var fluid = fluid(special.id());
                if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) continue;
                // 1.21 的 Fluid 没有 getStillTexture；用原版约定的 textures/block/<path>_still 路径。
                ResourceLocation still = ResourceLocation.fromNamespaceAndPath(
                        net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).getNamespace(),
                        "block/" + net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).getPath() + "_still");
                if (still != null) {
                    TextureAtlasSprite sprite = net.minecraft.client.Minecraft.getInstance()
                            .getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).apply(still);
                    // 原版没有 IClientFluidTypeExtensions；水和岩浆直接用原版染色常量。
                    if (fluid == net.minecraft.world.level.material.Fluids.WATER) {
                        RenderSystem.setShaderColor(0.247F, 0.463F, 0.894F, 1.0F);
                    } else {
                        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                    }
                    // 1.21.4：贴图集精灵改用 blitSprite。
                    graphics.blitSprite(RenderType::guiTextured, sprite, x, y, 16, 16);
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                }
            } else {
                String symbol = switch (special.kind()) {
                    case com.anotherstar.lolipickaxe.storage.StorageSpecial.GAS -> "气";
                    case com.anotherstar.lolipickaxe.storage.StorageSpecial.HEAT -> "热";
                    default -> "FE";
                };
                graphics.fill(x, y, x + 16, y + 16, 0xFF2A2A2A);
                graphics.drawCenteredString(this.font, symbol, x + 8, y + 4, 0xFFB0E0FF);
            }
        }
    }

    /** 直接在储藏格右下角绘制真实数量，长数字自动缩小以保持在格子内。 */
    private void renderCounts(GuiGraphics graphics) {
        for (int i = 0; i < LoliPickaxeMenu.STORAGE_SLOTS; i++) {
            Slot slot = menu.getSlot(i);
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !matches(i, stack)) continue;
            BigInteger count = menu.virtualCount(i);
            if (count.compareTo(BigInteger.ONE) <= 0) continue;

            String text = countText(i, count);
            int width = countWidths[i];
            // 短数字与原版同大小；长数字（科学记数法）等比缩小，避免重叠和溢出。
            float scale = width > 20 ? 20.0F / width : 1.0F;
            int x = leftPos + slot.x;
            int y = topPos + slot.y;

            graphics.pose().pushPose();
            graphics.pose().translate(x + 17 - width * scale, y + 9 + (1.0F - scale) * 9.0F, 300.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(this.font, text, 0, 0, 0xFFFFFFFF, true);
            graphics.pose().popPose();
        }
    }

    /** 数量文本按 BigInteger 实例缓存：数量没变时不再每帧 toString/format。 */
    private String countText(int slot, BigInteger count) {
        if (count == countValues[slot] && countTexts[slot] != null) return countTexts[slot];
        String text = format(count);
        countValues[slot] = count;
        countTexts[slot] = text;
        countWidths[slot] = this.font.width(text);
        return text;
    }

    /**
     * 原版 ItemStack 的 Count 是 byte，储藏格最多只能同步 127，
     * ProjectE 会按 127 计算“整组 EMC”。这里改为按真实 BigInteger 数量显示总价。
     */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        Slot slot = this.hoveredSlot;
        if (slot != null && slot.index < LoliPickaxeMenu.STORAGE_SLOTS) {
            var special = specialAt(slot.index);
            if (special != null) {
                String amount = special.amount();
                if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
                    var fluid = fluid(special.id());
                    if (fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
                        return List.of(
                                fluidName(fluid),
                                fluidName(fluid),
                                Component.literal("储量：" + amount + " / "
                                        + com.anotherstar.lolipickaxe.storage.LoliFluidContainer.capacity() + " mB"),
                                Component.translatable("tooltip.lolipickaxe.fluid_bucket"));
                    }
                }
                String unit = switch (special.kind()) {
                    case com.anotherstar.lolipickaxe.storage.StorageSpecial.GAS -> " mB";
                    case com.anotherstar.lolipickaxe.storage.StorageSpecial.HEAT -> " J";
                    default -> "";
                };
                return List.of(
                        Component.literal(special.name()),
                        Component.literal("含量：" + amount + unit));
            }
        }
        if (slot == null || slot.index >= LoliPickaxeMenu.STORAGE_SLOTS || stack.isEmpty()) {
            return super.getTooltipFromContainerItem(stack);
        }
        if (!matches(slot.index, stack)) return List.of();
        BigInteger real = menu.virtualCount(slot.index);
        if (real.compareTo(BigInteger.valueOf(stack.getCount())) <= 0) {
            return super.getTooltipFromContainerItem(stack);
        }
        ItemStack one = stack.copyWithCount(1);
        List<Component> lines = super.getTooltipFromContainerItem(one);
        lines.add(Component.translatable("tooltip.lolipickaxe.real_count", countText(slot.index, real))
                .withStyle(ChatFormatting.AQUA));
        long unit = projecteValue(one);
        if (unit > 0L) {
            lines.add(Component.translatable("tooltip.lolipickaxe.emc_total", emcTotalText(slot.index, real, unit))
                    .withStyle(ChatFormatting.YELLOW));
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
