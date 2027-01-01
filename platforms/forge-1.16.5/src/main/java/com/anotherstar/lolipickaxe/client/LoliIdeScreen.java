package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.core.LoliHotCompile;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;

/**
 * 游戏内 Java IDE（1.16.5）。
 */
public class LoliIdeScreen extends Screen {

    private TextFieldWidget sourceField;
    private String status = "";

    public LoliIdeScreen() {
        super(new StringTextComponent("Loli IDE"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        this.sourceField = new TextFieldWidget(this.font, cx - 160, 40, 320, 20, new StringTextComponent("source"));
        this.sourceField.setMaxStringLength(16384);
        this.sourceField.setText("public class LoliIdeEval { public static void run() { } }");
        this.addButton(this.sourceField);
        this.addButton(new Button(cx - 160, 70, 155, 20, new StringTextComponent("Compile & Run"), b -> {
            try {
                Object r = LoliHotCompile.eval("LoliIdeEval", this.sourceField.getText());
                this.status = "OK: " + r;
            } catch (Throwable t) {
                this.status = "ERR: " + t;
            }
        }));
        this.addButton(new Button(cx + 5, 70, 155, 20, new StringTextComponent("Close"), b -> this.closeScreen()));
    }

    @Override
    public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(matrixStack);
        super.render(matrixStack, mouseX, mouseY, partialTicks);
        this.font.drawShadow(matrixStack, "Loli IDE (Java)", this.width / 2 - 160, 20, 0xFFFFFF);
        this.font.drawShadow(matrixStack, this.status, this.width / 2 - 160, 100, 0xFFFF00);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
