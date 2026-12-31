package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliValues;

/* 与原版 1.12 一致的界面：配置页 / 附魔 / 药水 / 空间折叠 / 在线卡配置。 */

final class LegacyTextures {
    static final ResourceLocation CONFIG = ResourceLocation.fromNamespaceAndPath("lolipickaxe", "textures/gui/loli_pickaxe_config.png");
    static final ResourceLocation SPACE_FOLDING = ResourceLocation.fromNamespaceAndPath("lolipickaxe", "textures/gui/loli_pickaxe_space_folding.png");
    static final ResourceLocation CARD_ONLINE_CONFIG = ResourceLocation.fromNamespaceAndPath("lolipickaxe", "textures/gui/loli_card_online_config.png");

    private LegacyTextures() {}
}

/** 氪金萝莉配置：按类别分组，每页一个类别；右上角齿轮进入详细配置。 */
final class LegacyLoliConfigGroup {
    final String labelKey;
    final String mainKey;
    final String[] detailKeys;
    final boolean aggregateRanges;
    final boolean perItem;

    LegacyLoliConfigGroup(String labelKey, String mainKey, String[] detailKeys, boolean aggregateRanges, boolean perItem) {
        this.labelKey = labelKey;
        this.mainKey = mainKey;
        this.detailKeys = detailKeys;
        this.aggregateRanges = aggregateRanges;
        this.perItem = perItem;
    }
}

class LegacyLoliConfigScreen extends Screen {

    private final List<LegacyLoliConfigGroup> groups = new ArrayList<>();
    private int page;
    private Button booleanButton;
    private EditBox valueField;
    private Button gearButton;
    private Component pageLabel = Component.empty();
    private Component optionLabel = Component.empty();
    private String initialValue = "";

    LegacyLoliConfigScreen() {
        super(Component.translatable("screen.lolipickaxe.config"));
        buildGroups();
    }

    private static ItemStack held() {
        return Minecraft.getInstance().player == null
                ? ItemStack.EMPTY : Minecraft.getInstance().player.getMainHandItem();
    }

    /** 同类功能归为一组；主页面只显示主控项，齿轮进入详细配置。 */
    private void buildGroups() {
        groups.clear();
        groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.range", null,
                new String[]{"killRange", "leftKillRange"}, true, false));
        groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.root", "rootAttack",
                new String[]{"attackAllEntities", "antiEntity", "antiEntityTicks",
                        "blueScreenAttack", "exitAttack", "failRespondAttack",
                        "kickPlayer", "kickMessage", "reincarnation"}, false, false));
        if (held().getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) {
            groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.digging", "diggingRange",
                    new String[]{"areaBreakLimit"}, false, true));
        }
        groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.pickup", "loliPickaxeAutoAccept",
                new String[]{"autoFurnaceEnabled", "loliPickaxeMandatoryDrop"}, false, false));
        groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.defense", "counterAttack",
                new String[]{"debuffImmunity"}, false, false));
        groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.display", "objectOutline",
                new String[]{}, false, false));
        groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.entity", "clearAllLolis",
                new String[]{}, false, false));
        groups.add(new LegacyLoliConfigGroup("config.lolipickaxe.group.battery", "loliPickaxeInfiniteBattery",
                new String[]{}, false, false));
    }

    private LegacyLoliConfigGroup currentGroup() {
        return groups.get(page);
    }

    private boolean isBooleanGroup() {
        LegacyLoliConfigGroup g = currentGroup();
        if (g.aggregateRanges || g.perItem) return false;
        return LoliConfig.optionType(g.mainKey) == com.anotherstar.lolipickaxe.config.LegacyGuiConfig.Type.BOOLEAN;
    }

    private String currentValue() {
        LegacyLoliConfigGroup g = currentGroup();
        if (g.aggregateRanges) return LoliConfig.get("killRange");
        if (g.perItem) {
            return com.anotherstar.lolipickaxe.config.LegacyLoliSettings.get(held(), "diggingRange");
        }
        return LoliConfig.get(g.mainKey);
    }

    @Override
    public void init() {
        clearWidgets();
        if (groups.isEmpty()) return;
        if (page >= groups.size()) page = groups.size() - 1;
        if (page < 0) page = 0;

        int cx = width / 2;
        int cy = height / 2;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> turnPage(-1))
                .bounds(cx - 100, cy - 40, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> turnPage(1))
                .bounds(cx + 80, cy - 40, 20, 20).build());

        booleanButton = addRenderableWidget(Button.builder(Component.literal("false"), b -> {
            LegacyLoliConfigGroup g = currentGroup();
            if ("clearAllLolis".equals(g.mainKey)) {
                ModNetwork.sendClearAllLolis();
                LoliConfig.set("clearAllLolis", "false");
                b.setMessage(Component.literal("false"));
                return;
            }
            boolean value = !Boolean.parseBoolean(LoliConfig.get(g.mainKey));
            LoliConfig.set(g.mainKey, String.valueOf(value));
            ModNetwork.sendGlobalConfig(g.mainKey, String.valueOf(value));
            b.setMessage(Component.literal(String.valueOf(value)));
        }).bounds(cx - 40, cy - 10, 80, 20).build());

        valueField = new EditBox(font, cx - 80, cy - 10, 160, 20, Component.empty());
        valueField.setMaxLength(100);
        addRenderableWidget(valueField);

        int panelX = (width - 220) / 2;
        int panelY = (height - 140) / 2;
        gearButton = addRenderableWidget(Button.builder(Component.literal("⚙"), b -> openDetail())
                .bounds(panelX + 198, panelY + 10, 16, 16).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            applyValue();
            onClose();
        }).bounds(cx - 100, cy + 20, 200, 20).build());

        refreshControls();
        refreshTexts();
    }

    private void openDetail() {
        applyValue();
        Minecraft.getInstance().setScreen(new LegacyLoliConfigDetailScreen(this, currentGroup()));
    }

    private void refreshTexts() {
        if (groups.isEmpty()) {
            pageLabel = Component.empty();
            optionLabel = Component.empty();
            return;
        }
        pageLabel = Component.translatable("gui.loliPage", page + 1, groups.size());
        LegacyLoliConfigGroup g = currentGroup();
        if (g.detailKeys.length == 0 && g.mainKey != null) {
            optionLabel = Component.translatable("config.lolipickaxe.opt." + g.mainKey);
        } else {
            optionLabel = Component.translatable(g.labelKey);
        }
    }

    private void refreshControls() {
        if (groups.isEmpty() || booleanButton == null || valueField == null || gearButton == null) return;
        boolean bool = isBooleanGroup();
        booleanButton.visible = bool;
        booleanButton.active = bool;
        valueField.visible = !bool;
        valueField.active = !bool;
        if (bool) {
            booleanButton.setMessage(Component.literal(String.valueOf(Boolean.parseBoolean(currentValue()))));
        } else {
            initialValue = currentValue();
            valueField.setValue(initialValue);
        }
        LegacyLoliConfigGroup g = currentGroup();
        boolean hasDetail = g.detailKeys.length > 0;
        gearButton.visible = hasDetail;
        gearButton.active = hasDetail;
    }

    private void turnPage(int delta) {
        applyValue();
        if (groups.isEmpty()) return;
        page = Math.floorMod(page + delta, groups.size());
        init();
    }

    private void applyValue() {
        if (groups.isEmpty() || valueField == null || !valueField.visible) return;
        LegacyLoliConfigGroup g = currentGroup();
        String text = valueField.getValue().trim();
        if (g.aggregateRanges) {
            if (text.isEmpty() || text.equals(initialValue)) return;
            try { Integer.parseInt(text); } catch (Exception e) { return; }
            for (String key : g.detailKeys) {
                LoliConfig.set(key, text);
                ModNetwork.sendGlobalConfig(key, text);
            }
            initialValue = text;
            return;
        }
        if (g.perItem) {
            if (text.isEmpty() || text.equals(initialValue)) return;
            ModNetwork.sendSmallLoliConfig("diggingRange", text);
            initialValue = text;
            return;
        }
        if (text.isEmpty()) return;
        LoliConfig.set(g.mainKey, text);
        ModNetwork.sendGlobalConfig(g.mainKey, text);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean wasFocused = valueField != null && valueField.isFocused();
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (wasFocused && valueField != null && !valueField.isFocused()) applyValue();
        return handled;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257) {
            applyValue();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        int x = (width - 220) / 2;
        int y = (height - 140) / 2;
        graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, LegacyTextures.CONFIG, x, y, 0.0F, 0.0F, 220, 120, 256, 256);
        if (!groups.isEmpty()) {
            graphics.drawCenteredString(font, optionLabel, width / 2, height / 2 - 60, 0xFFFFFFFF);
            graphics.drawCenteredString(font, pageLabel, width / 2, height / 2 - 84, 0xFF8899AA);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean isPauseScreen() { return false; }
}

