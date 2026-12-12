package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.PlayerInventory;

public class LoliBlacklistScreen extends ContainerScreen<LoliBlacklistMenu> {

    /** 贴图位置固定，做成静态常量，避免每帧 new ResourceLocation。 */
    private static final ResourceLocation TEXTURE = new ResourceLocation("lolipickaxe",
            "textures/gui/container/loli_pickaxe_container_blacklist.png");

    public LoliBlacklistScreen(LoliBlacklistMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.xSize = 176;
        this.ySize = 256;
        this.inventoryLabelY = 174;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrixStack, float partialTick, int mouseX, int mouseY) {
        GuiCompat.blit(matrixStack, TEXTURE, guiLeft, guiTop, 0, 0, 176, 256);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(matrixStack);
        super.render(matrixStack, mouseX, mouseY, partialTick);
        this.renderTooltip(matrixStack, mouseX, mouseY);
    }
}
