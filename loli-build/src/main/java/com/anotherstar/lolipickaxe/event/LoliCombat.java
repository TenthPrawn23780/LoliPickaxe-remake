package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.ability.LoliValues;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.registry.ModDamageTypes;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.anotherstar.lolipickaxe.ability.Factorial;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;

/** 氪金萝莉 / 萝莉实体的强制死亡与免疫判定。 */
public final class LoliCombat {

    private LoliCombat() {}

    /**
     * 是否处于「绝对防御」：萝莉实体、氪金萝莉（LoliPickaxeItem），
     * 以及把「勇气之霎」（OBSIDIAN 减伤）升到满级的普通萝莉。
     * 普通萝莉在没有任何升级时不再拥有防御，与普通玩家一致。
     */
    public static boolean isProtected(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (entity instanceof Player player) {
            // 氪金萝莉持有者（含把武器收纳进专属储物室）从代码层完全免疫伤害与死亡。
            if (isUltimateHolder(player)) return true;
            for (ItemStack pick : LegacyLivingEvents.findUsablePickaxes(player)) {
                if (injuryReduction(pick) >= 1.0) return true;
            }
        }
        return false;
    }

    /**
     * 实体萝莉的攻击豁免：萝莉实体本身，以及「氪金萝莉持有者 / 满级普通萝莉持有者」。
     * 无论武器在背包、副手还是已收纳进专属储物室，都视为持有。
     */
    public static boolean isLoliAttackExempt(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (entity instanceof Player player) {
            // 拥有“氪金萝莉/普通萝莉储藏室”的玩家，即使里面是空的，也不会被实体萝莉攻击。
            if (UltimateStorage.isUnlocked(player.getUUID())) return true;
            // 阶乘集合 3 级及以上持有者不会被实体萝莉攻击。
            for (ItemStack stack : LegacyLivingEvents.findUsablePickaxes(player)) {
                if (Factorial.level(stack) >= 3) return true;
            }
            return false;
        }
        return false;
    }

    /**
     * 萝莉镐的减伤比例（0~1）：氪金萝莉恒为 1；
     * 普通萝莉按「勇气之霎」升级等级线性减伤，每级 +10%，满级 100%；未装该升级时为 0。
     */
    public static double injuryReduction(ItemStack pick) {
        if (pick == null || pick.isEmpty()) return 0.0;
        if (pick.getItem() instanceof LoliPickaxeItem) return 1.0;
        int level = LoliPickaxeLevels.get(pick, UpgradeType.OBSIDIAN);
        if (level <= 0) return 0.0;
        return Math.min(1.0, LoliValues.antiInjury(level));
    }

    /** 实体的减伤比例：萝莉实体恒为 1；玩家取背包中减伤最高的一把萝莉镐；其余为 0。 */
    public static double injuryReduction(LivingEntity entity) {
        if (entity instanceof LoliEntity) return 1.0;
        if (!(entity instanceof Player player)) return 0.0;
        double best = 0.0;
        for (ItemStack pick : LegacyLivingEvents.findUsablePickaxes(player)) {
            best = Math.max(best, injuryReduction(pick));
        }
        return best;
    }

