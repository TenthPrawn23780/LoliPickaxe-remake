package com.anotherstar.lolipickaxe.config;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;

/**
 * 单把「普通萝莉」的独立配置，存在物品 NBT 的 LoliSettings 下。
 * 氪金萝莉不使用这里的配置，仍走全局配置。
 *
 * 读写都按 NBT 类型逐项校验：存档被改坏、键类型不对、整体不是复合标签时
 * 一律退回默认值，绝不让异常抛到 tick / 界面线程里。
 */
public final class LegacyLoliSettings {

    public static final String TAG = "LoliSettings";

    public int attackRange = 6;
    public int leftAttackRange = 6;
    public boolean counterAttack = true;
    public boolean autoStore = true;
    public boolean autoFurnace = true;
    /** 状态升级满级时免疫负面效果。 */
    public boolean debuffImmunity = true;
    /** 范围攻击是否对全部实体生效（否则只打怪物）。 */
    public boolean attackAllEntities = false;

    public static LegacyLoliSettings read(ItemStack stack) {
        LegacyLoliSettings s = new LegacyLoliSettings();
        boolean hasStorage = false;
        try {
            if (stack == null || stack.isEmpty()) return s;
            // 没有储存室升级（下界之星）时，自动存入默认关闭，避免把掉落塞进看不见的页。
            hasStorage = LoliPickaxeLevels.get(stack, com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR) > 0;
            s.autoStore = hasStorage;
            CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
            // 必须是复合标签；被写坏成字符串 / 列表时直接按默认值处理。
            if (tag == null || !tag.contains(TAG, Tag.TAG_COMPOUND)) return s;
            CompoundTag t = tag.getCompound(TAG);
            s.attackRange = readInt(t, "attackRange", 6);
            s.leftAttackRange = readInt(t, "leftAttackRange", 6);
            s.counterAttack = readBoolean(t, "counterAttack", true);
            s.autoStore = readBoolean(t, "autoStore", hasStorage);
            s.autoFurnace = readBoolean(t, "autoFurnace", true);
            s.debuffImmunity = readBoolean(t, "debuffImmunity", true);
            s.attackAllEntities = readBoolean(t, "attackAllEntities", false);
            return s;
        } catch (Exception e) {
            // 任意一项读坏：整体退回默认值（自动收纳仍按有没有储存室升级决定）。
            LegacyLoliSettings fallback = new LegacyLoliSettings();
            fallback.autoStore = hasStorage;
            return fallback;
        }
    }

    /** 读非负整数；键不存在或类型不是数字时用默认值。 */
    private static int readInt(CompoundTag tag, String key, int def) {
        if (!tag.contains(key, Tag.TAG_ANY_NUMERIC)) return def;
        return Math.max(0, tag.getInt(key));
    }

    /** 读布尔；键不存在或类型不是 byte 时用默认值。 */
    private static boolean readBoolean(CompoundTag tag, String key, boolean def) {
        if (!tag.contains(key, Tag.TAG_BYTE)) return def;
        return tag.getBoolean(key);
    }

    public void write(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putInt("attackRange", attackRange);
        t.putInt("leftAttackRange", leftAttackRange);
        t.putBoolean("counterAttack", counterAttack);
        t.putBoolean("autoStore", autoStore);
        t.putBoolean("autoFurnace", autoFurnace);
        t.putBoolean("debuffImmunity", debuffImmunity);
        t.putBoolean("attackAllEntities", attackAllEntities);
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        tag.put(TAG, t);
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
    }

    /** 服务端按键写入单个配置项。任何解析失败都返回 false，不改动物品。 */
    public static boolean set(ItemStack stack, String key, String value) {
        if (stack == null || stack.isEmpty() || key == null || value == null) return false;
        try {
            LegacyLoliSettings s = read(stack);
            // 布尔只认 true / false，避免把 "flase" 这类笔误静默当成 false。
            Boolean bool = parseBool(value);
            switch (key) {
                case "attackRange" -> s.attackRange = clampRange(stack, value);
                case "leftAttackRange" -> s.leftAttackRange = clampRange(stack, value);
                case "counterAttack" -> {
                    if (bool == null) return false;
                    s.counterAttack = bool;
                }
                case "autoStore" -> {
                    if (bool == null) return false;
                    s.autoStore = bool;
                }
                case "autoFurnace" -> {
                    if (bool == null) return false;
                    s.autoFurnace = bool;
                }
                case "debuffImmunity" -> {
                    if (bool == null) return false;
                    s.debuffImmunity = bool;
                }
                case "attackAllEntities" -> {
                    if (bool == null) return false;
                    s.attackAllEntities = bool;
                }
                // 挖掘范围直接写物品当前半径，并钳制到该萝莉当前可达到的上限。
                case "diggingRange" -> {
                    int v = Math.max(0, Math.min(
                            com.anotherstar.lolipickaxe.event.MiningEvents.maxRangeOf(stack),
                            Integer.parseInt(value.trim())));
                    CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
                    tag.putInt(com.anotherstar.lolipickaxe.event.MiningEvents.TAG_RANGE, v);
                    com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
                    return true;
                }
                // 专属性开关存在物品根 NBT。
                case "creatorOnly" -> {
                    if (bool == null) return false;
                    com.anotherstar.lolipickaxe.core.Factorial.setCreatorOnly(stack, bool);
                    return true;
                }
                default -> { return false; }
            }
            s.write(stack);
            return true;
        } catch (Exception e) {
            // 数字格式错误、NBT 被写坏：当作无效操作。
            return false;
        }
    }

    /** 严格的布尔解析：只接受 true / false（忽略大小写），其它写法返回 null。 */
    private static Boolean parseBool(String value) {
        String text = value.trim();
        if ("true".equalsIgnoreCase(text)) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(text)) return Boolean.FALSE;
        return null;
    }

    /** 攻击范围上限：装了阶乘集合取阶乘加成值，否则取石英（范围攻击）升级值。 */
    private static int clampRange(ItemStack stack, String value) {
        int v = Math.max(0, Integer.parseInt(value.trim()));
        int max;
        if (com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0) {
            max = com.anotherstar.lolipickaxe.core.Factorial.toInt(
                    com.anotherstar.lolipickaxe.core.Factorial.hitRange(stack));
        } else {
            max = com.anotherstar.lolipickaxe.core.LoliValues.hitRange(
                    com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                            stack, com.anotherstar.lolipickaxe.item.UpgradeType.QUARTZ));
        }
        return Math.min(v, Math.max(0, max));
    }

    public static String get(ItemStack stack, String key) {
        if (key == null) return "";
        LegacyLoliSettings s = read(stack);
        return switch (key) {
            case "attackRange" -> String.valueOf(s.attackRange);
            case "leftAttackRange" -> String.valueOf(s.leftAttackRange);
            case "counterAttack" -> String.valueOf(s.counterAttack);
            case "autoStore" -> String.valueOf(s.autoStore);
            case "autoFurnace" -> String.valueOf(s.autoFurnace);
            case "debuffImmunity" -> String.valueOf(s.debuffImmunity);
            case "attackAllEntities" -> String.valueOf(s.attackAllEntities);
            case "diggingRange" -> String.valueOf(com.anotherstar.lolipickaxe.event.MiningEvents.rangeOf(stack));
            case "creatorOnly" -> String.valueOf(com.anotherstar.lolipickaxe.core.Factorial.creatorOnly(stack));
            default -> "";
        };
    }

    public static boolean isBoolean(String key) {
        return !"attackRange".equals(key) && !"leftAttackRange".equals(key) && !"diggingRange".equals(key);
    }
}
