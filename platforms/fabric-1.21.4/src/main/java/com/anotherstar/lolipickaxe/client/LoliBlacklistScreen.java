package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class LoliBlacklistScreen extends AbstractContainerScreen<LoliBlacklistMenu> {

    /** 贴图位置固定，做成静态常量，避免每帧 new ResourceLocation。 */
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("lolipickaxe",
            "textures/gui/container/loli_pickaxe_container_blacklist.png");

    public LoliBlacklistScreen(LoliBlacklistMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 256;
        this.inventoryLabelY = 174;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(RenderType::guiTextured, TEXTURE, leftPos, topPos, 0.0F, 0.0F, 176, 256, 256, 256);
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
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
