package com.anotherstar.lolipickaxe.config;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * 单把「普通萝莉」的独立配置，存在物品 NBT 的 LoliSettings 下。
 * 氪金萝莉不使用这里的配置，仍走全局配置。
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
        // 没有储存室升级（下界之星）时，自动存入默认关闭，避免把掉落塞进看不见的页。
        boolean hasStorage = com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                stack, com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR) > 0;
        s.autoStore = hasStorage;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag == null || !tag.contains(TAG)) return s;
        CompoundTag t = tag.getCompound(TAG);
        s.attackRange = t.contains("attackRange") ? Math.max(0, t.getInt("attackRange")) : 6;
        s.leftAttackRange = t.contains("leftAttackRange") ? Math.max(0, t.getInt("leftAttackRange")) : 6;
        s.counterAttack = !t.contains("counterAttack") || t.getBoolean("counterAttack");
        s.autoStore = t.contains("autoStore") ? t.getBoolean("autoStore") : hasStorage;
        s.autoFurnace = !t.contains("autoFurnace") || t.getBoolean("autoFurnace");
        s.debuffImmunity = !t.contains("debuffImmunity") || t.getBoolean("debuffImmunity");
        s.attackAllEntities = t.contains("attackAllEntities") && t.getBoolean("attackAllEntities");
        return s;
    }

    public void write(ItemStack stack) {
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

    /** 服务端按键写入单个配置项。 */
    public static boolean set(ItemStack stack, String key, String value) {
        LegacyLoliSettings s = read(stack);
        try {
            switch (key) {
                case "attackRange" -> s.attackRange = clampRange(stack, value);
                case "leftAttackRange" -> s.leftAttackRange = clampRange(stack, value);
                case "counterAttack" -> s.counterAttack = Boolean.parseBoolean(value.trim());
                case "autoStore" -> s.autoStore = Boolean.parseBoolean(value.trim());
                case "autoFurnace" -> s.autoFurnace = Boolean.parseBoolean(value.trim());
                case "debuffImmunity" -> s.debuffImmunity = Boolean.parseBoolean(value.trim());
                case "attackAllEntities" -> s.attackAllEntities = Boolean.parseBoolean(value.trim());
                // 挖掘范围直接写物品当前半径，并钳制到该萝莉当前可达到的上限。
                case "diggingRange" -> {
                    int v = Math.max(0, Math.min(
                            com.anotherstar.lolipickaxe.event.LegacyMiningEvents.maxRangeOf(stack),
                            Integer.parseInt(value.trim())));
                    CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
                    tag.putInt(com.anotherstar.lolipickaxe.event.LegacyMiningEvents.TAG_RANGE, v);
                    com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
                    return true;
                }
                // 专属性开关存在物品根 NBT。
                case "creatorOnly" -> {
                    com.anotherstar.lolipickaxe.ability.Factorial.setCreatorOnly(stack, Boolean.parseBoolean(value.trim()));
                    return true;
                }
                default -> { return false; }
            }
        } catch (Exception e) {
            return false;
        }
        s.write(stack);
        return true;
    }

    /** 攻击范围上限：装了阶乘集合取阶乘加成值，否则取石英（范围攻击）升级值。 */
    private static int clampRange(ItemStack stack, String value) {
        int v = Math.max(0, Integer.parseInt(value.trim()));
        int max;
        if (com.anotherstar.lolipickaxe.ability.Factorial.level(stack) > 0) {
            max = com.anotherstar.lolipickaxe.ability.Factorial.toInt(
                    com.anotherstar.lolipickaxe.ability.Factorial.hitRange(stack));
        } else {
            max = com.anotherstar.lolipickaxe.ability.LoliValues.hitRange(
                    com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                            stack, com.anotherstar.lolipickaxe.item.UpgradeType.QUARTZ));
        }
        return Math.min(v, Math.max(0, max));
    }

    public static String get(ItemStack stack, String key) {
        LegacyLoliSettings s = read(stack);
        return switch (key) {
            case "attackRange" -> String.valueOf(s.attackRange);
            case "leftAttackRange" -> String.valueOf(s.leftAttackRange);
            case "counterAttack" -> String.valueOf(s.counterAttack);
            case "autoStore" -> String.valueOf(s.autoStore);
            case "autoFurnace" -> String.valueOf(s.autoFurnace);
            case "debuffImmunity" -> String.valueOf(s.debuffImmunity);
            case "attackAllEntities" -> String.valueOf(s.attackAllEntities);
            case "diggingRange" -> String.valueOf(com.anotherstar.lolipickaxe.event.LegacyMiningEvents.rangeOf(stack));
            case "creatorOnly" -> String.valueOf(com.anotherstar.lolipickaxe.ability.Factorial.creatorOnly(stack));
            default -> "";
        };
    }

    public static boolean isBoolean(String key) {
        return !"attackRange".equals(key) && !"leftAttackRange".equals(key) && !"diggingRange".equals(key);
    }
}