    /**
     * 持有氪金萝莉（LoliPickaxeItem）的玩家：免疫被踢出与被指令影响。
     * 除主手 / 副手 / 背包外，还检查专属储物室——武器即使已收纳也依然算「持有」，判定结果有缓存。
     */
    public static boolean isUltimateHolder(Player player) {
        if (player == null) return false;
        if (player.getMainHandItem().getItem() instanceof LoliPickaxeItem) return true;
        if (player.getOffhandItem().getItem() instanceof LoliPickaxeItem) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof LoliPickaxeItem) return true;
        }
        // 整理背包时萝莉被举在光标上，或放在合成栏里，同样视为「持有」。
        if (player.containerMenu != null
                && player.containerMenu.getCarried().getItem() instanceof LoliPickaxeItem) return true;
        for (ItemStack stack : LegacyLivingEvents.menuPickaxes(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        for (ItemStack stack : com.anotherstar.lolipickaxe.compat.CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }

    /**
     * 把血量与生存状态修正回最大值：血量、受击硬直、着火、空气、伤害吸收、饱食度。
     * 不动 AI、背包与交互状态。
     */
    public static void keepAlive(LivingEntity entity) {
        if (entity.getHealth() < entity.getMaxHealth()) {
            setHealthRaw(entity, entity.getMaxHealth());
        }
        entity.hurtTime = 0;
        entity.deathTime = 0;
        entity.clearFire();
        if (entity.getRemainingFireTicks() > 0) entity.setRemainingFireTicks(0);
        if (entity.getAirSupply() < entity.getMaxAirSupply()) entity.setAirSupply(entity.getMaxAirSupply());
        if (entity.getAbsorptionAmount() > 0.0F) entity.setAbsorptionAmount(0.0F);
        if (entity instanceof Player player) {
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(20.0F);
        }
        // 掉入虚空时拉回安全高度，配合伤害取消实现「虚空免疫」。
        if (entity.getY() < -60.0D) {
            entity.setPos(entity.getX(), -60.0D, entity.getZ());
            entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
        }
    }

    /** 正在判死中的实体，用于阻止 onHurt 再次进入 forceKill 造成递归。 */
    private static final java.util.Set<java.util.UUID> KILLING = new java.util.HashSet<>();

    public static boolean isForceKilling(LivingEntity entity) {
        return KILLING.contains(entity.getUUID());
    }

    /** 本模组写血时放行；其余模组在真伤储存存在时会被 LivingEntityHealthMixin 拦截。 */
    private static final ThreadLocal<Boolean> HEALTH_WRITE = ThreadLocal.withInitial(() -> false);

    public static boolean isHealthWriteAllowed() {
        return HEALTH_WRITE.get();
    }

    /** 防止 hitWithLoli 内的原版 hurt 再次进入 onHurt，造成递归。 */
    private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> false);

    public static boolean isResolvingLoliHit() {
        return RESOLVING.get();
    }

    /* ---------------- 真实伤害血量锁 ---------------- */

    /** 判死 / 真实伤害后锁定血量的持续 tick 数（5 秒），足够压过绝大多数「死亡回血 / 限伤」窗口。 */
    public static final int KILL_LOCK_TICKS = 200;

    /** 锁定目标血量：短时间内禁止回血 / 重置血量。 */
    private static final java.util.Map<java.util.UUID, HealthLock> HEALTH_LOCKS = new java.util.HashMap<>();

    private record HealthLock(float health, long expire, DamageSource source) {}

    public static void lockHealth(LivingEntity target, float health, int ticks, DamageSource source) {
        if (target == null || target.level().isClientSide()) return;
        long expire = target.level().getGameTime() + Math.max(1, ticks);
        HEALTH_LOCKS.put(target.getUUID(), new HealthLock(health, expire, source));
    }

    public static boolean isHealthLocked(LivingEntity entity) {
        if (entity == null || HEALTH_LOCKS.isEmpty()) return false;
        HealthLock lock = HEALTH_LOCKS.get(entity.getUUID());
        if (lock == null) return false;
        if (entity.isRemoved() || entity.level().getGameTime() > lock.expire()) {
            HEALTH_LOCKS.remove(entity.getUUID());
            return false;
        }
        return true;
    }

    /**
     * 每 tick 把被锁定的血量顶回去；目标若在致死锁期间复活，则再次置零并死亡。
     * 与「取消回血事件」「清空伤害吸收」一起，构成多种防止对方改回血量的手段。
     */
    public static void enforceHealthLock(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide()) return;
        if (HEALTH_LOCKS.isEmpty()) return;
        HealthLock lock = HEALTH_LOCKS.get(entity.getUUID());
        if (lock == null) return;
        if (entity.isRemoved() || entity.level().getGameTime() > lock.expire()) {
            HEALTH_LOCKS.remove(entity.getUUID());
            return;
        }
        if (entity.getAbsorptionAmount() > 0.0F) entity.setAbsorptionAmount(0.0F);
        if (lock.health() <= 0.0F) {
            if (entity.getHealth() > 0.0F) {
                entity.invulnerableTime = 0;
                setHealthRaw(entity, 0.0F);
                entity.die(lock.source());
                forceDeathFields(entity);
            }
            return;
        }
        if (entity.getHealth() > lock.health()) {
            entity.invulnerableTime = 0;
            setHealthRaw(entity, lock.health());
        }
    }

    /* ---------------- 纯真伤 / 普通伤害 / 萝莉攻击入口 ---------------- */

    /** 普通伤害：走原版 hurt，允许护甲/限伤正常削减。 */
    public static void dealNormal(LivingEntity target, Player attacker, BigDecimal amount) {
        if (target == null || amount == null || amount.signum() <= 0) return;
        if (target.level().isClientSide() || target.isRemoved() || isProtected(target)) return;
        float damage = amount.min(BigDecimal.valueOf(Float.MAX_VALUE)).floatValue();
        if (damage <= 0.0F) return;
        DamageSource source = attacker != null && !attacker.isRemoved()
                ? attacker.damageSources().playerAttack(attacker)
                : target.damageSources().genericKill();
        target.hurt(source, damage);
    }

    /** 纯真实伤害：严格扣给定数值，只走正常死亡，不做任何强制抹杀。 */
    public static void dealTrue(LivingEntity target, Player attacker, BigDecimal amount) {
        if (target == null || amount == null || amount.signum() <= 0) return;
        if (target.level().isClientSide() || target.isRemoved() || isProtected(target)) return;
        BigDecimal before = readHealthBig(target);
        if (before.signum() <= 0) return;
        BigDecimal actual = amount.min(before);
        BigDecimal after = before.subtract(actual).max(BigDecimal.ZERO);
        target.invulnerableTime = 0;
        target.hurtTime = 0;
        target.setAbsorptionAmount(0.0F);
        if (attacker != null) {
            target.setLastHurtByPlayer(attacker);
            target.setLastHurtByMob(attacker);
        }
        writeHealthBig(target, after);
        // 同一 tick 内补写一次，处理限伤/自定义 setter 截断。
        if (readHealthBig(target).compareTo(after.add(BigDecimal.valueOf(0.01D))) > 0) {
            writeHealthBig(target, after);
        }
        if (after.signum() <= 0 && !target.isRemoved()) {
            DamageSource source = attacker != null
                    ? attacker.damageSources().playerAttack(attacker)
                    : target.damageSources().genericKill();
            // 已先写入 0 血，isAlive() 会变成 false；此时必须依据写入前的状态触发死亡。
            target.die(source);
            // 部分锁血/免死实体在 die 后仍存活：写死亡字段并再次判死，仍不做无掉落移除。
            if (!target.isRemoved() && (target.isAlive() || readHealthBig(target).signum() > 0)) {
                setHealthRaw(target, 0.0F);
                forceDeathFields(target);
                target.die(source);
            }
            // 假死实体：已经死了但迟迟不被移除，会一直留在客户端显示，并让范围攻击“打不到”。
            // 这里直接补一次正常死亡结算（保留掉落），把它彻底结束掉。
            if (!target.isRemoved() && !target.isAlive()) {
                finalizeDeath(target, source);
            }
        }
    }

    /** 读取权威血量；自定义 double 血量超出 float 范围时从字段读取。 */
    public static BigDecimal readHealthBig(LivingEntity target) {
        float health = target.getHealth();
        BigDecimal best = Float.isFinite(health) && health >= 0.0F ? BigDecimal.valueOf(health) : null;
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (name.contains("max")) continue;
                if (!(name.contains("health") || name.contains("healt") || name.contains("hp")
                        || name.contains("life"))) continue;
                try {
                    field.setAccessible(true);
                    double value = field.getType() == double.class ? field.getDouble(target)
                            : field.getType() == float.class ? field.getFloat(target) : Double.NaN;
                    if (Double.isFinite(value) && value >= 0.0D) {
                        BigDecimal candidate = BigDecimal.valueOf(value);
                        if (best == null || candidate.compareTo(best) > 0) best = candidate;
                    }
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
        return best != null ? best : BigDecimal.valueOf(Double.MAX_VALUE);
    }

    /**
     * 写入权威血量。
     * 原版血量是 float，直接把 >3.4e38 的 BigDecimal 写进 setHealth 会变 Infinity，
     * 之后 readHealthBig 读到无穷大，表现为“完全打不动”。
     * 因此原版/同步数据最多写 Float.MAX_VALUE；更大余额由溢出池继续结算。
     */
    public static void writeHealthBig(LivingEntity target, BigDecimal value) {
        BigDecimal safe = value.max(BigDecimal.ZERO);
        if (safe.compareTo(BigDecimal.valueOf(Float.MAX_VALUE)) > 0) {
            // 原版 float 只能到 Float.MAX；真实数值继续写入自定义 double 字段，不做上限截断。
            setHealthRaw(target, Float.MAX_VALUE);
            forceCustomHealthBig(target, safe);
            return;
        }
        setHealthRaw(target, safe.floatValue());
    }

    /** 氪金萝莉攻击：真伤总是生效；完全体只决定死亡后是否处决。 */
    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate) {
        hitWithLoli(target, attacker, ultimate, attacker == null ? ItemStack.EMPTY : attacker.getMainHandItem());
    }

    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate, ItemStack weapon) {
        if (target == null || attacker == null) return;
        if (isProtected(target)) {
            keepAlive(target);
            return;
        }
        // 普通萝莉直接取物品 NBT 的 BigDecimal 攻击力，避免 double 属性把 1e1000 截到 1e307。
        BigDecimal base;
        if (weapon != null && weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                && Factorial.level(weapon) > 0) {
            base = Factorial.attackBig(weapon);
        } else {
            double attack = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (!Double.isFinite(attack) || attack <= 0.0D) attack = 1.0D;
            base = BigDecimal.valueOf(Math.min(attack, Factorial.MAX));
        }
        BigDecimal damage = ultimate && LoliConfig.rootAttack ? Factorial.MAX_BIG : base;
        // 只写入目标 NBT 储存，由 DamageOverflow 每 tick 结算；完全体标记为死亡后处决。
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.info(
                "[LoliPickaxe] 命中 {} ({})，真实伤害 {}，完全体 {}", target.getName().getString(),
                target.getUUID(), damage, ultimate && LoliConfig.rootAttack);
        DamageOverflow.submit(attacker, target, BigDecimal.ZERO, damage, ultimate && LoliConfig.rootAttack);
    }

    /* ---------------- 通用强杀（专治吞伤害 / 锁血 / 假死不死的假人类实体） ---------------- */

    /** 判死统一使用带 bypass 标签的伤害源，避免被无敌/抗性/护盾拦下。 */
    public static DamageSource killSource(DamageSource fallback) {
        if (fallback != null && fallback.getEntity() instanceof Player player) {
            var holder = player.level().registryAccess()
                    .registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(ModDamageTypes.LOLI_KILL);
            return new DamageSource(holder, player, player);
        }
        return fallback;
    }

    /** 仍未被彻底清除的目标，最多继续追 60 tick。 */
    private static final java.util.Map<java.util.UUID, KillTask> KILL_QUEUE = new java.util.HashMap<>();

    private record KillTask(LivingEntity target, DamageSource source, int ticks, boolean remove) {}

    /**
     * 通用判死：所有攻击路径（近战、左键范围、潜行右键范围、朝面向击杀、实体萝莉、反击）的唯一出口。
     *
     * 不依赖目标是否重写 hurt / isInvulnerableTo / 是否限伤：
     *   ① 先走原版 hurt，保留掉落、统计、经验与死亡事件；
     *   ② 若目标靠限伤 / 免死 / 图腾活下来，直接置 0 血并 die；
     *   ③ 根源级攻击再强制 remove / discard，任何目标都不残留；
     *   ④ 仍未移除的（假人、复活型、免疫移除）进入 60 tick 清理队列，逐 tick 强制删除。
     */
    public static void forceKill(LivingEntity target, DamageSource source) {
        if (target == null || target.level().isClientSide() || target.isRemoved()) return;
        if (isProtected(target)) {
            keepAlive(target);
            return;
        }
        if (!KILLING.add(target.getUUID())) return;
        try {
            // 标记“被玩家击杀”：头颅、经验、部分 Boss 限定战利品都依赖此记录。
            if (source.getEntity() instanceof Player player) {
                target.setLastHurtByPlayer(player);
            }
            // 破无敌帧、受击硬直与伤害吸收：保证每次攻击都完整落地。
            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.setAbsorptionAmount(0.0F);

            if (target instanceof ServerPlayer player) {
                if (player.isAlive()) {
                    player.setHealth(0.0F);
                    player.die(source);
                }
                lockHealth(player, 0.0F, KILL_LOCK_TICKS, source);
                return;
            }

            boolean root = LoliConfig.rootAttack;
            DamageSource trueSource = killSource(source);

            // 目标已经 0 血/已死时只做移除，不再重复 hurt，避免重复掉落。
            if (target.isAlive()) {
                float amount = root ? Float.MAX_VALUE : Math.max(1.0F, target.getMaxHealth() * 100.0F);
                target.hurt(trueSource, amount);
                if (!target.isRemoved() && target.isAlive()) {
                    setHealthRaw(target, 0.0F);
                    target.die(trueSource);
                    forceDeathFields(target);
                }
            }
            // ③ 根源级：强制移除，保证任何目标都不残留、没有倒地动画。
            if (root) {
                if (!target.isRemoved()) target.remove(Entity.RemovalReason.KILLED);
                if (!target.isRemoved()) target.discard();
                if (!target.isRemoved()) target.setRemoved(Entity.RemovalReason.KILLED);
                if (!target.isRemoved()) forceRemovedFields(target);
            }
            // ④ 锁死血量：阻止「死亡回血 / 限伤」类目标复活后被改回。
            lockHealth(target, 0.0F, KILL_LOCK_TICKS, trueSource);
            // ⑤ 无论是否已移除，只要对象还在，就逐 tick 压零血量；根源级额外持续移除。
            if (!target.isRemoved()) {
                KILL_QUEUE.put(target.getUUID(), new KillTask(target, trueSource, KILL_LOCK_TICKS, root));
            }
        } finally {
            KILLING.remove(target.getUUID());
        }
    }

    /** 只写同步数据与玩家血量包，不触发自定义血量字段兜底。 */
    private static void setHealthData(LivingEntity target, float health) {
        try {
            var field = LivingEntity.class.getDeclaredField("DATA_HEALTH_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            EntityDataAccessor<Float> accessor = (EntityDataAccessor<Float>) field.get(null);
            target.getEntityData().set(accessor, health);
        } catch (Throwable ignored) {
            try {
                var field = LivingEntity.class.getDeclaredField("f_20961_");
                field.setAccessible(true);
                @SuppressWarnings("unchecked")
                EntityDataAccessor<Float> accessor = (EntityDataAccessor<Float>) field.get(null);
                target.getEntityData().set(accessor, health);
            } catch (Throwable ignored2) {
            }
        }
        if (target instanceof ServerPlayer player && player.connection != null) {
            player.connection.send(new ClientboundSetHealthPacket(
                    Math.max(0.0F, health),
                    player.getFoodData().getFoodLevel(),
                    player.getFoodData().getSaturationLevel()));
        }
    }

    /**
     * 直接写入血量（同步数据 + 客户端包），绕过目标对 setHealth 的重写。
     * 用于真伤、判死与血量锁，确保任何目标都无法“假死/锁血”。
     */
    public static void setHealthRaw(LivingEntity target, float health) {
        if (target == null || target.level().isClientSide()) return;
        float before = target.getHealth();
        boolean previous = HEALTH_WRITE.get();
        HEALTH_WRITE.set(true);
        try {
            target.setHealth(health);
        } catch (Throwable ignored) {
        } finally {
            HEALTH_WRITE.set(previous);
        }
        setHealthData(target, health);
        // 自定义血量实体（getHealth/setHealth 被重写）再走一次字段/setter 兜底。
        if (Math.abs(target.getHealth() - health) > 0.01F) forceCustomHealth(target, before, health);
    }

    /**
     * 处理把血量存在自建字段里的实体：只改名字像血量的 float/double 字段，
     * 并调用常见的自定义 setter；不碰 max/其他数值字段。
     */
    private static void forceCustomHealthBig(LivingEntity target, BigDecimal value) {
        clearDamageInvulnerability(target);
        int changed = 0;
        Class<?> type = target.getClass();
        while (type != null && type != Object.class && changed < 4) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) continue;
                if (field.getType() != float.class && field.getType() != double.class) continue;
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (name.contains("max")) continue;
                if (!(name.contains("health") || name.contains("healt") || name.contains("hp")
                        || name.contains("life") || name.contains("current"))) continue;
                try {
                    field.setAccessible(true);
                    if (field.getType() == double.class) {
                        double d = value.doubleValue();
                        if (Double.isFinite(d)) field.setDouble(target, d);
                    } else {
                        field.setFloat(target, value.min(BigDecimal.valueOf(Float.MAX_VALUE)).floatValue());
                    }
                    changed++;
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
        for (String name : new String[]{"set_health", "setCurrentHealth", "setHp", "setLife", "setHealthValue"}) {
            try {
                Method method = target.getClass().getMethod(name, double.class);
                method.invoke(target, value.doubleValue());
                changed++;
            } catch (Throwable ignored) {
            }
        }
    }

    private static void clearDamageInvulnerability(LivingEntity target) {
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (Field field : type.getDeclaredFields()) {
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (!name.contains("damageinv")) continue;
                try {
                    field.setAccessible(true);
                    if (field.getType() == int.class) field.setInt(target, 0);
                    else if (field.getType() == float.class) field.setFloat(target, 0.0F);
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
    }

    private static void forceCustomHealth(LivingEntity target, float before, float value) {
        // 自定义免伤计时器：写血前清掉，否则很多 Boss 会忽略这次写入。
        Class<?> type2 = target.getClass();
        while (type2 != null && type2 != Object.class) {
            for (Field field : type2.getDeclaredFields()) {
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (!name.contains("damageinv")) continue;
                try {
                    field.setAccessible(true);
                    if (field.getType() == int.class) field.setInt(target, 0);
                    else if (field.getType() == float.class) field.setFloat(target, 0.0F);
                } catch (Throwable ignored) {
                }
            }
            type2 = type2.getSuperclass();
        }
        int changed = 0;
        Class<?> type = target.getClass();
        while (type != null && type != Object.class && changed < 4) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) continue;
                if (field.getType() != float.class && field.getType() != double.class) continue;
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (name.contains("max")) continue;
                if (!(name.contains("health") || name.contains("healt") || name.contains("hp")
                        || name.contains("life") || name.contains("current"))) continue;
                try {
                    field.setAccessible(true);
                    float current = field.getType() == float.class ? field.getFloat(target) : (float) field.getDouble(target);
                    if (Math.abs(current - before) > 0.01F && !name.contains("health")) continue;
                    if (field.getType() == float.class) field.setFloat(target, value);
                    else field.setDouble(target, value);
                    changed++;
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
        for (String name : new String[]{"set_health", "setCurrentHealth", "setHp", "setLife", "setHealthValue"}) {
            for (Class<?> parameter : new Class<?>[]{float.class, double.class}) {
                try {
                    Method method = target.getClass().getMethod(name, parameter);
                    method.invoke(target, parameter == float.class ? (Object) value : (Object) (double) value);
                    changed++;
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /**
     * 结束“假死”状态：实体血量归零、死亡动画走完但仍未被移除时，
     * 直接按正常死亡结算（掉落照常），避免它一直挂在客户端。
     */
    public static void finalizeDeath(LivingEntity target, DamageSource source) {
        if (target == null || target.level().isClientSide() || target.isRemoved()) return;
        try {
            if (target instanceof net.minecraft.world.entity.player.Player) return;
            target.die(source);
        } catch (Throwable ignored) {
        }
        if (!target.isRemoved() && !target.isAlive()) {
            target.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        }
    }

    /** 强制把目标标记为已死亡（部分假人重写了 die/remove，需要写字段兜底）。 */
    public static void forceDeathFields(LivingEntity target) {
        if (target == null || target.level().isClientSide()) return;
        setField(target, new String[]{"dead", "f_20890_"}, Boolean.TRUE);
        setField(target, new String[]{"deathTime", "f_20919_"}, 20);
        setField(target, new String[]{"hurtTime", "f_20916_"}, 0);
        setField(target, new String[]{"invulnerableTime", "f_20920_"}, 0);
        setField(target, new String[]{"lastHurt", "f_20898_"}, 0.0F);
    }

    /** 最后手段：直接写实体移除字段，防止目标拒绝 remove/discard。 */
    public static void forceRemovedFields(Entity target) {
        if (target == null) return;
        setField(target, new String[]{"removalReason", "f_146795_"}, Entity.RemovalReason.KILLED);
        setField(target, new String[]{"removed", "f_146801_"}, Boolean.TRUE);
    }

    private static void setField(Object target, String[] names, Object value) {
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (String name : names) {
                try {
                    var field = type.getDeclaredField(name);
                    field.setAccessible(true);
                    if (field.getType() == float.class && value instanceof Number number) field.setFloat(target, number.floatValue());
                    else if (field.getType() == int.class && value instanceof Number number) field.setInt(target, number.intValue());
                    else if (field.getType() == boolean.class && value instanceof Boolean bool) field.setBoolean(target, bool);
                    else field.set(target, value);
                    return;
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
    }

    /** 每 tick 清理仍未被彻底删除的目标（假人、限伤、死亡回血等）。 */
    public static void tickKillQueue() {
        if (KILL_QUEUE.isEmpty()) return;
        java.util.List<java.util.Map.Entry<java.util.UUID, KillTask>> tasks =
                new java.util.ArrayList<>(KILL_QUEUE.entrySet());
        for (java.util.Map.Entry<java.util.UUID, KillTask> entry : tasks) {
            KillTask task = entry.getValue();
            LivingEntity target = task.target();
            int left = task.ticks() - 1;
            KILL_QUEUE.remove(entry.getKey());
            if (left <= 0 || target.isRemoved() || target.level().isClientSide()) continue;
            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.setAbsorptionAmount(0.0F);
            boolean alive = target.isAlive();
            setHealthRaw(target, 0.0F);
            if (alive) {
                target.die(task.source());
                forceDeathFields(target);
            }
            if (task.remove()) {
                if (!target.isRemoved()) target.remove(Entity.RemovalReason.KILLED);
                if (!target.isRemoved()) target.discard();
            }
            if (!target.isRemoved()) KILL_QUEUE.put(entry.getKey(), new KillTask(target, task.source(), left, task.remove()));
        }
    }

    /** 非生物实体也可被攻击路径直接清除。 */
    public static void forceKill(Entity target, DamageSource source) {
        if (target == null || target.level().isClientSide() || target.isRemoved()) return;
        if (target instanceof LivingEntity living) {
            forceKill(living, source);
            return;
        }
        target.kill();
        if (!target.isRemoved()) target.remove(Entity.RemovalReason.KILLED);
        if (!target.isRemoved()) target.discard();
    }
}
