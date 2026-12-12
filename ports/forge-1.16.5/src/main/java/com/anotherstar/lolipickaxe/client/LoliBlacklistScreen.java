package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.PlayerInventory;

public class LoliBlacklistScreen extends ContainerScreen<LoliBlacklistMenu> {

    /** 1.16.5 的 ContainerScreen 字段名是 container；保留 menu 别名让其余代码不变。 */
    private final LoliBlacklistMenu menu;

    /** 贴图位置固定，做成静态常量，避免每帧 new ResourceLocation。 */
    private static final ResourceLocation TEXTURE = new ResourceLocation("lolipickaxe",
            "textures/gui/container/loli_pickaxe_container_blacklist.png");

    public LoliBlacklistScreen(LoliBlacklistMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.menu = this.container;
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
        this.renderHoveredTooltip(matrixStack, mouseX, mouseY);
    }
}