/** 类别详细配置：列出该类别下的逐项开关/数值，顶部返回主配置页。 */
class LegacyLoliConfigDetailScreen extends Screen {

    private final Screen parent;
    private final LegacyLoliConfigGroup group;
    private final List<String> names = new ArrayList<>();
    private int page;
    private Button booleanButton;
    private EditBox valueField;
    private Component pageLabel = Component.empty();
    private Component optionLabel = Component.empty();

    LegacyLoliConfigDetailScreen(Screen parent, LegacyLoliConfigGroup group) {
        super(Component.translatable(group.labelKey));
        this.parent = parent;
        this.group = group;
        for (String name : group.detailKeys) names.add(name);
    }

    private String currentName() {
        return names.get(page);
    }

    @Override
    public void init() {
        clearWidgets();
        if (names.isEmpty()) return;
        if (page >= names.size()) page = names.size() - 1;
        if (page < 0) page = 0;

        int cx = width / 2;
        int cy = height / 2;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> turnPage(-1))
                .bounds(cx - 100, cy - 40, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> turnPage(1))
                .bounds(cx + 80, cy - 40, 20, 20).build());

        booleanButton = addRenderableWidget(Button.builder(Component.literal("false"), b -> {
            String name = currentName();
            boolean value = !Boolean.parseBoolean(LoliConfig.get(name));
            LoliConfig.set(name, String.valueOf(value));
            ModNetwork.sendGlobalConfig(name, String.valueOf(value));
            b.setMessage(Component.literal(String.valueOf(value)));
        }).bounds(cx - 40, cy - 10, 80, 20).build());

        valueField = new EditBox(font, cx - 80, cy - 10, 160, 20, Component.empty());
        valueField.setMaxLength(100);
        addRenderableWidget(valueField);

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            applyValue();
            Minecraft.getInstance().setScreen(parent);
        }).bounds(cx - 100, cy + 20, 200, 20).build());

        refreshControls();
        refreshTexts();
    }

    private void refreshTexts() {
        if (names.isEmpty()) {
            pageLabel = Component.empty();
            optionLabel = Component.empty();
            return;
        }
        String name = currentName();
        pageLabel = Component.translatable("gui.loliPage", page + 1, names.size());
        optionLabel = Component.translatable("config.lolipickaxe.opt." + name);
    }

    private void refreshControls() {
        if (names.isEmpty() || booleanButton == null || valueField == null) return;
        String name = currentName();
        boolean bool = LoliConfig.optionType(name) == com.anotherstar.lolipickaxe.config.LegacyGuiConfig.Type.BOOLEAN;
        booleanButton.visible = bool;
        booleanButton.active = bool;
        valueField.visible = !bool;
        valueField.active = !bool;
        if (bool) booleanButton.setMessage(Component.literal(String.valueOf(Boolean.parseBoolean(LoliConfig.get(name)))));
        else valueField.setValue(LoliConfig.get(name));
    }

    private void turnPage(int delta) {
        applyValue();
        if (names.isEmpty()) return;
        page = Math.floorMod(page + delta, names.size());
        init();
    }

    private void applyValue() {
        if (names.isEmpty() || valueField == null || !valueField.visible) return;
        String value = valueField.getValue();
        LoliConfig.set(currentName(), value);
        ModNetwork.sendGlobalConfig(currentName(), value);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean wasFocused = valueField != null && valueField.isFocused();
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (wasFocused && valueField != null && !valueField.isFocused()) applyValue();
        return handled;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257) {
            applyValue();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        int x = (width - 220) / 2;
        int y = (height - 140) / 2;
        graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, LegacyTextures.CONFIG, x, y, 0.0F, 0.0F, 220, 120, 256, 256);
        if (!names.isEmpty()) {
            graphics.drawCenteredString(font, optionLabel, width / 2, height / 2 - 60, 0xFFFFFFFF);
            graphics.drawCenteredString(font, pageLabel, width / 2, height / 2 - 84, 0xFF8899AA);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean isPauseScreen() { return false; }
}

