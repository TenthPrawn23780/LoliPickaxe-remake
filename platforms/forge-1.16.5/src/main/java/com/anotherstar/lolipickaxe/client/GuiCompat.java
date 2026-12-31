package com.anotherstar.lolipickaxe.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;

import java.util.List;

/**
 * 1.20.1 的 {@code GuiGraphics} → 1.16.5 的 {@code MatrixStack} 兼容层。
 *
 * <p>1.16.5 没有 {@code GuiGraphics}：所有绘制都直接把 {@link MatrixStack} 传下去，
 * 文字走 {@link FontRenderer}，贴图走 {@link AbstractGui#blit}。这里把两边的调用形状对齐，
 * 界面代码只改类型名，绘制逻辑与坐标完全不变。</p>
 */
public final class GuiCompat extends AbstractGui {

    /** 画实心矩形（等价 GuiGraphics#fill）。 */
    public static void fill(MatrixStack matrixStack, int x1, int y1, int x2, int y2, int color) {
        AbstractGui.fill(matrixStack, x1, y1, x2, y2, color);
    }

    /** 画字符串（等价 GuiGraphics#drawString）。 */
    public static void drawString(FontRenderer font, MatrixStack matrixStack, String text,
                                  int x, int y, int color, boolean shadow) {
        if (text == null) return;
        if (shadow) {
            font.drawStringWithShadow(matrixStack, text, (float) x, (float) y, color);
        } else {
            font.drawString(matrixStack, text, (float) x, (float) y, color);
        }
    }

    /** 画文本组件（等价 GuiGraphics#drawString 的 Component 重载）。 */
    public static void drawString(FontRenderer font, MatrixStack matrixStack, ITextComponent text,
                                  int x, int y, int color, boolean shadow) {
        if (text == null) return;
        drawString(font, matrixStack, text.getString(), x, y, color, shadow);
    }

    /** 居中画字符串（等价 GuiGraphics#drawCenteredString）。 */
    public static void drawCenteredString(FontRenderer font, MatrixStack matrixStack, String text,
                                          int x, int y, int color) {
        if (text == null) return;
        font.drawStringWithShadow(matrixStack, text, x - font.getStringWidth(text) / 2.0F, (float) y, color);
    }

    /** 居中画文本组件。 */
    public static void drawCenteredString(FontRenderer font, MatrixStack matrixStack, ITextComponent text,
                                          int x, int y, int color) {
        if (text == null) return;
        drawCenteredString(font, matrixStack, text.getString(), x, y, color);
    }

    /** 画贴图（等价 GuiGraphics#blit(ResourceLocation, x, y, u, v, w, h)）。 */
    public static void blit(MatrixStack matrixStack, ResourceLocation texture, int x, int y,
                            int u, int v, int width, int height) {
        Minecraft.getInstance().getTextureManager().bindTexture(texture);
        blit(matrixStack, x, y, u, v, width, height, 256, 256);
    }

    /** 画贴图（带纹理总尺寸，等价 GuiGraphics 的 9 参 blit）。 */
    public static void blit(MatrixStack matrixStack, ResourceLocation texture, int x, int y,
                            int u, int v, int width, int height, int textureWidth, int textureHeight) {
        Minecraft.getInstance().getTextureManager().bindTexture(texture);
        blit(matrixStack, x, y, u, v, width, height, textureWidth, textureHeight);
    }

    /** 画贴图，带纹理总尺寸。1.16.5 原生用 Tessellator 绘制。 */
    public static void blit(MatrixStack matrixStack, int x, int y, int u, int v,
                            int width, int height, int textureWidth, int textureHeight) {
        // 手写 Tessellator 绘制必须自己准备渲染状态，否则会沿用上一步的颜色/混合，
        // 表现为图片发黑、错色或半透明异常（卡册大图尤其明显）。
        com.mojang.blaze3d.systems.RenderSystem.enableTexture();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);

