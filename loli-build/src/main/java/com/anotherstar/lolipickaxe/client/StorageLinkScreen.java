package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.block.StorageLinkBlockEntity;
import com.anotherstar.lolipickaxe.menu.StorageLinkMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 六面 I/O：无 / 输入 / 输出。 */
public class StorageLinkScreen extends AbstractContainerScreen<StorageLinkMenu> {

    private static final String[] NAMES = {"下", "上", "北", "南", "西", "东"};
    private static final String[] TYPES = {"物品", "液体", "气体", "能量"};

    public StorageLinkScreen(StorageLinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        for (int i = 0; i < 6; i++) {
            final int face = i;
            addRenderableWidget(Button.builder(Component.literal(NAMES[i] + ": " + modeName(menu.face(i))),
                    b -> {
                        int next = (menu.face(face) + 1) % 3;
                        menu.setFaceLocal(face, next);
                        ModNetwork.sendLinkFace(menu.pos(), face, next, menu.type(face));
                        b.setMessage(Component.literal(NAMES[face] + ": " + modeName(next)));
                    }).bounds(leftPos + 8 + (i % 3) * 56, topPos + 20 + (i / 3) * 28, 52, 18).build());
            addRenderableWidget(Button.builder(Component.literal(TYPES[menu.type(i)]),
                    b -> {
                        int next = (menu.type(face) + 1) % 4;
                        menu.setTypeLocal(face, next);
                        ModNetwork.sendLinkFace(menu.pos(), face, menu.face(face), next);
                        b.setMessage(Component.literal(TYPES[next]));
                    }).bounds(leftPos + 8 + (i % 3) * 56, topPos + 39 + (i / 3) * 28, 52, 12).build());
        }
    }

    private static String modeName(int mode) {
        return switch (mode) {
            case StorageLinkBlockEntity.FACE_INPUT -> "输入";
            case StorageLinkBlockEntity.FACE_OUTPUT -> "输出";
            default -> "无";
        };
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xCC202020);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 8, 6, 0xFFFFFFFF, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