/** 普通萝莉专属配置：项目很少，只保留攻击范围、反击、自动收纳、自动熔炼。 */
class LegacySmallLoliConfigScreen extends Screen {

    private List<String> keys = List.of();

    private int page;
    private Button booleanButton;
    private EditBox valueField;
    private final Map<String, String> values = new LinkedHashMap<>();
    private boolean loaded;

    private static final Component EMPTY_LABEL =
            Component.translatable("screen.lolipickaxe.small_config_empty");

    /** 当前页文案与数值上限缓存，避免每帧重算升级等级。 */
    private Component pageLabel = Component.empty();
    private Component optionLabel = Component.empty();
    private Component rangeHint = Component.empty();
    private int pageMax = -1;

    LegacySmallLoliConfigScreen() {
        super(Component.translatable("screen.lolipickaxe.small_config"));
    }

    /** 只有手持的普通萝莉加载了对应升级时，才显示该配置项；无升级则空列表（空界面）。 */
    private static List<String> computeKeys() {
        net.minecraft.world.item.ItemStack stack = held();
        List<String> list = new ArrayList<>();
        // 仅普通萝莉使用本界面；氪金萝莉走全局配置。
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return list;
        if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return list;
        // 范围攻击升级（石英）→ 左键 + 蹲下右键 攻击范围
        if (LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) > 0) {
            list.add("leftAttackRange");
            list.add("attackRange");
            list.add("attackAllEntities");
        }
        // 勇气升级（黑曜石）→ 是否反击
        if (LoliPickaxeLevels.get(stack, UpgradeType.OBSIDIAN) > 0) list.add("counterAttack");
        // 储存室升级（下界之星）→ 自动存入储藏室
        if (LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) > 0) list.add("autoStore");
        // 熔炼升级 → 自动熔炼
        if (LoliPickaxeLevels.get(stack, UpgradeType.AUTO_FURNACE) > 0) list.add("autoFurnace");
        // 状态升级（荧光）→ 负面效果免疫
        if (LoliPickaxeLevels.get(stack, UpgradeType.GLOW) > 0) list.add("debuffImmunity");
        // 采集范围升级（绿宝石）→ 挖掘范围（快速配置，并受安全上限约束）
        if (LoliPickaxeLevels.get(stack, UpgradeType.EMERALD) > 0) list.add("diggingRange");
        // 阶乘集合三级及以上 → 专属性开关
        if (LoliPickaxeLevels.get(stack, UpgradeType.FACTORIAL) >= 5) list.add("creatorOnly");
        return list;
    }

    private static net.minecraft.world.item.ItemStack held() {
        return Minecraft.getInstance().player == null
                ? net.minecraft.world.item.ItemStack.EMPTY
                : Minecraft.getInstance().player.getMainHandItem();
    }

    /** 数值项的可配置上限；-1 表示该项不是数值。 */
    private static int allowedMax(String key) {
        net.minecraft.world.item.ItemStack stack = held();
        if ("diggingRange".equals(key)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return -1;
            return com.anotherstar.lolipickaxe.event.MiningEvents.maxRangeOf(stack);
        }
        if ("attackRange".equals(key) || "leftAttackRange".equals(key)) {
            if (com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0) {
                return com.anotherstar.lolipickaxe.core.Factorial.toInt(
                        com.anotherstar.lolipickaxe.core.Factorial.hitRange(stack));
            }
            return com.anotherstar.lolipickaxe.core.LoliValues.hitRange(
                    LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ));
        }
        return -1;
    }

    @Override
    public void init() {
        clearWidgets();
        if (!loaded) {
            loaded = true;
            keys = computeKeys();
            net.minecraft.world.item.ItemStack stack = held();
            for (String key : keys) values.put(key, com.anotherstar.lolipickaxe.config.LegacyLoliSettings.get(stack, key));
        }
        if (keys.isEmpty()) {
            page = 0;
        } else {
            if (page >= keys.size()) page = keys.size() - 1;
            if (page < 0) page = 0;
        }

        int cx = width / 2;
        int cy = height / 2;

        addRenderableWidget(Button.builder(Component.literal("<"), b -> turnPage(-1))
                .bounds(cx - 100, cy - 40, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> turnPage(1))
                .bounds(cx + 80, cy - 40, 20, 20).build());

        booleanButton = addRenderableWidget(Button.builder(Component.literal("false"), b -> {
            if (keys.isEmpty()) return;
            String key = keys.get(page);
            String value = String.valueOf(!Boolean.parseBoolean(values.get(key)));
            values.put(key, value);
            ModNetwork.sendSmallLoliConfig(key, value);
            b.setMessage(Component.literal(value));
        }).bounds(cx - 40, cy - 10, 80, 20).build());

        valueField = new EditBox(font, cx - 80, cy - 10, 160, 20, Component.empty());
        valueField.setMaxLength(16);
        addRenderableWidget(valueField);

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            applyValue();
            onClose();
        }).bounds(cx - 100, cy + 20, 200, 20).build());

        refreshControls();
        refreshTexts();
    }

    /** 只在初始化/翻页时重建当前页的文案与上限。 */
    private void refreshTexts() {
        if (keys.isEmpty()) {
            pageLabel = Component.empty();
            optionLabel = Component.empty();
            rangeHint = Component.empty();
            pageMax = -1;
            return;
        }
        String key = keys.get(page);
        pageLabel = Component.translatable("gui.loliPage", page + 1, keys.size());
        optionLabel = Component.translatable("config.lolipickaxe.small." + key);
        // 上限只取决于手持萝莉的升级，翻页时算一次即可。
        pageMax = allowedMax(key);
        rangeHint = pageMax >= 0
                ? Component.translatable("config.lolipickaxe.small.rangeHint", pageMax)
                : Component.empty();
    }

    private void refreshControls() {
        if (booleanButton == null || valueField == null) return;
        if (keys.isEmpty()) {
            booleanButton.visible = false;
            booleanButton.active = false;
            valueField.visible = false;
            valueField.active = false;
            return;
        }
        String key = keys.get(page);
        boolean bool = com.anotherstar.lolipickaxe.config.LegacyLoliSettings.isBoolean(key);
        booleanButton.visible = bool;
        booleanButton.active = bool;
        valueField.visible = !bool;
        valueField.active = !bool;
        if (bool) booleanButton.setMessage(Component.literal(values.getOrDefault(key, "true")));
        else valueField.setValue(values.getOrDefault(key, "6"));
    }

    private void turnPage(int delta) {
        if (keys.isEmpty()) return;
        applyValue();
        page = Math.floorMod(page + delta, keys.size());
        init();
    }

    private void applyValue() {
        if (keys.isEmpty()) return;
        String key = keys.get(page);
        if (com.anotherstar.lolipickaxe.config.LegacyLoliSettings.isBoolean(key)) return;
        String value = valueField.getValue().trim();
        if (value.isEmpty()) return;
        // 数值项在客户端就钳制到该萝莉当前升级实际提供的上限，避免填写越界值。
        int max = allowedMax(key);
        if (max >= 0) {
            try {
                int parsed = Integer.parseInt(value);
                value = String.valueOf(Math.max(0, Math.min(parsed, max)));
            } catch (NumberFormatException e) {
                return;
            }
            valueField.setValue(value);
        }
        values.put(key, value);
        ModNetwork.sendSmallLoliConfig(key, value);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257) { applyValue(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

        /** 背景由 render() 里统一绘制；覆盖掉原版实现，避免 1.21 的世界模糊/暗色遮罩盖住内容。 */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 背景只画半透明纯色底：1.21.1 的 Screen#renderBackground 会走模糊管线，
        // 内容层（文字/列表）会被一起糊掉，这里显式 fill 保证内容清晰。
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        int x = (width - 220) / 2;
        int y = (height - 140) / 2;
        graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, LegacyTextures.CONFIG, x, y, 0.0F, 0.0F, 220, 120, 256, 256);
        if (keys.isEmpty()) {
            graphics.drawCenteredString(font, EMPTY_LABEL, width / 2, height / 2 - 60, 0xFFCCCCCC);
        } else {
            graphics.drawCenteredString(font, optionLabel, width / 2, height / 2 - 60, 0xFFFFFFFF);
            graphics.drawCenteredString(font, pageLabel, width / 2, height / 2 - 84, 0xFF8899AA);
            if (pageMax >= 0) {
                graphics.drawCenteredString(font, rangeHint, width / 2, height / 2 + 12, 0xFFAAAAAA);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean isPauseScreen() { return false; }
}

/** 可滚动的原版风格列表：半透明底、选中高亮、右侧滚动条。 */
final class LegacyScrollList {

    private final int x, y, w, h;
    private final int rowHeight = 15;
    private List<Component> labels;
    int selected;
    private int scroll;
    private boolean dragging;

    /** 裁切后的标签缓存：宽度只跟字体和列表宽度有关，不必每帧重算字符串。 */
    private Component[] trimmed;
    private Font trimmedFont;
    private int trimmedWidth = -1;

    LegacyScrollList(int x, int y, int w, int h, List<Component> labels) {
        this.x = x; this.y = y; this.w = w; this.h = h;
        this.labels = labels;
    }

    void setLabels(List<Component> labels) {
        this.labels = labels;
        this.trimmed = null;
        this.selected = Math.max(0, Math.min(selected, labels.size() - 1));
        this.scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private int rows() { return Math.max(1, (h - 4) / rowHeight); }

    private int maxScroll() { return Math.max(0, labels.size() - rows()); }

    /** 懒构建裁切缓存；setLabels 或字体/宽度变化时重建。 */
    private Component[] trimmedLabels(Font font) {
        if (trimmed != null && trimmedFont == font && trimmedWidth == w && trimmed.length == labels.size()) {
            return trimmed;
        }
        Component[] out = new Component[labels.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = trim(font, labels.get(i), w - 10);
        }
        trimmed = out;
        trimmedFont = font;
        trimmedWidth = w;
        return out;
    }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        graphics.fill(x, y, x + w, y + h, 0xA0000000);
        graphics.fill(x, y, x + w, y + 2, 0xFF101010);
        Component[] lines = trimmedLabels(font);
        int first = scroll;
        for (int i = 0; i < rows(); i++) {
            int index = first + i;
            if (index >= labels.size()) break;
            int rowY = y + 2 + i * rowHeight;
            if (index == selected) {
                graphics.fill(x + 1, rowY - 1, x + w - 1, rowY + rowHeight - 1, 0xFF3A3A8C);
            }
            graphics.drawString(font, lines[index], x + 3, rowY, 0xFFFFFFFF, false);
        }
        if (maxScroll() > 0) {
            int trackY = y + 4;
            int trackH = h - 8;
            int thumbH = Math.max(12, trackH * rows() / Math.max(1, labels.size()));
            int thumbY = trackY + (trackH - thumbH) * scroll / Math.max(1, maxScroll());
            graphics.fill(x + w - 8, trackY, x + w - 2, trackY + trackH, 0xFF202020);
            graphics.fill(x + w - 7, thumbY, x + w - 3, thumbY + thumbH, 0xFFB0B0B0);
        }
    }

    private static Component trim(Font font, Component label, int maxWidth) {
        if (font.width(label) <= maxWidth) return label;
        String text = label.getString();
        String cut = font.plainSubstrByWidth(text, Math.max(0, maxWidth - 8)) + "…";
        return Component.literal(cut).withStyle(label.getStyle());
    }

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + h) return false;
        // 点击右侧滚动条：开始拖动并按鼠标位置直接定位。
        if (maxScroll() > 0 && mouseX >= x + w - 8 && mouseX <= x + w - 2) {
            dragging = true;
            updateDrag(mouseY);
            return true;
        }
        int index = scroll + (int) ((mouseY - y - 2) / rowHeight);
        if (index >= 0 && index < labels.size()) selected = index;
        return true;
    }

    boolean mouseDragged(double mouseX, double mouseY, int button) {
        if (!dragging) return false;
        updateDrag(mouseY);
        return true;
    }

    boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean was = dragging;
        dragging = false;
        return was;
    }

    /** 根据鼠标在滚动槽中的位置计算 scroll，使用与 render 相同的几何参数。 */
    private void updateDrag(double mouseY) {
        int trackY = y + 4;
        int trackH = h - 8;
        int thumbH = Math.max(12, trackH * rows() / Math.max(1, labels.size()));
        double usable = Math.max(1, trackH - thumbH);
        double ratio = (mouseY - trackY - thumbH / 2.0D) / usable;
        int next = (int) Math.round(ratio * maxScroll());
        scroll = Math.max(0, Math.min(maxScroll(), next));
    }

    boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + h) return false;
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(delta)));
        return true;
    }
}

