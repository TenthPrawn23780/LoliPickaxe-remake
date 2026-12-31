package com.anotherstar.lolipickaxe.entity;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.item.DispersibleLoli;
import net.minecraft.entity.CreatureAttribute;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookRandomlyGoal;
import net.minecraft.entity.ai.goal.HurtByTargetGoal;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/**
 * 萝莉实体与近战 AI（1.16.5）。
 *
 * <p>与 1.20.1 版本的差别只在 API：属性用 {@code AttributeModifierMap.MutableAttribute}，
 * 生物类型用 {@code CreatureAttribute}，攻击方法是 {@code attackEntityAsMob}，
 * 实体移除没有 {@code RemovalReason}（1.17+ 才有），所以直接重写无参 {@code remove()}。</p>
 */
public class LoliEntity extends MonsterEntity implements DispersibleLoli {
    /** 内部请出/退散/清理时才允许移除；外部模组的 remove/discard 会被仲裁层拦截。 */
    private static final ThreadLocal<Boolean> INTERNAL_REMOVE = ThreadLocal.withInitial(() -> false);

    public static boolean isInternalRemoval() {
        return Boolean.TRUE.equals(INTERNAL_REMOVE.get());
    }

    public static void removeInternally(LoliEntity entity) {
        if (entity == null) return;
        boolean previous = isInternalRemoval();
        INTERNAL_REMOVE.set(true);
        try {
            if (!entity.removed) entity.remove();
        } finally {
            INTERNAL_REMOVE.set(previous);
        }
    }


    public LoliEntity(EntityType<? extends MonsterEntity> type, World level) {
        super(type, level);
        this.experienceValue = 100;
    }

    /** 1.16.5：{@code MobEntity.func_233666_p_()}（即 1.17+ 的 createMobAttributes）返回 {@code AttributeModifierMap.MutableAttribute}。 */
    public static AttributeModifierMap.MutableAttribute createAttributes() {
        return MobEntity.func_233666_p_()
                .createMutableAttribute(Attributes.MAX_HEALTH, 200.0D)
                .createMutableAttribute(Attributes.ATTACK_DAMAGE, 10.0D)
                .createMutableAttribute(Attributes.MOVEMENT_SPEED, 0.3D)
                .createMutableAttribute(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void registerGoals() {
        // 攻击方式：传送到最近的玩家/实体身边再出手，不再依赖近战寻路。
        this.goalSelector.addGoal(1, new LoliTeleportAttackGoal(this));
        this.goalSelector.addGoal(7, new LookRandomlyGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** 1.16.5 叫 {@code CreatureAttribute}，不是 1.20 的 {@code MobType}。 */
    @Override
    public CreatureAttribute getCreatureAttribute() {
        return CreatureAttribute.UNDEAD;
    }

    @Override
    public boolean isNoDespawnRequired() {
        return true;
    }

    /** 与氪金萝莉同级的绝对防御：不接受任何伤害。 */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!this.world.isRemote) {
            LoliCombat.keepAlive(this);
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.world.isRemote) {
            this.setInvisible(false);
            // 只有真的进入死亡/空血状态才走反射恢复，避免每 tick 全字段扫描。
            if (this.removed || this.deathTime > 0 || this.getHealth() < this.getMaxHealth()) {
                com.anotherstar.lolipickaxe.combat.Execution.reviveFields(this);
            }
            // 与氪金萝莉持有者一致的火焰免疫。
            this.extinguish();
            if (this.getFireTimer() > 0) this.setFire(0);
        }
    }

    /** 实体萝莉不进入死亡流程：直接清死血/死亡动画，避免被看到“死亡”。 */
    @Override
    public void onDeath(DamageSource source) {
        if (this.world.isRemote) return;
        com.anotherstar.lolipickaxe.combat.Execution.reviveFields(this);
    }


    /** 近战等同氪金萝莉：命中直接由服务端判定死亡。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        // 配置：实体萝莉是否进行攻击行为。
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.loliEntityAttack) return false;
        if (target instanceof LivingEntity) {
            LivingEntity living = (LivingEntity) target;
            LoliCombat.forceKill(living, DamageSource.causeMobDamage(this));
            return true;
        }
        return false;
    }

    public boolean isBugged() {
        return this.getTags().contains("bugged") || this.ticksExisted > 20 * 60 * 10;
    }

    /** 实体萝莉永远视为存活；外部无法通过“已死”状态跳过或删除它。 */
    @Override
    public boolean isAlive() {
        return !this.removed;
    }

    @Override
    public boolean disperse(World level, PlayerEntity player, ItemStack stack) {
        if (!level.isRemote) {
            // 萝莉退散：删除对应萝莉的配置文件，实体由配置检查统一回收。
            LoliEntityRegistry.unregister(this.getUniqueID());
            LoliEntity.removeInternally(this);
        }
        return true;
    }

    /**
     * 传送到最近的玩家/实体身边再攻击；攻击强度与氪金萝莉一致。
     * 扫描间隔固定，避免每 tick 全图查找造成卡顿。
     */
    public static class LoliTeleportAttackGoal extends Goal {
        private final LoliEntity loli;
        private int cooldown;
        /** 目标扫描缓存：大范围实体查询很贵，不能每 2 tick 扫一次。 */
        private LivingEntity cachedTarget;
        private int scanCooldown;

        public LoliTeleportAttackGoal(LoliEntity loli) {
            this.loli = loli;
        }

        @Override
        public boolean shouldExecute() {
            // 配置：实体萝莉是否进行攻击行为。
            if (!com.anotherstar.lolipickaxe.config.LoliConfig.loliEntityAttack) return false;
            if (this.cooldown > 0) {
                this.cooldown--;
                return false;
            }
            LivingEntity target = this.pickTarget();
            if (target == null) {
                this.cooldown = 10;
                return false;
            }
            this.loli.getLookController().setLookPositionWithEntity(target, 30.0F, 30.0F);
            this.loli.setPosition(target.getPosX(), target.getPosY(), target.getPosZ());
            this.loli.attackEntityAsMob(target);
            // 攻击间隔 2 tick = 0.1 秒。
            this.cooldown = 2;
            return false;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return false;
        }

        /** 复用上次扫描结果，只有失效或超时才重新扫描。 */
        private LivingEntity pickTarget() {
            if (this.scanCooldown > 0) {
                this.scanCooldown--;
                LivingEntity cached = this.cachedTarget;
                if (cached != null && cached.isAlive() && !cached.removed
                        && this.loli.getDistanceSq(cached) <= 96.0D * 96.0D) {
                    return cached;
                }
            }
            this.cachedTarget = this.findTarget();
            this.scanCooldown = 20;
            return this.cachedTarget;
        }

        private LivingEntity findTarget() {
            LivingEntity best = null;
            double bestDist = Double.MAX_VALUE;
            // 攻击所有生物，但跳过「萝莉实体本身、氪金萝莉持有者、满级普通萝莉持有者」
            // （含把萝莉收纳进专属储物室的持有者）。不再受 attackAllEntities 开关限制。
            for (LivingEntity entity : this.loli.world.getEntitiesWithinAABB(LivingEntity.class,
                    this.loli.getBoundingBox().grow(64.0D),
                    e -> e != this.loli && e.isAlive()
                            && !LoliCombat.isLoliAttackExempt(e))) {
                double distance = this.loli.getDistanceSq(entity);
                if (distance < bestDist) {
                    bestDist = distance;
                    best = entity;
                }
            }
            return best;
        }
    }
}
