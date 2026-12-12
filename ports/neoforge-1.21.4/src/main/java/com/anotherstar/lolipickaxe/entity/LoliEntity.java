package com.anotherstar.lolipickaxe.entity;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.item.DispersibleLoli;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 萝莉实体与近战 AI。 */
public class LoliEntity extends Monster implements DispersibleLoli {

    /** 防止外部模组连续移除导致同一位置瞬间刷出大量萝莉。 */
    private static final java.util.Map<Long, Long> LAST_REPLACEMENT = new java.util.HashMap<>();

    private boolean respawned;

    public LoliEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 100;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 200.0D)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 10.0D)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.3D)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void registerGoals() {
        // 攻击方式：传送到最近的玩家/实体身边再出手，不再依赖近战寻路。
        this.goalSelector.addGoal(1, new LoliTeleportAttackGoal(this));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override public boolean isPersistenceRequired() { return true; }

    /** 与氪金萝莉同级的绝对防御：不接受任何伤害。 */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        LoliCombat.keepAlive(this);
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            this.setInvisible(false);
            // 只有真的进入死亡/空血状态才走反射恢复，避免每 tick 全字段扫描。
            if (this.isRemoved() || this.deathTime > 0 || this.getHealth() < this.getMaxHealth()) {
                com.anotherstar.lolipickaxe.combat.Execution.reviveFields(this);
            }
            // 与氪金萝莉持有者一致的火焰免疫。
            this.clearFire();
            if (this.getRemainingFireTicks() > 0) this.setRemainingFireTicks(0);
        }
    }

    /** 实体萝莉不进入死亡流程：直接清死血/死亡动画，避免被看到“死亡”。 */
    @Override
    public void die(DamageSource source) {
        if (this.level().isClientSide()) return;
        com.anotherstar.lolipickaxe.combat.Execution.reviveFields(this);
    }

    /** /kill 等直接 KILLED 移除也视为死亡，同样补生成。 */
    @Override
    public void remove(Entity.RemovalReason reason) {
        boolean respawn = reason == Entity.RemovalReason.KILLED
                && !this.level().isClientSide() && !this.respawned;
        super.remove(reason);
        if (respawn) this.spawnReplacement();
    }

    private void spawnReplacement() {
        if (this.respawned) return;
        this.respawned = true;
        if (!(this.level() instanceof ServerLevel level)) return;
        long key = this.blockPosition().asLong();
        long now = level.getGameTime();
        Long last = LAST_REPLACEMENT.get(key);
        if (last != null && now - last < 20L) return;
        LAST_REPLACEMENT.put(key, now);
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        float yRot = this.getYRot();
        float xRot = this.getXRot();
        // 延后一 tick 生成，避免在实体遍历/移除过程中直接改动实体列表。
        level.getServer().execute(() -> {
            if (level.isClientSide()) return;
            var rebornType = com.anotherstar.lolipickaxe.api.LoliRegistryHolder.entityOrNull();
            if (rebornType == null) return;
            @SuppressWarnings("unchecked")
            LoliEntity reborn = ((net.minecraft.world.entity.EntityType<LoliEntity>) rebornType).create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (reborn == null) return;
            reborn.moveTo(x, y, z, yRot, xRot);
            reborn.setYHeadRot(yRot);
            reborn.setPersistenceRequired();
            level.addFreshEntity(reborn);
        });
    }

    /** 近战等同氪金萝莉：命中直接由服务端判定死亡。 */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (target instanceof LivingEntity living) {
            LoliCombat.forceKill(living, this.damageSources().mobAttack(this));
            return true;
        }
        return false;
    }

    public boolean isBugged() {
        return this.getTags().contains("bugged") || this.tickCount > 20 * 60 * 10;
    }

    @Override
    public boolean disperse(Level level, Player player, ItemStack stack) {
        if (!level.isClientSide()) this.discard();
        return true;
    }

    /**
     * 传送到最近的玩家/实体身边再攻击；攻击强度与氪金萝莉一致。
     * 扫描间隔固定，避免每 tick 全图查找造成卡顿。
     */
    public static class LoliTeleportAttackGoal extends Goal {
        private final LoliEntity loli;
        private int cooldown;
        /** 目标扫描缓存：大范围 getEntitiesOfClass 很贵，不能每 2 tick 扫一次。 */
        private LivingEntity cachedTarget;
        private int scanCooldown;

        public LoliTeleportAttackGoal(LoliEntity loli) {
            this.loli = loli;
        }

        @Override
        public boolean canUse() {
            if (this.cooldown > 0) {
                this.cooldown--;
                return false;
            }
            LivingEntity target = this.pickTarget();
            if (target == null) {
                this.cooldown = 10;
                return false;
            }
            this.loli.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.loli.teleportTo(target.getX(), target.getY(), target.getZ());
            if (this.loli.level() instanceof ServerLevel serverLevel) {
                this.loli.doHurtTarget(serverLevel, target);
            }
            // 攻击间隔 2 tick = 0.1 秒。
            this.cooldown = 2;
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        /** 复用上次扫描结果，只有失效或超时才重新扫描。 */
        private LivingEntity pickTarget() {
            if (this.scanCooldown > 0) {
                this.scanCooldown--;
                LivingEntity cached = this.cachedTarget;
                if (cached != null && cached.isAlive() && !cached.isRemoved()
                        && this.loli.distanceToSqr(cached) <= 96.0D * 96.0D) {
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
            for (LivingEntity entity : this.loli.level().getEntitiesOfClass(LivingEntity.class,
                    this.loli.getBoundingBox().inflate(64.0D),
                    e -> e != this.loli && e.isAlive()
                            && !LoliCombat.isLoliAttackExempt(e))) {
                double distance = this.loli.distanceToSqr(entity);
                if (distance < bestDist) {
                    bestDist = distance;
                    best = entity;
                }
            }
            return best;
        }
    }
}