/** 附魔/药水共用的双列表界面：左侧搜索+全部，中间已选，右侧添加/移除/等级。 */
abstract class LegacyDualListScreen<T> extends Screen {

    protected record Sel<V>(V value, int level) {}

    protected final List<Sel<T>> selected = new ArrayList<>();
    protected final List<T> all = new ArrayList<>();
    protected final List<T> view = new ArrayList<>();
    protected LegacyScrollList allList;
    protected LegacyScrollList selectedList;
    protected EditBox levelField;
    protected EditBox searchField;
    protected Button removeButton;
    protected String query = "";
    protected boolean loaded;

    private final String defaultLevel;
    private final int levelMaxLength;

    /** 固定文案只在构造时建一次。 */
    private static final Component LEVEL_LABEL = Component.translatable("gui.loliLevel");
    private final Component headerLabel;

    protected LegacyDualListScreen(Component title, String headerKey, String defaultLevel, int levelMaxLength) {
        super(title);
        this.defaultLevel = defaultLevel;
        this.levelMaxLength = levelMaxLength;
        this.headerLabel = Component.translatable(headerKey);
    }

    /**
     * 首次打开时填充 all（以及已选）；返回 false 表示数据源还没准备好（例如世界未加载），
     * 由 {@link #ensureLoaded()} 在之后的帧里重试。
     */
    protected abstract boolean loadInitial();

