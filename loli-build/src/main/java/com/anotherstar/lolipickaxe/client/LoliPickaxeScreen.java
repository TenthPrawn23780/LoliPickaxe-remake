package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 储藏室：与原版一致 240x256 贴图、9x9 储藏格与右上角翻页按钮。 */
public class LoliPickaxeScreen extends AbstractContainerScreen<LoliPickaxeMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("lolipickaxe", "textures/gui/container/loli_pickaxe_container.png");

    private EditBox searchField;
    private EditBox pageField;
    private String search = "";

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
        searchField.setResponder(text -> {
            search = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
            ModNetwork.sendSearch(text == null ? "" : text);
        });
        addRenderableWidget(searchField);

        pageField = new EditBox(this.font, leftPos + 148, topPos - 18, 38, 16,
                Component.translatable("gui.lolipickaxe.page"));
        pageField.setMaxLength(6);
        pageField.setValue(String.valueOf(menu.page() + 1));
        addRenderableWidget(pageField);
        addRenderableWidget(Button.builder(Component.translatable("gui.lolipickaxe.go"), b -> {
            try {
                ModNetwork.sendSetPage(Math.max(0, Integer.parseInt(pageField.getValue().trim()) - 1));
            } catch (NumberFormatException ignored) {
            }
        }).bounds(leftPos + 190, topPos - 20, 42, 18).build());
    }

    private boolean matches(Slot slot) {
        if (slot == null || slot.index >= LoliPickaxeMenu.STORAGE_SLOTS) return true;
        if (search.isEmpty()) return true;
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return false;
        return stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(search);
    }


    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, 240, 256);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 173, 8, 0xFF404040, false);
        Component page = Component.literal(String.valueOf(menu.page() + 1));
        graphics.drawCenteredString(this.font, page, 203, 27, 0xFF404040);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 渲染期间把储藏格显示为 1 个，让原版不再画 127；真实数量由本类单独绘制一次。
        menu.setRenderCountOne(true);
        try {
            this.renderBackground(graphics);
            super.render(graphics, mouseX, mouseY, partialTick);
            renderFluidSlots(graphics);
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
            Slot slot = menu.getSlot(index);
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return special;
        }
        return null;
    }

    private java.util.List<Component> specialTooltip(com.anotherstar.lolipickaxe.storage.StorageSpecial special) {
        if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
            var fluid = com.anotherstar.lolipickaxe.storage.LoliFluidStorage.byKey(special.id());
            if (fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
                return java.util.List.of(
                        new net.minecraftforge.fluids.FluidStack(fluid, 1).getDisplayName(),
                        fluid.getFluidType().getDescription(),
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
        return java.util.List.of(
                Component.literal(special.name()),
                Component.literal("含量：" + special.amount() + unit));
    }

    private void renderSearchMask(GuiGraphics graphics) {
        if (search.isEmpty()) return;
        for (int i = 0; i < LoliPickaxeMenu.STORAGE_SLOTS; i++) {
            Slot slot = menu.getSlot(i);
            if (!slot.getItem().isEmpty() && !matches(slot)) {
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
            Slot slot = menu.getSlot(slotIndex);
            int x = leftPos + slot.x;
            int y = topPos + slot.y;

            if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
                var fluid = com.anotherstar.lolipickaxe.storage.LoliFluidStorage.byKey(special.id());
                if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) continue;
                IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid);
                var still = ext.getStillTexture();
                if (still != null) {
                    TextureAtlasSprite sprite = net.minecraft.client.Minecraft.getInstance()
                            .getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
                    int tint = ext.getTintColor();
                    float a = ((tint >> 24) & 0xFF) / 255.0F;
                    if (a <= 0.0F) a = 1.0F;
                    RenderSystem.setShaderColor(((tint >> 16) & 0xFF) / 255.0F,
                            ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, a);
                    graphics.blit(x, y, 0, 16, 16, sprite);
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
            if (slot.getItem().isEmpty() || !matches(slot)) continue;
            BigInteger count = menu.virtualCount(i);
            if (count.compareTo(BigInteger.ONE) <= 0) continue;

            String text = format(count);
            int width = this.font.width(text);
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

    /**
     * 原版 ItemStack 的 Count 是 byte，储藏格最多只能同步 127，
     * ProjectE 会按 127 计算“整组 EMC”。这里改为按真实 BigInteger 数量显示总价。
     */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        Slot slot = this.hoveredSlot;
        if (slot != null && slot.index < LoliPickaxeMenu.STORAGE_SLOTS) {
            var special = menu.specialAt(slot.index);
            if (special != null) {
                String amount = special.amount();
                if (special.kind() == com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID) {
                    var fluid = com.anotherstar.lolipickaxe.storage.LoliFluidStorage.byKey(special.id());
                    if (fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
                        return List.of(
                                new net.minecraftforge.fluids.FluidStack(fluid, 1).getDisplayName(),
                                fluid.getFluidType().getDescription(),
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
        if (!matches(slot)) return List.of();
        BigInteger real = menu.virtualCount(slot.index);
        if (real.compareTo(BigInteger.valueOf(stack.getCount())) <= 0) {
            return super.getTooltipFromContainerItem(stack);
        }
        ItemStack one = stack.copyWithCount(1);
        List<Component> lines = super.getTooltipFromContainerItem(one);
        lines.add(Component.translatable("tooltip.lolipickaxe.real_count", format(real))
                .withStyle(ChatFormatting.AQUA));
        long unit = projecteValue(one);
        if (unit > 0L) {
            BigInteger total = BigInteger.valueOf(unit).multiply(real);
            lines.add(Component.translatable("tooltip.lolipickaxe.emc_total", formatExact(total))
                    .withStyle(ChatFormatting.YELLOW));
        }
        return lines;
    }

    /** 通过反射读取 ProjectE 的单价，未安装时返回 -1。 */
    private static long projecteValue(ItemStack stack) {
        try {
            Class<?> proxyClass = Class.forName("moze_intel.projecte.api.proxy.IEMCProxy");
            Object proxy = proxyClass.getField("INSTANCE").get(null);
            Method getValue = proxyClass.getMethod("getValue", ItemStack.class);
            return (Long) getValue.invoke(proxy, stack);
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
