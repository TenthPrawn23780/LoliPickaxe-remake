package com.anotherstar.lolipickaxe.registry;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.RegistryKey;

/**
 * 伤害来源（1.16.5）。
 *
 * <p>1.16.5 **没有**伤害类型注册表（{@code data/*&#47;damage_type} 是 1.19.4+ 的东西），
 * 所以这里不用 {@code RegistryKey<DamageType>}，而是直接造带 bypass 标记的
 * {@link DamageSource}：真实伤害绕过护甲 / 附魔 / 抗性 / 无敌帧，
 * 与 1.20.1 用 damage_type 标签声明的效果一致。</p>
 */
public final class ModDamageTypes {

    /** 真实伤害（范围采集 / 范围击杀用）。 */
    public static final String LOLI_AREA = "loli_area";
    /** 通用判死（专治吞伤害 / 锁血）。 */
    public static final String LOLI_KILL = "loli_kill";
    /** 普通萝莉命中。 */
    public static final String LOLI = "loli";

    /** 真实伤害来源：直接对实体造成，绕过一切减伤。 */
    public static DamageSource loliArea(Entity attacker) {
        return tagged(LOLI_AREA, attacker);
    }

    /** 判死来源：绕过无敌与抗性。 */
    public static DamageSource loliKill(Entity attacker) {
        return tagged(LOLI_KILL, attacker);
    }

    /** 普通萝莉伤害来源。 */
    public static DamageSource loli(Entity attacker) {
        return tagged(LOLI, attacker);
    }

    /** 是否由本模组的真实伤害造成（防止真伤再触发真伤，无限递归）。 */
    public static boolean isLoliArea(DamageSource source) {
        return is(source, LOLI_AREA);
    }

    public static boolean isLoliKill(DamageSource source) {
        return is(source, LOLI_KILL);
    }

    /** 按伤害类型字符串比较；null 安全。 */
    public static boolean is(DamageSource source, String type) {
        return source != null && type != null && type.equals(source.getDamageType());
    }

    private static DamageSource tagged(String type, Entity attacker) {
        DamageSource source = attacker == null
                ? new DamageSource(type)
                : new EntityDamageSource(type, attacker);
        // 1.16.5 的链式 bypass：护甲 / 抗性 / 无敌帧 / 魔法（附魔保护）全部跳过。
        source.setDamageBypassesArmor();
        source.setDamageIsAbsolute();
        source.setMagicDamage();
        return source;
    }

    /** 死亡消息的本地化键（与 1.20.1 的 damage_type 翻译键保持一致）。 */
    public static ITextComponent deathMessage(String type, LivingEntity target, Entity attacker) {
        return new TranslationTextComponent("death.attack." + type, target.getDisplayName(),
                attacker == null ? "" : attacker.getDisplayName());
    }

    private ModDamageTypes() {}
}
