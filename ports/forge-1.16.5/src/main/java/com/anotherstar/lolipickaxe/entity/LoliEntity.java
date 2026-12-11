package com.anotherstar.lolipickaxe.entity;

/**
 * 萝莉实体的 1.16.5 最小 stub。
 *
 * <p>核心战斗层只把它当作一个可被 {@code instanceof} 判定的 LivingEntity 子类，
 * 用来标记“绝对防御实体”。这里保留 LivingEntity 继承关系即可，
 * 真实 AI / 属性 / 召唤逻辑留待后续接入注册表时实现。</p>
 */
public class LoliEntity extends net.minecraft.entity.MobEntity {

    /** 存活超过 10 分钟仍未清理的实体视为异常（与 1.20.1 的判定一致）。 */
    public static final int BUGGED_TICKS = 20 * 60 * 10;

    public LoliEntity(net.minecraft.entity.EntityType<? extends net.minecraft.entity.MobEntity> type,
                      net.minecraft.world.World world) {
        super(type, world);
    }

    /**
     * 1.16.5 的属性构建器类型是 {@code AttributeModifierMap.MutableAttribute}
     *（1.17 起才改名为 {@code AttributeSupplier.Builder} 并迁移到 world.entity 包）。
     */
    public static net.minecraft.entity.ai.attributes.AttributeModifierMap.MutableAttribute createAttributes() {
        return net.minecraft.entity.MobEntity.createMobAttributes();
    }

    /**
     * 实体是否处于「卡住/失控」状态：显式打了 bugged 标签，或寿命超过 10 分钟。
     * 清理道具只处理这种实体，正常萝莉不会被误删。
     */
    public boolean isBugged() {
        return getTags().contains("bugged") || this.tickCount > BUGGED_TICKS;
    }
}
