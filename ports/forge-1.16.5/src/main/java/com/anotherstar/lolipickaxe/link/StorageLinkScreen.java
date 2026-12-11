package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * 链接方块六面配置界面（1.16.5）。
 *
 * <p>每个面有两个按钮：左侧切换方向（无 / 输入 / 输出），右侧切换资源类型
 * （物品 / 液体 / 气体 / 能量 / 热量）。点击后立刻发包，由服务端校验并写回方块实体。</p>
 */
public class StorageLinkScreen extends ContainerScreen<StorageLinkMenu> {

    private static final String[] TYPE_KEYS = new String[] {
            "type.lolipickaxe.item", "type.lolipickaxe.liquid", "type.lolipickaxe.gas",
            "type.lolipickaxe.energy", "type.lolipickaxe.heat"
    };

    // 1.16.5 官方映射下父类尺寸/位置字段是私有的，界面自己声明同名可写字段。
    private int xSize = 220;
    private int ySize = 166;
    private int guiLeft;
    private int guiTop;

    private final Button[] faceButtons = new Button[6];
    private final Button[] typeButtons = new Button[6];

    public StorageLinkScreen(StorageLinkMenu menu, PlayerInventory inventory, ITextComponent title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        this.guiLeft = getGuiLeft();
        this.guiTop = getGuiTop();
        for (int i = 0; i < 6; i++) {
            final int index = i;
            Button face = new Button(guiLeft + 8, guiTop + 18 + i * 22, 96, 20,
                    faceLabel(index), new Button.IPressable() {
                        @Override
                        public void onPress(Button button) {
                            int next = (menu.face(index) + 1) % 3;
                            ModNetwork.sendLinkFace(menu.pos(), index, next, menu.type(index));
                            menu.setFaceLocal(index, next);
                            button.setMessage(faceLabel(index));
                        }
                    });
            addButton(face);
            faceButtons[i] = face;

            Button type = new Button(guiLeft + 108, guiTop + 18 + i * 22, 96, 20,
                    typeLabel(index), new Button.IPressable() {
                        @Override
                        public void onPress(Button button) {
                            int next = (menu.type(index) + 1) % 5;
                            ModNetwork.sendLinkFace(menu.pos(), index, menu.face(index), next);
                            menu.setTypeLocal(index, next);
                            button.setMessage(typeLabel(index));
                        }
                    });
            addButton(type);
            typeButtons[i] = type;
        }
    }

    @Override
    public void tick() {
        super.tick();
        menu.refresh();
        for (int i = 0; i < 6; i++) {
            faceButtons[i].setMessage(faceLabel(i));
            typeButtons[i].setMessage(typeLabel(i));
        }
    }

    private ITextComponent faceLabel(int index) {
        int mode = menu.face(index);
        String key = mode == 1 ? "side.lolipickaxe.input"
                : mode == 2 ? "side.lolipickaxe.output" : "side.lolipickaxe.none";
        return new TranslationTextComponent("link.lolipickaxe.face",
                Integer.valueOf(index + 1), new TranslationTextComponent(key));
    }

    private ITextComponent typeLabel(int index) {
        int type = menu.type(index);
        String key = TYPE_KEYS[Math.max(0, Math.min(TYPE_KEYS.length - 1, type))];
        return new TranslationTextComponent(key);
    }

    /** 1.16.5 的抽象渲染方法（1.20 是 renderBg(GuiGraphics,...)）。 */
    @Override
    protected void renderBg(com.mojang.blaze3d.matrix.MatrixStack matrixStack, float partialTicks, int mouseX, int mouseY) {
        // 纯色背景即可，按钮与文字由父类和 renderForeground 绘制。
        fill(matrixStack, guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, 0xC0101010);
    }

    @Override
    protected void renderLabels(com.mojang.blaze3d.matrix.MatrixStack matrixStack, int mouseX, int mouseY) {
        super.renderLabels(matrixStack, mouseX, mouseY);
        drawString(matrixStack, this.font, this.title.getString(), 8, 6, 4210752);
        drawString(matrixStack, this.font, menu.bound() ? menu.loliName() : "-", 8, this.ySize - 96, 4210752);
    }
}
