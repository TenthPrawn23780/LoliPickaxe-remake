# 1.16.5 界面 API 速查（从官方 MCP snapshot 20210309 提取，可直接照抄）

> 数据来源：`mcp_snapshot-20210309-1.16.5` + `joined.tsrg`，非猜测。
> 1.16.5 **没有 `GuiGraphics`**，所有绘制方法第一个参数是 `MatrixStack`。

## Screen（`net.minecraft.client.gui.screen.Screen`）
可用方法：`init` `render(MatrixStack,int,int,float)` `renderBackground(MatrixStack,int)`
`renderTooltip(MatrixStack,List<? extends ITextComponent>,int,int)` `addButton` `addListener`
`keyPressed` `tick` `isPauseScreen` `onClose` `closeScreen` `getTooltipFromItem`
`renderComponentHoverEffect` `renderDirtBackground` `resize` `getTitle`

- `tick()` 存在，签名 `public void tick()`（不是 protected）
- 加控件用 `this.addButton(widget)`（**没有** `addRenderableWidget`）
- 清空控件：`this.children.clear(); this.buttons.clear();`

## AbstractGui（Screen 的父类，绘制工具）
`blit` `innerBlit` `drawString` `drawCenteredString` `fill` `fillGradient` `hLine` `vLine`
`getBlitOffset` `setBlitOffset`

## FontRenderer（`net.minecraft.client.gui.FontRenderer`）
`drawString(MatrixStack,String,float,float,int)` → 返回 int
`drawStringWithShadow(MatrixStack,String,float,float,int)`
`drawString(MatrixStack,ITextComponent,float,float,int)`
`getStringWidth(String)` `trimStringToWidth(String,int)` `getWordWrappedHeight(String,int)`

居中文字没有现成方法：
```java
font.drawString(ms, text, x - font.getStringWidth(text) / 2f, y, color);
```

## ContainerScreen（`...screen.inventory.ContainerScreen`）
`drawGuiContainerBackgroundLayer(MatrixStack, float, int, int)`
`drawGuiContainerForegroundLayer(MatrixStack, int, int)`
`renderHoveredTooltip(MatrixStack, int, int)`
`isPointInRegion(int,int,int,int,double,double)`
`guiLeft` `guiTop` `xSize` `ySize` `hoveredSlot` `getSlotAtPosition`

## TextFieldWidget（`...gui.widget.TextFieldWidget`）
`setText` `getText` `setSuggestion` `setMaxStringLength` `setResponder` `setEnableBackgroundDrawing`
`setTextColor` `setDisabledTextColour` `setFocused2(boolean)` `setCursorPositionEnd` `isFocused`

## Button（`net.minecraft.client.gui.widget.button.Button`）
构造器：`new Button(int x, int y, int w, int h, ITextComponent text, IPressable onPress)`
子类可覆写 `renderButton(MatrixStack,int,int,float)`。
**没有** `Button.builder()`。

## 常用替换表
| 1.20.1 | 1.16.5 |
|---|---|
| `GuiGraphics` | `MatrixStack`（首参） |
| `graphics.fill(x1,y1,x2,y2,c)` | `fill(ms,x1,y1,x2,y2,c)` |
| `graphics.blit(tex,x,y,u,v,w,h)` | `blit(ms,x,y,u,v,w,h)` |
| `graphics.drawString(f,txt,x,y,c)` | `f.drawString(ms,txt,x,y,c)` |
| `graphics.drawCenteredString(f,txt,x,y,c)` | `f.drawString(ms,txt,x-f.getStringWidth(txt)/2f,y,c)` |
| `graphics.renderTooltip(f,list,x,y)` | `renderTooltip(ms,list,x,y)` |
| `this.minecraft` | `this.mc` |
| `EditBox` | `TextFieldWidget` |
| `setValue/getValue` | `setText/getText` |
| `Button.builder(...).bounds(...).build()` | `new Button(x,y,w,h,text,onPress)` + `addButton` |
| `addRenderableWidget` | `addButton` |
| `leftPos/topPos` | `guiLeft/guiTop` |
| `imageWidth/imageHeight` | `xSize/ySize` |
| `Component.translatable("k")` | `new TranslationTextComponent("k")` |
| `Component.literal("s")` | `new StringTextComponent("s")` |
| `Component.empty()` | `StringTextComponent.EMPTY` |
| `append(...)` | `appendSibling(...)` |
| `withStyle(ChatFormatting.X)` | `mergeStyle(TextFormatting.X)` |
| `TextFormatting` | `TextFormatting`（同名） |

## 需要 import 的类
```java
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
```
