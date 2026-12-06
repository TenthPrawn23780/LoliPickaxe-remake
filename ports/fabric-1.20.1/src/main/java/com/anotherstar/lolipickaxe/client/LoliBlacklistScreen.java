package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class LoliBlacklistScreen extends AbstractContainerScreen<LoliBlacklistMenu> {

    public LoliBlacklistScreen(LoliBlacklistMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 256;
        this.inventoryLabelY = 174;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(new net.minecraft.resources.ResourceLocation("lolipickaxe",
                "textures/gui/container/loli_pickaxe_container_blacklist.png"), leftPos, topPos, 0, 0, 176, 256);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
