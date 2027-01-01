package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.core.LoliHotCompile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 游戏内 Java IDE：输入源码，点击按钮即时编译并运行（调用 static run()）。
 */
public class LoliIdeScreen extends Screen {

    private EditBox sourceBox;
    private String status = "";

    public LoliIdeScreen() {
        super(Component.literal("Loli IDE"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        this.sourceBox = new EditBox(this.font, cx - 160, 40, 320, 20, Component.literal("source"));
        this.sourceBox.setMaxLength(16384);
        this.sourceBox.setValue("public class LoliIdeEval { public static void run() { } }");
        this.addRenderableWidget(this.sourceBox);
        this.addRenderableWidget(Button.builder(Component.literal("Compile & Run"), b -> {
            try {
                Object r = LoliHotCompile.eval("LoliIdeEval", this.sourceBox.getValue());
                this.status = "OK: " + r;
            } catch (Throwable t) {
                this.status = "ERR: " + t;
            }
        }).bounds(cx - 160, 70, 155, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
                .bounds(cx + 5, 70, 155, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(this.font, "Loli IDE (Java)", this.width / 2 - 160, 20, 0xFFFFFF);
        graphics.drawString(this.font, this.status, this.width / 2 - 160, 100, 0xFFFF00);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
