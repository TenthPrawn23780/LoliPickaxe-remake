package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;

/**
 * 萝莉黑名单界面（1.16.5）。
 *
 * <p>9×9 格直接对应萝莉物品的 {@code Blacklist} NBT。这里只负责画背景与一个关闭按钮；
 * 取出/放入的数量规则全部在 {@link LoliBlacklistMenu} 里结算。</p>
 */
public class LoliBlacklistScreen extends ContainerScreen<LoliBlacklistMenu> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("lolipickaxe",
            "textures/gui/container/loli_pickaxe_container_blacklist.png");

    public LoliBlacklistScreen(LoliBlacklistMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.xSize = 176;
        this.ySize = 256;
    }

    @Override
    protected void init() {
        super.init();
        this.guiTop = Math.max(this.guiTop, 24);
        this.children.clear();
        this.buttons.clear();
        addButton(new Button(this.guiLeft + xSize - 42, this.guiTop - 20, 42, 18,
                new StringTextComponent("关闭"), button -> closeScreen()));
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrixStack, float partialTick, int mouseX, int mouseY) {
        GuiCompat.fill(matrixStack, guiLeft + xSize - 44, guiTop - 22, guiLeft + xSize, guiTop - 2, 0xFFC6C6C6);
        GuiCompat.fill(matrixStack, guiLeft + xSize - 44, guiTop - 22, guiLeft + xSize, guiTop - 21, 0xFFFFFFFF);
        GuiCompat.blit(matrixStack, TEXTURE, guiLeft, guiTop, 0, 0, 176, 256);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(matrixStack);
        super.render(matrixStack, mouseX, mouseY, partialTick);
        this.renderHoveredTooltip(matrixStack, mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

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
