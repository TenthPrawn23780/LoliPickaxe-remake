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

    /** 防止外部模组连续移除导致同一位置瞬间刷出大量萝莉。 */
    private static final java.util.Map<Long, Long> LAST_REPLACEMENT = new java.util.HashMap<Long, Long>();

    private boolean respawned;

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

    /**
     * /kill 等直接移除也视为死亡，同样补生成。
     * 1.16.5 没有 {@code RemovalReason}，任何 remove() 都按“被清除”处理，
     * 由 {@link #respawned} 保证只补一次。
     */
    @Override
    public void remove() {
        boolean respawn = !this.world.isRemote && !this.respawned;
        super.remove();
        if (respawn) this.spawnReplacement();
    }

    private void spawnReplacement() {
        if (this.respawned) return;
        this.respawned = true;
        if (!(this.world instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) this.world;
        long key = this.getPosition().toLong();
        long now = level.getGameTime();
        Long last = LAST_REPLACEMENT.get(key);
        if (last != null && now - last < 20L) return;
        LAST_REPLACEMENT.put(key, now);
        double x = this.getPosX();
        double y = this.getPosY();
        double z = this.getPosZ();
        float yRot = this.rotationYaw;
        float xRot = this.rotationPitch;
        // 延后一 tick 生成，避免在实体遍历/移除过程中直接改动实体列表。
        level.getServer().execute(new Runnable() {
            @Override
            public void run() {
                if (level.isRemote) return;
                EntityType<?> rebornType = com.anotherstar.lolipickaxe.api.LoliRegistryHolder.entityOrNull();
                if (rebornType == null) return;
                LoliEntity reborn = (LoliEntity) rebornType.create(level);
                if (reborn == null) return;
                reborn.setLocationAndAngles(x, y, z, yRot, xRot);
                reborn.setRotationYawHead(yRot);
                reborn.enablePersistence();
                level.addEntity(reborn);
            }
        });
    }

    /** 近战等同氪金萝莉：命中直接由服务端判定死亡。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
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

    @Override
    public boolean disperse(World level, PlayerEntity player, ItemStack stack) {
        if (!level.isRemote) this.remove();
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
