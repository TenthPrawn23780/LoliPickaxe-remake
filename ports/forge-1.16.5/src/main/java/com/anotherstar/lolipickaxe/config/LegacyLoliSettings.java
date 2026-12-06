package com.anotherstar.lolipickaxe.config;

import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;

/**
 * 单把普通萝莉的独立配置（1.16.5 简化版），存在物品 NBT 的 LoliSettings 下。
 *
 * <p>核心层当前只读取全局 {@link LoliConfig}，这里保留完整的字段与 read/write
 * 签名，便于后续界面层接入。为避免 1.16.5 NBT 类型常量映射差异，读取用
 * contains + 默认值的宽松方式，损坏数据一律退回安全默认。</p>
 */
public final class LegacyLoliSettings {

    public static final String TAG = "LoliSettings";

    public int attackRange = 6;
    public int leftAttackRange = 6;
    public boolean counterAttack = true;
    public boolean autoStore = true;
    public boolean autoFurnace = true;
    public boolean debuffImmunity = true;
    public boolean attackAllEntities = false;

    public static LegacyLoliSettings read(ItemStack stack) {
        LegacyLoliSettings settings = new LegacyLoliSettings();
        if (stack == null || stack.isEmpty()) return settings;
        boolean hasStorage = LoliPickaxeLevels.get(stack,
                com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR) > 0;
        settings.autoStore = hasStorage;
        CompoundNBT tag = stack.getTag();
        if (tag == null || !tag.contains(TAG)) return settings;
        try {
            CompoundNBT t = tag.getCompound(TAG);
            settings.attackRange = Math.max(0, t.getInt("attackRange"));
            settings.leftAttackRange = Math.max(0, t.getInt("leftAttackRange"));
            settings.counterAttack = t.getBoolean("counterAttack");
            settings.autoStore = t.getBoolean("autoStore");
            settings.autoFurnace = t.getBoolean("autoFurnace");
            settings.debuffImmunity = t.getBoolean("debuffImmunity");
            settings.attackAllEntities = t.getBoolean("attackAllEntities");
        } catch (Exception ignored) {
            LegacyLoliSettings fallback = new LegacyLoliSettings();
            fallback.autoStore = hasStorage;
            return fallback;
        }
        return settings;
    }

    public void write(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        CompoundNBT t = new CompoundNBT();
        t.putInt("attackRange", attackRange);
        t.putInt("leftAttackRange", leftAttackRange);
        t.putBoolean("counterAttack", counterAttack);
        t.putBoolean("autoStore", autoStore);
        t.putBoolean("autoFurnace", autoFurnace);
        t.putBoolean("debuffImmunity", debuffImmunity);
        t.putBoolean("attackAllEntities", attackAllEntities);
        stack.getOrCreateTag().put(TAG, t);
    }
}