        net.minecraft.util.math.vector.Matrix4f m = matrixStack.getLast().getMatrix();
        float u1 = u / (float) textureWidth;
        float u2 = (u + width) / (float) textureWidth;
        float v1 = v / (float) textureHeight;
        float v2 = (v + height) / (float) textureHeight;
        net.minecraft.client.renderer.BufferBuilder buffer =
                net.minecraft.client.renderer.Tessellator.getInstance().getBuffer();
        buffer.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX);
        buffer.pos(m, x, y + height, 0.0F).tex(u1, v2).endVertex();
        buffer.pos(m, x + width, y + height, 0.0F).tex(u2, v2).endVertex();
        buffer.pos(m, x + width, y, 0.0F).tex(u2, v1).endVertex();
        buffer.pos(m, x, y, 0.0F).tex(u1, v1).endVertex();
        net.minecraft.client.renderer.Tessellator.getInstance().draw();

        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        com.mojang.blaze3d.systems.RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * 把整张图缩放到 w×h。
     *
     * <p>不能复用下面那个 8 参 {@code blit}：那里的 {@code width/height} 同时被当成
     * 「绘制尺寸」和「UV 范围」，而这里两者不同（画到屏幕 w×h，取样却是整张
     * textureWidth×textureHeight）。直接传 width 会让 u2 = width/textureWidth &lt; 1，
     * 只画出左上角一小块并拉伸 —— 表现就是卡册大图「显示异常 / 被裁切放大」。</p>
     */
    public static void blitFull(MatrixStack matrixStack, ResourceLocation texture, int x, int y,
                                int width, int height, int textureWidth, int textureHeight) {
        Minecraft.getInstance().getTextureManager().bindTexture(texture);
        com.mojang.blaze3d.systems.RenderSystem.enableTexture();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);

        net.minecraft.util.math.vector.Matrix4f m = matrixStack.getLast().getMatrix();
        // 整张图：UV 恒为 0..1，与 textureWidth/textureHeight 无关。
        net.minecraft.client.renderer.BufferBuilder buffer =
                net.minecraft.client.renderer.Tessellator.getInstance().getBuffer();
        buffer.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX);
        buffer.pos(m, x, y + height, 0.0F).tex(0.0F, 1.0F).endVertex();
        buffer.pos(m, x + width, y + height, 0.0F).tex(1.0F, 1.0F).endVertex();
        buffer.pos(m, x + width, y, 0.0F).tex(1.0F, 0.0F).endVertex();
        buffer.pos(m, x, y, 0.0F).tex(0.0F, 0.0F).endVertex();
        net.minecraft.client.renderer.Tessellator.getInstance().draw();

        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        com.mojang.blaze3d.systems.RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** 方块图集里的精灵（等价 GuiGraphics#blit 的 atlas 版本）。 */
    public static void blitAtlas(MatrixStack matrixStack, int x, int y, int u, int v, int width, int height) {
        Minecraft.getInstance().getTextureManager()
                .bindTexture(net.minecraft.inventory.container.PlayerContainer.LOCATION_BLOCKS_TEXTURE);
        blit(matrixStack, x, y, u, v, width, height, 256, 256);
    }

    /** 直接画图集精灵（1.16.5 的 TextureAtlasSprite 版本）。 */
    public static void blitSprite(MatrixStack matrixStack, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite,
                                  int x, int y, int width, int height) {
        if (sprite == null) return;
        Minecraft.getInstance().getTextureManager()
                .bindTexture(net.minecraft.inventory.container.PlayerContainer.LOCATION_BLOCKS_TEXTURE);
        AbstractGui.blit(matrixStack, x, y, 0, width, height, sprite);
    }

    /** 画物品图标（等价 GuiGraphics#renderItem）。 */
    public static void renderItem(ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty()) return;
        Minecraft.getInstance().getItemRenderer().renderItemAndEffectIntoGUI(stack, x, y);
    }

    private GuiCompat() {}
}
