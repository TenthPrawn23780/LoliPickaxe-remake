package com.anotherstar.lolipickaxe.entity;

/**
 * 萝莉实体的 1.16.5 最小 stub。
 *
 * <p>核心战斗层只把它当作一个可被 {@code instanceof} 判定的 LivingEntity 子类，
 * 用来标记“绝对防御实体”。这里保留 LivingEntity 继承关系即可，
 * 真实 AI / 属性 / 召唤逻辑留待后续接入注册表时实现。</p>
 */
public class LoliEntity extends net.minecraft.entity.MobEntity {

    public LoliEntity(net.minecraft.entity.EntityType<? extends net.minecraft.entity.MobEntity> type,
                      net.minecraft.world.World world) {
        super(type, world);
    }

    /**
     * 1.16.5 的属性构建器类型是 {@code AttributeModifierMap.MutableAttribute}
     *（1.17 起才改名为 {@code AttributeSupplier.Builder} 并迁移到 world.entity 包）。
     */
    public static net.minecraft.entity.ai.attributes.AttributeModifierMap.MutableAttribute createAttributes() {
        return net.minecraft.entity.MobEntity.createMonsterAttributes();
    }
}
