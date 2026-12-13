package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.PasswordWorkbenchMenu;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.PlayerInventory;

public class PasswordWorkbenchScreen extends ContainerScreen<PasswordWorkbenchMenu> {

    /** 1.16.5 的 ContainerScreen 字段名是 container；保留 menu 别名让其余代码不变。 */
    private final PasswordWorkbenchMenu menu;

    /** 贴图位置固定，做成静态常量，避免每帧 new ResourceLocation。 */
    private static final ResourceLocation TEXTURE = new ResourceLocation("lolipickaxe",
            "textures/gui/container/password_crafting_table.png");

    public PasswordWorkbenchScreen(PasswordWorkbenchMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
        this.menu = this.container;
        this.xSize = 176;
        this.ySize = 166;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrixStack, float partialTick, int mouseX, int mouseY) {
        GuiCompat.blit(matrixStack, TEXTURE, guiLeft, guiTop, 0, 0, 176, 166);
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(matrixStack);
        super.render(matrixStack, mouseX, mouseY, partialTick);
        this.renderHoveredTooltip(matrixStack, mouseX, mouseY);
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