    protected abstract Component label(T value);

    protected abstract String searchText(T value);

    protected abstract List<Component> selectedLabels();

    protected abstract int parseLevel();

    protected abstract void apply();

    protected final void rebuildView() {
        view.clear();
        String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        for (T value : all) {
            if (q.isEmpty() || searchText(value).toLowerCase(java.util.Locale.ROOT).contains(q)) view.add(value);
        }
    }

    private List<Component> viewLabels() {
        List<Component> out = new ArrayList<>(view.size());
        for (T value : view) out.add(label(value));
        return out;
    }

    /**
     * 幂等加载：只有真正拿到数据才算加载完成。
     * 附魔列表来自数据包的动态注册表，世界未就绪时必须留待重试，不能把空列表当成已加载。
     */
    protected final void ensureLoaded() {
        if (loaded) return;
        all.clear();
        selected.clear();
        if (!loadInitial()) return;
        loaded = true;
        all.sort(Comparator.comparing((T v) -> label(v).getString()));
        rebuildView();
        if (allList != null) {
            allList.setLabels(viewLabels());
            selectedList.setLabels(selectedLabels());
        }
    }

    @Override
    public void init() {
        clearWidgets();
        ensureLoaded();
        rebuildView();

        int cx = width / 2;
        int cy = height / 2;

        searchField = new EditBox(font, cx - 160, cy - 138, 100, 16, Component.empty());
        searchField.setMaxLength(32);
        searchField.setValue(query);
        searchField.setHint(Component.literal("搜索…"));
        searchField.setResponder(s -> {
            query = s;
            rebuildView();
            if (allList != null) allList.setLabels(viewLabels());
        });
        addRenderableWidget(searchField);

        allList = new LegacyScrollList(cx - 160, cy - 115, 100, 200, viewLabels());
        selectedList = new LegacyScrollList(cx - 50, cy - 115, 100, 200, selectedLabels());

        addRenderableWidget(Button.builder(Component.translatable("gui.loliAdd"), b -> {
            if (allList.selected >= view.size()) return;
            selected.add(new Sel<>(view.get(allList.selected), parseLevel()));
            selectedList.setLabels(selectedLabels());
            selectedList.selected = selected.size() - 1;
            removeButton.active = true;
        }).bounds(cx + 60, cy - 95, 100, 20).build());

        removeButton = addRenderableWidget(Button.builder(Component.translatable("gui.loliRemove"), b -> {
            if (selected.isEmpty()) return;
            selected.remove(Math.max(0, Math.min(selectedList.selected, selected.size() - 1)));
            selectedList.setLabels(selectedLabels());
            removeButton.active = !selected.isEmpty();
        }).bounds(cx + 60, cy - 65, 100, 20).build());
        removeButton.active = !selected.isEmpty();

        levelField = new EditBox(font, cx + 60, cy - 35, 100, 20, Component.empty());
        levelField.setMaxLength(levelMaxLength);
        levelField.setValue(defaultLevel);
        addRenderableWidget(levelField);

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            apply();
            onClose();
        }).bounds(cx - 160, cy + 95, 320, 20).build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (allList != null && allList.mouseClicked(mouseX, mouseY, button)) return true;
        if (selectedList != null && selectedList.mouseClicked(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double delta) {
        if (allList != null && allList.mouseScrolled(mouseX, mouseY, delta)) return true;
        if (selectedList != null && selectedList.mouseScrolled(mouseX, mouseY, delta)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontalDelta, delta);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (allList != null && allList.mouseDragged(mouseX, mouseY, button)) return true;
        if (selectedList != null && selectedList.mouseDragged(mouseX, mouseY, button)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = false;
        if (allList != null && allList.mouseReleased(mouseX, mouseY, button)) handled = true;
        if (selectedList != null && selectedList.mouseReleased(mouseX, mouseY, button)) handled = true;
        return handled || super.mouseReleased(mouseX, mouseY, button);
    }

        /** 背景由 render() 里统一绘制；覆盖掉原版实现，避免 1.21 的世界模糊/暗色遮罩盖住内容。 */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 世界可能晚于界面就绪（附魔列表依赖世界的动态注册表），每帧补一次加载。
        ensureLoaded();
        // 背景只画半透明纯色底：1.21.1 的 Screen#renderBackground 会走模糊管线，
        // 内容层（文字/列表）会被一起糊掉，这里显式 fill 保证内容清晰。
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        if (allList != null) {
            allList.render(graphics, font, mouseX, mouseY);
            selectedList.render(graphics, font, mouseX, mouseY);
        }
        graphics.drawString(font, headerLabel, width / 2 + 60, height / 2 - 110, 0xFFFFFFFF, false);
        graphics.drawString(font, LEVEL_LABEL, width / 2 + 60, height / 2 - 47, 0xFFA0A0A0, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean isPauseScreen() { return false; }
}

/** 原版 GUILoliEnchantment：左侧全部附魔、中间已选、右侧添加/移除与等级。 */
class LegacyEnchantmentScreen extends LegacyDualListScreen<Holder<Enchantment>> {

    private final Map<Holder<Enchantment>, Integer> initial = new LinkedHashMap<>();

    LegacyEnchantmentScreen() {
        super(Component.translatable("screen.lolipickaxe.enchantment"), "gui.loliEnch", "1", 4);
    }

    @Override
    protected boolean loadInitial() {
        // 1.21.1 的附魔是数据包提供的动态注册表，静态/空的 RegistryAccess 里根本没有这一项
        // （会抛 Missing registry: minecraft:enchantment）。只能从当前世界的 registryAccess() 取；
        // 世界还没就绪时返回 false，交给 ensureLoaded() 在之后的帧里重试。
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        var registry = level.registryAccess()
                .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        registry.listElements().forEach(all::add);
        ItemStack stack = heldStack();
        initial.clear();
        for (var entry : stack.getEnchantments().entrySet()) {
            initial.put(entry.getKey(), entry.getIntValue());
        }
        for (Map.Entry<Holder<Enchantment>, Integer> e : initial.entrySet()) {
            selected.add(new Sel<>(e.getKey(), e.getValue()));
        }
        return true;
    }

    private static ItemStack heldStack() {
        return Minecraft.getInstance().player == null
                ? ItemStack.EMPTY : Minecraft.getInstance().player.getMainHandItem();
    }

    @Override protected Component label(Holder<Enchantment> ench) { return Enchantment.getFullname(ench, 1); }

    @Override protected String searchText(Holder<Enchantment> ench) { return label(ench).getString(); }

    @Override
    protected int parseLevel() {
        try {
            int v = Integer.parseInt(levelField.getValue().trim());
            return Math.max(1, Math.min(v, LoliConfig.enchantmentCap));
        } catch (Exception e) {
            return 1;
        }
    }

    @Override
    protected List<Component> selectedLabels() {
        List<Component> out = new ArrayList<>(selected.size());
        for (Sel<Holder<Enchantment>> entry : selected) {
            Holder<Enchantment> ench = entry.value();
            Component name = Enchantment.getFullname(ench, 1);
            int max = ench.value().getMaxLevel();
            int shown = max == 1 && entry.level() == 1 ? 0 : entry.level();
            if (shown > 0) {
                out.add(Component.empty().append(name)
                        .append(Component.literal(" " + RomanNumerals.toRoman(shown)).withStyle(ChatFormatting.GOLD)));
            } else {
                out.add(name);
            }
        }
        return out;
    }

    @Override
    protected void apply() {
        Set<Holder<Enchantment>> keys = new LinkedHashSet<>(initial.keySet());
        for (Sel<Holder<Enchantment>> entry : selected) keys.add(entry.value());
        for (Holder<Enchantment> ench : keys) {
            int before = initial.getOrDefault(ench, 0);
            int now = 0;
            for (Sel<Holder<Enchantment>> entry : selected) {
                if (entry.value() == ench) { now = entry.level(); break; }
            }
            if (before != now) {
                var key = ench.unwrapKey().orElse(null);
                if (key != null) ModNetwork.sendEnchant(key.location().toString(), now);
            }
        }
    }
}

/** 原版 GUILoliPotion：结构与附魔页一致，等级 0 起。 */
class LegacyPotionScreen extends LegacyDualListScreen<MobEffect> {

    LegacyPotionScreen() {
        super(Component.translatable("screen.lolipickaxe.potion"), "gui.loliPotion", "0", 3);
    }

    @Override
    protected boolean loadInitial() {
        for (MobEffect effect : BuiltInRegistries.MOB_EFFECT) all.add(effect);
        readStoredPotions();
        return true;
    }

    private void readStoredPotions() {
        ItemStack stack = Minecraft.getInstance().player == null
                ? ItemStack.EMPTY : Minecraft.getInstance().player.getMainHandItem();
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag == null || !tag.contains("LoliPotion", 9)) return;
        ListTag list = tag.getList("LoliPotion", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            MobEffect effect = BuiltInRegistries.MOB_EFFECT
                    .getOptional(ResourceLocation.tryParse(entry.getString("id"))).orElse(null);
            if (effect != null) selected.add(new Sel<>(effect, entry.getInt("lvl")));
        }
    }

    @Override protected Component label(MobEffect effect) { return Component.translatable(effect.getDescriptionId()); }

    @Override protected String searchText(MobEffect effect) { return label(effect).getString(); }

    @Override
    protected int parseLevel() {
        try {
            return Math.max(0, Math.min(Integer.parseInt(levelField.getValue().trim()), 10));
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    protected List<Component> selectedLabels() {
        List<Component> out = new ArrayList<>(selected.size());
        for (Sel<MobEffect> entry : selected) {
            out.add(Component.empty().append(label(entry.value()))
                    .append(Component.literal(" " + RomanNumerals.toRoman(entry.level() + 1)).withStyle(ChatFormatting.GREEN)));
        }
        return out;
    }

    @Override
    protected void apply() {
        List<String> ids = new ArrayList<>(selected.size());
        List<Integer> levels = new ArrayList<>(selected.size());
        for (Sel<MobEffect> entry : selected) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(entry.value());
            if (id == null) continue;
            ids.add(id.toString());
            levels.add(entry.level());
        }
        ModNetwork.sendPotions(ids, levels);
    }
}

/** 跨世界传送：可展开的半透明暗灰维度下拉条 + 世界 ID 输入 + 高精度坐标。 */
class LegacySpaceFoldingScreen extends Screen {

    private final List<ResourceLocation> dimensions = new ArrayList<>();
    /** 与 dimensions 一一对应的显示文本（维度名 + ID，已裁切），init 时算一次。 */
    private final List<String> dimensionLabels = new ArrayList<>();
    private String selectedLabel = "";
    private ResourceLocation selectedDim;
    private EditBox dimField, xField, yField, zField;
    /** X/Y/Z 三个输入框的数组视图，避免每帧 List.of(...)。 */
    private EditBox[] coordinates = new EditBox[0];
    private boolean relative;
    private Button absoluteButton, relativeButton;

    private boolean dropdownOpen;
    private int dropdownScroll;
    private static final int ROW = 16;
    private static final int VISIBLE_ROWS = 7;

    private int barX, barY, barW, barH;

    LegacySpaceFoldingScreen() {
        super(Component.translatable("screen.lolipickaxe.space_folding"));
    }

    @Override
    public void init() {
        clearWidgets();
        dimensions.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            dimensions.addAll(mc.getConnection().levels().stream()
                    .map(k -> k.location()).sorted(Comparator.comparing(ResourceLocation::toString)).toList());
        }
        ResourceLocation current = mc.level == null ? null : mc.level.dimension().location();
        if (selectedDim == null || !dimensions.contains(selectedDim)) selectedDim = current;

        int cx = width / 2;
        int cy = height / 2;
        barW = 300;
        barH = 18;
        barX = cx - barW / 2;
        barY = cy - 108;
        // 维度显示文本只在初始化时构建，渲染时直接取缓存。
        rebuildDimensionLabels();
        dropdownScroll = Math.max(0, Math.min(dropdownScroll, Math.max(0, dimensions.size() - VISIBLE_ROWS)));

        dimField = new EditBox(font, barX, barY + barH + 4, barW, 18, Component.empty());
        dimField.setMaxLength(256);
        dimField.setHint(Component.literal("世界ID，如 minecraft:overworld"));
        addRenderableWidget(dimField);

        int fieldY = barY + barH + 34;
        xField = new EditBox(font, barX, fieldY, 92, 18, Component.empty());
        yField = new EditBox(font, barX + 104, fieldY, 92, 18, Component.empty());
        zField = new EditBox(font, barX + 208, fieldY, 92, 18, Component.empty());
        coordinates = new EditBox[]{xField, yField, zField};
        for (EditBox field : coordinates) {
            field.setMaxLength(512); // 允许非常长的小数
            addRenderableWidget(field);
        }
        // 绝对坐标显示当前位置；相对坐标显示 0。
        updateCoordinateFields();
        for (EditBox field : coordinates) {
            field.setCursorPosition(0);
            field.setHighlightPos(0);
        }

        int buttonY = fieldY + 26;
        absoluteButton = addRenderableWidget(Button.builder(Component.translatable("gui.loliAbsolute"), b -> {
            relative = false;
            b.active = false;
            relativeButton.active = true;
            updateCoordinateFields();
        }).bounds(barX, buttonY, 92, 20).build());
        relativeButton = addRenderableWidget(Button.builder(Component.translatable("gui.loliRelative"), b -> {
            relative = true;
            b.active = false;
            absoluteButton.active = true;
            updateCoordinateFields();
        }).bounds(barX + 104, buttonY, 92, 20).build());
        // 当前模式对应的按钮置灰；窗口尺寸变化后重新 init 也要保持一致。
        absoluteButton.active = relative;
        relativeButton.active = !relative;

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            teleport();
            onClose();
        }).bounds(barX + 208, buttonY, 92, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(barX, buttonY + 26, barW, 20).build());
    }

    private static String coordinate(double value) {
        return Double.toString(value);
    }

    /** 维度名和 ID 的显示文本只在 init 时拼一次。 */
    private void rebuildDimensionLabels() {
        dimensionLabels.clear();
        for (ResourceLocation id : dimensions) {
            String name = dimensionName(id).getString();
            dimensionLabels.add(trim(name + "  (" + id + ")", barW - 8));
        }
        selectedLabel = selectedDim == null
                ? Component.translatable("screen.lolipickaxe.select_dimension").getString()
                : selectedDim.toString();
    }

    private void updateCoordinateFields() {
        if (coordinates.length < 3) return;
        Minecraft mc = Minecraft.getInstance();
        double x = relative || mc.player == null ? 0.0D : mc.player.getX();
        double y = relative || mc.player == null ? 0.0D : mc.player.getY();
        double z = relative || mc.player == null ? 0.0D : mc.player.getZ();
        coordinates[0].setValue(coordinate(x));
        coordinates[1].setValue(coordinate(y));
        coordinates[2].setValue(coordinate(z));
        for (EditBox field : coordinates) {
            field.setCursorPosition(0);
            field.setHighlightPos(0);
        }
    }

    private static Component dimensionName(ResourceLocation id) {
        String key = "dimension." + id.getNamespace() + "." + id.getPath();
        Component translated = Component.translatable(key);
        return translated.getString().equals(key)
                ? Component.literal(id.toString()) : translated;
    }

    private void teleport() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String dim = dimField.getValue().trim();
        if (dim.isEmpty()) dim = selectedDim == null ? "" : selectedDim.toString();
        if (dim.isEmpty()) return;
        try {
            double x = Double.parseDouble(xField.getValue().trim());
            double y = Double.parseDouble(yField.getValue().trim());
            double z = Double.parseDouble(zField.getValue().trim());
            if (relative) {
                x += mc.player.getX();
                y += mc.player.getY();
                z += mc.player.getZ();
            }
            ModNetwork.sendSpaceFolding(dim, x, y, z);
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Minecraft mc = Minecraft.getInstance();
        if (mouseX >= barX && mouseX < barX + barW && mouseY >= barY && mouseY < barY + barH) {
            dropdownOpen = !dropdownOpen;
            return true;
        }
        if (dropdownOpen) {
            int listY = barY + barH;
            if (mouseX >= barX && mouseX < barX + barW && mouseY >= listY) {
                int index = dropdownScroll + (int) ((mouseY - listY) / ROW);
                if (index >= 0 && index < dimensions.size() && (mouseY - listY) < VISIBLE_ROWS * ROW) {
                    selectedDim = dimensions.get(index);
                    selectedLabel = selectedDim.toString();
                    dimField.setValue("");
                    dropdownOpen = false;
                    return true;
                }
                return true;
            }
            dropdownOpen = false;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double delta) {
        if (dropdownOpen && mouseX >= barX && mouseX < barX + barW && mouseY >= barY
                && mouseY < barY + barH + VISIBLE_ROWS * ROW) {
            int max = Math.max(0, dimensions.size() - VISIBLE_ROWS);
            dropdownScroll = Math.max(0, Math.min(max, dropdownScroll - (int) Math.signum(delta)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalDelta, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (dimField.isFocused() && dimField.keyPressed(keyCode, scanCode, modifiers)) return true;
        for (EditBox field : coordinates) {
            if (field.isFocused() && field.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

        /** 背景由 render() 里统一绘制；覆盖掉原版实现，避免 1.21 的世界模糊/暗色遮罩盖住内容。 */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 背景只画半透明纯色底：1.21.1 的 Screen#renderBackground 会走模糊管线，
        // 内容层（文字/列表）会被一起糊掉，这里显式 fill 保证内容清晰。
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        int cx = width / 2;
        int cy = height / 2;
        // 不透明底板，避免世界与下层文字透出来和输入框/列表文字互相覆盖。
        graphics.fill(cx - 170, cy - 130, cx + 170, cy + 58, 0xFF202020);

        // 下拉展开时隐藏输入框，列表不再和输入框文字叠在一起。
        boolean fieldsVisible = !dropdownOpen;
        dimField.visible = fieldsVisible;
        xField.visible = fieldsVisible;
        yField.visible = fieldsVisible;
        zField.visible = fieldsVisible;

        // 输入框自身再垫一层不透明背景。
        graphics.fill(barX - 1, dimField.getY() - 1, barX + barW + 1, dimField.getY() + 19, 0xFF000000);
        for (EditBox field : coordinates) {
            graphics.fill(field.getX() - 1, field.getY() - 1, field.getX() + field.getWidth() + 1, field.getY() + 19, 0xFF000000);
        }

        // 半透明暗灰长条：点击展开已注册维度。
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF303030);
        graphics.fill(barX, barY, barX + barW, barY + 1, 0xFF606060);
        graphics.drawString(font, selectedLabel, barX + 4, barY + 5, 0xFFE0E0E0, false);
        graphics.drawString(font, dropdownOpen ? "▲" : "▼", barX + barW - 12, barY + 5, 0xFFE0E0E0, false);

        if (!dropdownOpen) {
            graphics.drawString(font, "X", barX, xField.getY() - 9, 0xFFAAAAAA, false);
            graphics.drawString(font, "Y", barX + 104, yField.getY() - 9, 0xFFAAAAAA, false);
            graphics.drawString(font, "Z", barX + 208, zField.getY() - 9, 0xFFAAAAAA, false);
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        // 下拉列表必须在所有输入框/按钮之后绘制，否则会被它们覆盖。
        if (dropdownOpen) {
            int listY = barY + barH;
            int rows = Math.min(VISIBLE_ROWS, Math.max(0, dimensions.size() - dropdownScroll));
            graphics.fill(barX - 1, listY - 1, barX + barW + 1, listY + rows * ROW + 1, 0xFF101010);
            graphics.fill(barX, listY, barX + barW, listY + rows * ROW, 0xFF202020);
            for (int i = 0; i < rows; i++) {
                int index = dropdownScroll + i;
                int rowY = listY + i * ROW;
                boolean hover = mouseX >= barX && mouseX < barX + barW && mouseY >= rowY && mouseY < rowY + ROW;
                if (hover) graphics.fill(barX, rowY, barX + barW, rowY + ROW, 0xFF3A3A8C);
                graphics.drawString(font, dimensionLabels.get(index), barX + 4, rowY + 4, 0xFFFFFFFF, false);
            }
            graphics.drawString(font, "▲", barX + barW - 12, barY + 5, 0xFFE0E0E0, false);
        }
    }

    private String trim(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - 8)) + "…";
    }

    @Override public boolean isPauseScreen() { return false; }
}

/** 原版 GUILoliCardOnlineConfig：220x90 背景，网址输入框 + 完成。 */
class LegacyCardOnlineConfigScreen extends Screen {

    /** 固定标题只建一次。 */
    private static final Component TITLE = Component.translatable("gui.loliCardOnline");

    private final ItemStack stack;
    private EditBox urlField;

    LegacyCardOnlineConfigScreen(ItemStack stack) {
        super(Component.translatable("gui.loliCardOnline"));
        this.stack = stack;
    }

    @Override
    public void init() {
        clearWidgets();
        int cx = width / 2;
        int cy = height / 2;
        urlField = new EditBox(font, cx - 80, cy - 20, 160, 20, Component.empty());
        urlField.setMaxLength(500);
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag != null && tag.contains("ImageUrl")) urlField.setValue(tag.getString("ImageUrl"));
        urlField.setFocused(true);
        addRenderableWidget(urlField);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            ModNetwork.sendCardUrl(urlField.getValue());
            onClose();
        }).bounds(cx - 100, cy + 10, 200, 20).build());
    }

        /** 背景由 render() 里统一绘制；覆盖掉原版实现，避免 1.21 的世界模糊/暗色遮罩盖住内容。 */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 背景只画半透明纯色底：1.21.1 的 Screen#renderBackground 会走模糊管线，
        // 内容层（文字/列表）会被一起糊掉，这里显式 fill 保证内容清晰。
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, LegacyTextures.CARD_ONLINE_CONFIG, (width - 220) / 2, (height - 100) / 2, 0.0F, 0.0F, 220, 90, 256, 256);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, TITLE, width / 2, height / 2 - 40, 0xFFFFFFFF);
    }

    @Override public boolean isPauseScreen() { return false; }
}

final class RomanNumerals {

    private static final int[] VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] SYMBOLS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

    static String toRoman(int value) {
        if (value <= 0) return "0";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < VALUES.length && value > 0; i++) {
            while (value >= VALUES[i]) {
                value -= VALUES[i];
                out.append(SYMBOLS[i]);
            }
        }
        return out.toString();
    }

    private RomanNumerals() {}
}
