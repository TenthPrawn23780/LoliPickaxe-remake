package com.anotherstar.lolipickaxe.combat;

import net.minecraft.util.DamageSource;
import net.minecraft.entity.LivingEntity;

public final class HealthGuard {

    /** 正在判死中的实体，用于阻止 onHurt 再次进入 forceKill 造成递归。 */
    private static final java.util.Set<java.util.UUID> KILLING =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static boolean isForceKilling(LivingEntity entity) {
        return KILLING.contains(entity.getUniqueID());
    }

    /** 本模组写血时放行；其余模组在真伤储存存在时会被 LivingEntityHealthMixin 拦截。 */
    private static final ThreadLocal<Boolean> HEALTH_WRITE = ThreadLocal.withInitial(() -> false);

    public static boolean isHealthWriteAllowed() {
        return HEALTH_WRITE.get();
    }

    /** 本模组内部需要读取“真实血量”时置位，虚拟读层会直接放行。 */
    private static final ThreadLocal<Boolean> RAW_READ = ThreadLocal.withInitial(() -> false);

    public static boolean isRawRead() {
        return RAW_READ.get();
    }

    public static boolean beginRawRead() {
        boolean previous = RAW_READ.get();
        RAW_READ.set(true);
        return previous;
    }

    public static void endRawRead(boolean previous) {
        RAW_READ.set(previous);
    }

    /** 进入本模组写血放行区，返回之前的值供恢复。 */
    public static boolean beginHealthWrite() {
        boolean previous = HEALTH_WRITE.get();
        HEALTH_WRITE.set(true);
        return previous;
    }

    public static void endHealthWrite(boolean previous) {
        HEALTH_WRITE.set(previous);
    }

    /** 判死集合：进入/离开，返回是否首次进入。 */
    public static boolean beginKilling(java.util.UUID id) { return KILLING.add(id); }
    public static void endKilling(java.util.UUID id) { KILLING.remove(id); }

    /** 防止 hitWithLoli 内的原版 hurt 再次进入 onHurt，造成递归。 */
    private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> false);

    public static boolean isResolvingLoliHit() {
        return RESOLVING.get();
    }

    /* ---------------- 真实伤害血量锁 ---------------- */

    /** 判死 / 真实伤害后锁定血量的持续 tick 数（5 秒），足够压过绝大多数「死亡回血 / 限伤」窗口。 */
    public static final int KILL_LOCK_TICKS = 200;

    /** 锁定目标血量：短时间内禁止回血 / 重置血量。 */
    private static final java.util.Map<java.util.UUID, HealthLock> HEALTH_LOCKS =
            new java.util.concurrent.ConcurrentHashMap<>();private static final class HealthLock {
    private final float health;
    private final long expire;
    private final DamageSource source;

    public HealthLock(float health, long expire, DamageSource source) {
        this.health = health;
        this.expire = expire;
        this.source = source;
    }

    public float health() { return health; }
    public long expire() { return expire; }
    public DamageSource source() { return source; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof HealthLock)) return false;
            HealthLock other = (HealthLock) o;
            return java.util.Objects.equals(this.health, other.health) && java.util.Objects.equals(this.expire, other.expire) && java.util.Objects.equals(this.source, other.source);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.health) ^ java.util.Objects.hashCode(this.expire) ^ java.util.Objects.hashCode(this.source);
        }

        @Override
        public String toString() {
            return "HealthLock(" + "health=" + this.health + ", " + "expire=" + this.expire + ", " + "source=" + this.source + ")";
        }
    }

    public static void lockHealth(LivingEntity target, float health, int ticks, DamageSource source) {
        if (target == null || target.world.isRemote) return;
        long expire = target.world.getGameTime() + Math.max(1, ticks);
        HEALTH_LOCKS.put(target.getUniqueID(), new HealthLock(health, expire, source));
    }

    public static boolean isHealthLocked(LivingEntity entity) {
        if (entity == null || HEALTH_LOCKS.isEmpty()) return false;
        HealthLock lock = HEALTH_LOCKS.get(entity.getUniqueID());
        if (lock == null) return false;
        if (entity.removed || entity.world.getGameTime() > lock.expire()) {
            HEALTH_LOCKS.remove(entity.getUniqueID());
            return false;
        }
        return true;
    }

    /**
     * 每 tick 把被锁定的血量顶回去；目标若在致死锁期间复活，则再次置零并死亡。
     * 与「取消回血事件」「清空伤害吸收」一起，构成多种防止对方改回血量的手段。
     */
    public static void enforceHealthLock(LivingEntity entity) {
        if (entity == null || entity.world.isRemote) return;
        if (HEALTH_LOCKS.isEmpty()) return;
        HealthLock lock = HEALTH_LOCKS.get(entity.getUniqueID());
        if (lock == null) return;
        if (entity.removed || entity.world.getGameTime() > lock.expire()) {
            HEALTH_LOCKS.remove(entity.getUniqueID());
            return;
        }
        if (entity.getAbsorptionAmount() > 0.0F) entity.setAbsorptionAmount(0.0F);
        if (lock.health() <= 0.0F) {
            if (entity.getHealth() > 0.0F) {
                entity.hurtResistantTime = 0;
                Execution.setHealthRaw(entity, 0.0F);
                entity.onDeath(lock.source());
                Execution.forceDeathFields(entity);
            }
            return;
        }
        if (entity.getHealth() > lock.health()) {
            entity.hurtResistantTime = 0;
            Execution.setHealthRaw(entity, lock.health());
        }
    }
}
