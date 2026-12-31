package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.registry.ModDamageTypes;
import net.minecraft.util.registry.Registry;
import net.minecraft.network.play.server.SUpdateHealthPacket;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import net.minecraft.item.ItemStack;

public final class Execution {

    /** 反射字段按类缓存：getDeclaredFields 每次都会新建数组，是热路径的主要开销。 */
    private static final java.util.Map<Class<?>, Field[]> FIELD_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();
    /** 只缓存「伤害无敌/免伤」相关字段，避免每次全量过滤。 */
    private static final java.util.Map<Class<?>, Field[]> DAMAGE_INV_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();
    /** 只缓存「名字像血量」的可写 float/double 字段。 */
    private static final java.util.Map<Class<?>, Field[]> HEALTH_FIELD_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static Field[] fieldsOf(Class<?> type) {
        return FIELD_CACHE.computeIfAbsent(type, Class::getDeclaredFields);
    }

    /** 名字像血量、非 static/final 的 float/double 字段；名字过滤只做一次。 */
    private static Field[] healthLikeFields(Class<?> type) {
        Field[] arch = com.anotherstar.lolipickaxe.arch.LoliArchitecture.healthFields(type);
        if (arch.length > 0) return arch;
        return HEALTH_FIELD_CACHE.computeIfAbsent(type, t -> {
            java.util.List<Field> list = new java.util.ArrayList<>(2);
            for (Field field : fieldsOf(t)) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) continue;
                if (field.getType() != float.class && field.getType() != double.class) continue;
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (name.contains("max")) continue;
                if (name.contains("regen") || name.contains("cooldown") || name.contains("absorb")
                        || name.contains("timer") || name.contains("time")) continue;
                if (!(name.contains("health") || name.contains("healt") || name.contains("hp")
                        || name.contains("life") || name.contains("current")
                        || name.contains("blood") || name.contains("shadow")
                        || name.contains("生命") || name.contains("血量"))) continue;
                try {
                    field.setAccessible(true);
                } catch (Throwable ignored) {
                    continue;
                }
                list.add(field);
            }
            return list.toArray(new Field[0]);
        });
    }

    private static Field[] damageInvFields(Class<?> type) {
        return DAMAGE_INV_CACHE.computeIfAbsent(type, t -> {
            java.util.List<Field> list = new java.util.ArrayList<>(2);
            for (Field field : fieldsOf(t)) {
                if (!field.getName().toLowerCase(java.util.Locale.ROOT).contains("damageinv")) continue;
                if (field.getType() != int.class && field.getType() != float.class) continue;
                try {
                    field.setAccessible(true);
                } catch (Throwable ignored) {
                    continue;
                }
                list.add(field);
            }
            return list.toArray(new Field[0]);
        });
    }

    /* ---------------- 通用强杀（专治吞伤害 / 锁血 / 假死不死的假人类实体） ---------------- */

    /** 判死统一使用带 bypass 标签的伤害源，避免被无敌/抗性/护盾拦下。 */
    public static DamageSource killSource(DamageSource fallback) {
        if (fallback != null && fallback.getTrueSource() instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) fallback.getTrueSource();
            // 1.16.5 没有伤害类型注册表：直接用带 bypass 标记的 DamageSource。
            return ModDamageTypes.loliKill(player);
        }
        return fallback;
    }

    /** 仍未被彻底清除的目标，最多继续追 60 tick。 */
    private static final java.util.Map<java.util.UUID, KillTask> KILL_QUEUE = new java.util.concurrent.ConcurrentHashMap<>();private static final class KillTask {
    private final LivingEntity target;
    private final DamageSource source;
    private final int ticks;
    private final boolean remove;

    public KillTask(LivingEntity target, DamageSource source, int ticks, boolean remove) {
        this.target = target;
        this.source = source;
        this.ticks = ticks;
        this.remove = remove;
    }

    public LivingEntity target() { return target; }
    public DamageSource source() { return source; }
    public int ticks() { return ticks; }
    public boolean remove() { return remove; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof KillTask)) return false;
            KillTask other = (KillTask) o;
            return java.util.Objects.equals(this.target, other.target) && java.util.Objects.equals(this.source, other.source) && java.util.Objects.equals(this.ticks, other.ticks) && java.util.Objects.equals(this.remove, other.remove);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.target) ^ java.util.Objects.hashCode(this.source) ^ java.util.Objects.hashCode(this.ticks) ^ java.util.Objects.hashCode(this.remove);
        }

        @Override
        public String toString() {
            return "KillTask(" + "target=" + this.target + ", " + "source=" + this.source + ", " + "ticks=" + this.ticks + ", " + "remove=" + this.remove + ")";
        }
    }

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
        forceKill(target, source, false, false);
    }

    public static void forceKill(LivingEntity target, DamageSource source, boolean skipHurt, boolean skipDie) {
        if (target == null || target.world.isRemote) return;
        boolean rootRequested = LoliConfig.rootAttack || Boolean.TRUE.equals(FORCE_ROOT.get());
        if (target.removed && !rootRequested) return;
        if (Protection.isProtectedExact(target)) {
            Protection.keepAlive(target);
            return;
        }
        if (!HealthGuard.beginKilling(target.getUniqueID())) return;
        try {
            // 标记“被玩家击杀”：头颅、经验、部分 Boss 限定战利品都依赖此记录。
            if (source.getTrueSource() instanceof PlayerEntity) { PlayerEntity player = (PlayerEntity) source.getTrueSource();
                target.setRevengeTarget(player);
            }
            // 破无敌帧、受击硬直与伤害吸收：保证每次攻击都完整落地。
            target.hurtResistantTime = 0;
            target.hurtTime = 0;
            target.setAbsorptionAmount(0.0F);

            if (target instanceof ServerPlayerEntity) { ServerPlayerEntity player = (ServerPlayerEntity) target;
                if (player.isAlive()) {
                    player.setHealth(0.0F);
                    player.onDeath(source);
                }
                HealthGuard.lockHealth(player, 0.0F, HealthGuard.KILL_LOCK_TICKS, source);
                return;
            }

            com.anotherstar.lolipickaxe.arch.LoliArchitecture.capability(target.getClass());
            if (LoliConfig.rootAttack || Boolean.TRUE.equals(FORCE_ROOT.get())) {
                com.anotherstar.lolipickaxe.arch.LoliArchitecture.markErased(target);
            } else {
                com.anotherstar.lolipickaxe.arch.LoliArchitecture.markNormal(target);
            }
            boolean root = LoliConfig.rootAttack || Boolean.TRUE.equals(FORCE_ROOT.get());
            DamageSource trueSource = killSource(source);
            com.anotherstar.lolipickaxe.arch.LoliArchitecture.DamageContext archContext =
                    new com.anotherstar.lolipickaxe.arch.LoliArchitecture.DamageContext(target, trueSource,
                            root ? Float.MAX_VALUE : Math.max(1.0F, target.getMaxHealth() * 100.0F));
            archContext.bypassDefense = root;
            archContext.erase = root;
            com.anotherstar.lolipickaxe.arch.LoliArchitecture.runDamagePolicies(archContext);

            // 先废掉图腾/免死/AI：必须在 hurt 之前做，否则图腾会在 hurt 内部救回。
            neutralizeDefenses(target);
            if (root) com.anotherstar.lolipickaxe.arch.LoliArchitecture.eraseRelated(target, trueSource);
            // 目标已经 0 血/已死时只做移除，不再重复 hurt，避免重复掉落。
            if (target.isAlive() && !skipHurt) {
                float amount = root ? Float.MAX_VALUE : Math.max(1.0F, target.getMaxHealth() * 100.0F);
                // 先 hurt（保留掉落/经验/事件），再在同一个 tick 内强制压 0。
                target.attackEntityFrom(trueSource, amount);
                if (!target.removed && target.isAlive()) {
                    setHealthRaw(target, 0.0F);
                    if (!skipDie) target.onDeath(trueSource);
                    forceDeathFields(target);
                }
            } else if (!target.removed && target.isAlive()) {
                setHealthRaw(target, 0.0F);
                if (!skipDie) target.onDeath(trueSource);
                forceDeathFields(target);
            }
            // 通用生物：血量可能被存进自定义 double 字段，再按 BigDecimal 压 0 一次。
            if (!target.removed && target.isAlive()) {
                forceCustomHealthBig(target, java.math.BigDecimal.ZERO);
                if (!skipDie) target.onDeath(trueSource);
            }
            // ③ 根源级：强制移除，保证任何目标都不残留、没有倒地动画。
            if (root) {
                if (!target.removed) target.remove();
                if (!target.removed) forceRemovedFields(target);
            }
            // ③.5 直接清理实体管理器/查找表/客户端追踪，绕过自定义 remove/discard 拦截。
            if (root || target.removed) {
                forceRemoveFromLevel(target);
            }
            if (!(target instanceof net.minecraft.entity.player.PlayerEntity)) recordKilledClass(target.getClass());
            // ④ 锁死血量：阻止「死亡回血 / 限伤」类目标复活后被改回。
            HealthGuard.lockHealth(target, 0.0F, HealthGuard.KILL_LOCK_TICKS, trueSource);
            // ⑤ 无论是否已移除，只要对象还在，就逐 tick 压零血量；根源级额外持续移除。
            if (!target.removed) {
                KILL_QUEUE.put(target.getUniqueID(), new KillTask(target, trueSource, HealthGuard.KILL_LOCK_TICKS, root));
            }
        } finally {
            HealthGuard.endKilling(target.getUniqueID());
        }
    }

    /**
     * 废掉目标所有“免死”手段，在任何 hurt 之前调用：
     * - 图腾：主手/副手的图腾直接清掉，防止 totemOfUndying 救回
     * - 免伤标记：isInvulnerableTo 常见的 damageInvulnerability 字段归零
     * - AI：MobEntity 停止 goalSelector / navigation，防止靠 AI 把血拉回
     * - 状态：清掉 FIRE/WITHER 等持续伤害来源，避免后续 tick 产生干扰
     */
    private static void neutralizeDefenses(LivingEntity target) {
        if (target instanceof net.minecraft.entity.MobEntity) { net.minecraft.entity.MobEntity mob = (net.minecraft.entity.MobEntity) target;
            try {
                mob.getNavigator().clearPath();
                mob.setAttackTarget(null);
                mob.setNoAI(true);
            } catch (Throwable ignored) {
            }
        }
        // 清主手/副手图腾（保留掉落表会自动 drop 主副手物品，所以先清掉再 die 不影响掉落）。
        for (net.minecraft.inventory.EquipmentSlotType slot : new net.minecraft.inventory.EquipmentSlotType[]{
                net.minecraft.inventory.EquipmentSlotType.MAINHAND, net.minecraft.inventory.EquipmentSlotType.OFFHAND}) {
            ItemStack held = target.getItemStackFromSlot(slot);
            if (!held.isEmpty() && held.getItem() == net.minecraft.item.Items.TOTEM_OF_UNDYING) {
                target.setItemStackToSlot(slot, ItemStack.EMPTY);
            }
        }
        try {
            target.clearActivePotions();
        } catch (Throwable ignored) {
        }
        clearDamageInvulnerability(target);
        clearCustomDefenseFields(target);
    }

    /** 只写同步数据与玩家血量包，不触发自定义血量字段兜底。 */
    private static volatile DataParameter<Float> HEALTH_ACCESSOR_CACHE;

    private static DataParameter<Float> healthAccessor() {
        if (HEALTH_ACCESSOR_CACHE != null) return HEALTH_ACCESSOR_CACHE;
        try {
            java.lang.reflect.Field field = LivingEntity.class.getDeclaredField("DATA_HEALTH_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            DataParameter<Float> accessor = (DataParameter<Float>) field.get(null);
            HEALTH_ACCESSOR_CACHE = accessor;
        } catch (Throwable ignored) {
            try {
                java.lang.reflect.Field field = LivingEntity.class.getDeclaredField("f_20961_");
                field.setAccessible(true);
                @SuppressWarnings("unchecked")
                DataParameter<Float> accessor = (DataParameter<Float>) field.get(null);
                HEALTH_ACCESSOR_CACHE = accessor;
            } catch (Throwable ignored2) {
            }
        }
        return HEALTH_ACCESSOR_CACHE;
    }

    private static void setHealthData(LivingEntity target, float health) {
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.broadcastHealth(target, health);
        try {
            DataParameter<Float> accessor = healthAccessor();
            if (accessor != null) target.getDataManager().set(accessor, health);
        } catch (Throwable ignored) {
        }
        ServerPlayerEntity player = target instanceof ServerPlayerEntity ? (ServerPlayerEntity) target : null;
        if (player != null && player.connection != null) {
            player.connection.sendPacket(new SUpdateHealthPacket(
                    Math.max(0.0F, health),
                    player.getFoodStats().getFoodLevel(),
                    player.getFoodStats().getSaturationLevel()));
        }
    }

    /**
     * 直接写入血量（同步数据 + 客户端包），绕过目标对 setHealth 的重写。
     * 用于真伤、判死与血量锁，确保任何目标都无法“假死/锁血”。
     */
    /** 跨包调用 Entity#unsetRemoved；运行时方法名会被 Forge 映射。 */
    public static void unsetRemoved(Entity entity) {
        if (entity == null) return;
        try {
            java.lang.reflect.Method method = com.anotherstar.lolipickaxe.api.ReflectionHolder
                    .findMethod(Entity.class, "unsetRemoved");
            if (method == null) return;
            method.setAccessible(true);
            method.invoke(entity);
        } catch (Throwable ignored) {
            // 失败时交给每 tick 的 isRemoved 虚拟状态兜底。
        }
    }

    public static void setHealthRaw(LivingEntity target, float health) {
        if (target == null || target.world.isRemote) return;
        float before = target.getHealth();
        boolean previous = HealthGuard.beginHealthWrite();
        try {
            target.setHealth(health);
        } catch (Throwable ignored) {
        } finally {
            HealthGuard.endHealthWrite(previous);
        }
        setHealthData(target, health);
        forceCustomHealthAccessors(target, health);
        // 自定义血量实体（getHealth/setHealth 被重写）再走一次字段/setter 兜底。
        if (Math.abs(target.getHealth() - health) > 0.01F) forceCustomHealth(target, before, health);
        // 致死写入：同步 deathTime，让客户端立刻收到“已死亡”而不是继续播放待机动画。
        if (health <= 0.0F) {
            try {
                target.deathTime = Math.max(target.deathTime, 1);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * 处理把血量存在自建字段里的实体：只改名字像血量的 float/double 字段，
     * 并调用常见的自定义 setter；不碰 max/其他数值字段。
     */
    public static void forceCustomHealthBig(LivingEntity target, BigDecimal value) {
        clearDamageInvulnerability(target);
        forceCustomHealthAccessors(target, value.min(BigDecimal.valueOf(Float.MAX_VALUE)).floatValue());
        int changed = 0;
        Class<?> type = target.getClass();
        while (type != null && type != Object.class && changed < 4) {
            for (Field field : healthLikeFields(type)) {
                try {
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
        for (String name : new String[]{"set_health", "setCurrentHealth", "setHp", "setLife", "setHealthValue", "setHealth"}) {
            for (Class<?> parameter : new Class<?>[]{double.class, float.class}) {
                try {
                    Method method = target.getClass().getMethod(name, parameter);
                    if (parameter == double.class) method.invoke(target, value.doubleValue());
                    else method.invoke(target, value.min(java.math.BigDecimal.valueOf(Float.MAX_VALUE)).floatValue());
                    changed++;
                    break;
                } catch (Throwable ignored) {
                }
            }
        }
        invokeHealthSetters(target, value.min(java.math.BigDecimal.valueOf(Float.MAX_VALUE)).floatValue());
    }

    private static void clearDamageInvulnerability(LivingEntity target) {
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (Field field : damageInvFields(type)) {
                try {
                    if (field.getType() == int.class) field.setInt(target, 0);
                    else field.setFloat(target, 0.0F);
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
    }

    /** 实体萝莉的完全体攻击：本次调用按完全体处理，不受玩家配置开关影响。 */
    private static final ThreadLocal<Boolean> FORCE_ROOT = ThreadLocal.withInitial(() -> false);

    /** 实体萝莉攻击入口：固定按氪金萝莉完全体强度判死。 */
    public static void forceKillFull(LivingEntity target, DamageSource source) {
        boolean previous = FORCE_ROOT.get();
        FORCE_ROOT.set(true);
        try {
            forceKill(target, source);
        } finally {
            FORCE_ROOT.set(previous);
        }
    }

    /** 击杀后按类封杀后续生成；0 tick 表示永久。 */
    private static final java.util.Map<String, Long> BLOCKED_CLASSES = new java.util.concurrent.ConcurrentHashMap<>();

    public static void recordKilledClass(Class<?> type) {
        // 按类封杀已并入完全体攻击：只有完全体攻击开启时才记录。
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.rootAttack
                && !Boolean.TRUE.equals(FORCE_ROOT.get())) return;
        recordKilledClassForced(type);
    }

    /** 实体萝莉的完全体攻击固定按类封杀，不受玩家配置的完全体攻击开关影响。 */
    public static void recordKilledClassForced(Class<?> type) {
        if (type == null) return;
        int ticks = com.anotherstar.lolipickaxe.config.LoliConfig.antiEntityTicks;
        long until = ticks <= 0 ? Long.MAX_VALUE : System.currentTimeMillis() + ticks * 50L;
        BLOCKED_CLASSES.put(type.getName(), until);
    }

    public static boolean shouldBlockClass(Class<?> type) {
        if (type == null) return false;
        Long until = BLOCKED_CLASSES.get(type.getName());
        if (until == null) return false;
        if (until < System.currentTimeMillis()) {
            BLOCKED_CLASSES.remove(type.getName());
            return false;
        }
        return true;
    }

    /** 清空玩家数据/存档（原版 reincarnation 行为）。 */
    public static void clearPlayerData(ServerPlayerEntity player) {
        if (player == null) return;
        try { player.inventory.clear(); } catch (Throwable ignored) {}
        try { player.getInventoryEnderChest().clear(); } catch (Throwable ignored) {}
        try { player.clearActivePotions(); } catch (Throwable ignored) {}
        try {
            player.experienceLevel = 0;
            player.experienceTotal = 0;
            player.experience = 0.0F;
        } catch (Throwable ignored) {}
        try { player.getFoodStats().setFoodLevel(20); } catch (Throwable ignored) {}
        try {
            Object server = player.getServer();
            if (server != null) {
                for (String cn : new String[]{"net.minecraft.world.level.storage.LevelResource", "net.minecraft.world.storage.LevelResource"}) {
                    try {
                        Class<?> lr = Class.forName(cn);
                        @SuppressWarnings({"rawtypes", "unchecked"})
                        Object dir = Enum.valueOf((Class) lr, "PLAYER_DATA_DIR");
                        java.lang.reflect.Method m = server.getClass().getMethod("getWorldPath", lr);
                        Object path = m.invoke(server, dir);
                        if (path instanceof java.nio.file.Path) {
                            java.nio.file.Files.deleteIfExists(((java.nio.file.Path) path).resolve(player.getUniqueID() + ".dat"));
                            break;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    /** 通用准备：解除“未生成/未死亡”自定义闸门，避免目标每 tick 回满血。 */
    public static void prepareTargetForKill(LivingEntity target) {
        if (target == null) return;
        try { target.setInvulnerable(false); } catch (Throwable ignored) {
        }
        invokeBooleanSetter(target, "setSpawn", true);
        invokeBooleanSetter(target, "setDie", true);
        invokeBooleanSetter(target, "setNoAi", false);
        invokeBooleanSetter(target, "setNoAI", false);
    }

    private static void invokeBooleanSetter(Object target, String name, boolean value) {
        try {
            Method m = target.getClass().getMethod(name, boolean.class);
            m.setAccessible(true);
            m.invoke(target, value);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 通用“彻底移出服务端”兜底：不依赖 Entity.remove/discard 的虚方法，直接清理实体管理器、
     * tick 列表、区块追踪/查找表，并广播 despawn。只在击杀/强杀时调用，不进入 tick 热路径。
     */
    public static void forceRemoveFromLevel(LivingEntity target) {
        if (target == null) return;
        Object level = target.world;
        if (level == null || level.getClass().getName().endsWith("ClientLevel") || level.getClass().getName().endsWith("ClientWorld")) return;
        try {
            Object uuid = invokeNoArg(target, "getUUID", "getUniqueID");
            Object idObj = invokeNoArg(target, "getId", "getEntityId");
            int id = idObj instanceof Number ? ((Number) idObj).intValue() : -1;
            for (Object tickList : findByType(level, "EntityTickList", 2)) {
                removeFromMaps(tickList, uuid, id, target, 2);
            }
            for (Object manager : findByType(level, "PersistentEntitySectionManager", 2)) {
                removeFromMaps(manager, uuid, id, target, 1);
                for (Object lookup : findByType(manager, "EntityLookup", 2)) {
                    removeFromMaps(lookup, uuid, id, target, 1);
                }
                for (Field f : allFields(manager.getClass())) {
                    try {
                        f.setAccessible(true);
                        Object v = f.get(manager);
                        if (v instanceof java.util.Collection) ((java.util.Collection<?>) v).remove(target);
                    } catch (Throwable ignored) {
                    }
                }
            }
            for (Object chunkMap : findByType(level, "ChunkMap", 2)) {
                removeFromMaps(chunkMap, uuid, id, target, 1);
            }
            for (Field f : allFields(level.getClass())) {
                if (!f.getName().toLowerCase(java.util.Locale.ROOT).contains("navigat")) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(level);
                    if (v instanceof java.util.Collection) ((java.util.Collection<?>) v).remove(target);
                } catch (Throwable ignored) {
                }
            }
            for (Object map : findByType(level, "ClassInstanceMultiMap", 3)) {
                removeFromMaps(map, uuid, id, target, 1);
            }
            for (Object section : findByType(level, "EntitySection", 3)) {
                removeFromMaps(section, uuid, id, target, 1);
            }
            clearLevelCallback(target);
            sendDespawn(level, id);
            forceRemovedFields(target);
        } catch (Throwable ignored) {
        }
    }

    private static Field execFindField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (Throwable ignored) {}
        }
        return null;
    }

    private static void clearLevelCallback(LivingEntity target) {
        for (String name : new String[]{"levelCallback", "field_20132_"}) {
            try {
                Field f = execFindField(target.getClass(), name);
                if (f == null) continue;
                f.setAccessible(true);
                Object nullValue = null;
                try {
                    Field nf = f.getType().getField("NULL");
                    nf.setAccessible(true);
                    nullValue = nf.get(null);
                } catch (Throwable ignored) {
                }
                f.set(target, nullValue);
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    private static void clearCustomDefenseFields(LivingEntity target) {
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.clearDefenses(target);
        for (Field f : allFields(target.getClass())) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            String n = f.getName().toLowerCase(java.util.Locale.ROOT);
            if (!(n.contains("invulner") || n.contains("immune") || n.contains("undamage")
                    || n.contains("preventdeath") || n.contains("deathprotect")
                    || n.contains("shield") || n.contains("damagelimit") || n.contains("damagecap")
                    || n.contains("healthlimit") || n.contains("shadowhealth")
                    || n.contains("resurrect") || n.contains("revive"))) continue;
            try {
                f.setAccessible(true);
                Class<?> t = f.getType();
                if (t == boolean.class) f.setBoolean(target, false);
                else if (t == int.class) f.setInt(target, 0);
                else if (t == float.class) f.setFloat(target, 0.0F);
                else if (t == double.class) f.setDouble(target, 0.0D);
                else if (t == long.class) f.setLong(target, 0L);
                else if (t == short.class) f.setShort(target, (short) 0);
                else if (t == byte.class) f.setByte(target, (byte) 0);
            } catch (Throwable ignored) {
            }
        }
        try { target.setAbsorptionAmount(0.0F); } catch (Throwable ignored) {}
        try {
            Field f = execFindField(target.getClass(), "invulnerableTime");
            if (f != null) { f.setAccessible(true); if (f.getType() == int.class) f.setInt(target, 0); }
            Field h = execFindField(target.getClass(), "hurtTime");
            if (h != null) { h.setAccessible(true); if (h.getType() == int.class) h.setInt(target, 0); }
        } catch (Throwable ignored) {}
        try { target.setInvulnerable(false); } catch (Throwable ignored) {}
    }

    private static Object invokeNoArg(Object target, String... names) {
        for (String name : names) {
            try {
                Method m = target.getClass().getMethod(name);
                m.setAccessible(true);
                return m.invoke(target);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static final java.util.Map<Class<?>, Field[]> ALL_FIELDS = new java.util.concurrent.ConcurrentHashMap<>();

    private static java.util.List<Field> allFields(Class<?> type) {
        Field[] cached = ALL_FIELDS.get(type);
        if (cached == null) {
            java.util.List<Field> list = new java.util.ArrayList<>();
            for (Class<?> t = type; t != null && t != Object.class; t = t.getSuperclass()) {
                for (Field f : t.getDeclaredFields()) list.add(f);
            }
            cached = list.toArray(new Field[0]);
            ALL_FIELDS.put(type, cached);
        }
        return java.util.Arrays.asList(cached);
    }

    private static final java.util.Map<Object, java.util.Map<String, java.util.List<Object>>> FIND_CACHE =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static java.util.List<Object> findByType(Object root, String typePart, int depth) {
        if (root == null || depth < 0) return new java.util.ArrayList<>();
        String key = typePart + "#" + depth;
        java.util.Map<String, java.util.List<Object>> per = FIND_CACHE.computeIfAbsent(root, k -> new java.util.concurrent.ConcurrentHashMap<>());
        java.util.List<Object> cached = per.get(key);
        if (cached != null) return cached;
        java.util.List<Object> out = new java.util.ArrayList<>();
        java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        collectByType(root, typePart, depth, out, seen);
        per.put(key, out);
        return out;
    }

    private static void collectByType(Object obj, String typePart, int depth, java.util.List<Object> out, java.util.Set<Object> seen) {
        if (obj == null || depth < 0 || !seen.add(obj)) return;
        String cn = obj.getClass().getName();
        if (cn.contains(typePart)) {
            out.add(obj);
            return;
        }
        if (depth == 0) return;
        // 只沿可能通向实体管理器的字段下钻，避免遍历整个世界对象图。
        boolean descend = cn.contains("ServerLevel") || cn.contains("ServerWorld") || cn.contains("ServerChunkCache") || cn.contains("ChunkMap") || cn.contains("ChunkManager")
                || cn.contains("PersistentEntitySectionManager") || cn.contains("EntitySectionStorage")
                || cn.contains("EntityLookup") || cn.contains("Level");
        if (!descend) return;
        for (Field f : allFields(obj.getClass())) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(obj);
                if (v == null || v == obj) continue;
                String vc = v.getClass().getName();
                if (vc.contains(typePart) || (depth > 1 && (vc.contains("ChunkSource") || vc.contains("ChunkMap")
                        || vc.contains("EntitySectionStorage") || vc.contains("PersistentEntitySectionManager")
                        || vc.contains("EntityLookup") || vc.contains("ServerChunkCache")))) {
                    collectByType(v, typePart, depth - 1, out, seen);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static void removeFromMaps(Object obj, Object uuid, int id, Object target, int depth) {
        if (obj == null || depth < 0) return;
        for (Field f : allFields(obj.getClass())) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(obj);
                if (v instanceof java.util.Map) {
                    java.util.Map<?, ?> map = (java.util.Map<?, ?>) v;
                    try { map.remove(uuid); } catch (Throwable ignored) {
                    }
                    if (id >= 0) {
                        try { map.remove(id); } catch (Throwable ignored) {
                        }
                    }
                    try { map.remove(target); } catch (Throwable ignored) {
                    }
                    if (depth > 0) {
                        for (Object val : new java.util.ArrayList<>(map.values())) {
                            removeFromMaps(val, uuid, id, target, depth - 1);
                        }
                    }
                } else if (v instanceof java.util.Collection) {
                    java.util.Collection<?> c = (java.util.Collection<?>) v;
                    try { c.remove(target); } catch (Throwable ignored) {
                    }
                    if (depth > 0) {
                        for (Object val : new java.util.ArrayList<>(c)) {
                            removeFromMaps(val, uuid, id, target, depth - 1);
                        }
                    }
                } else if (depth > 0 && v != null) {
                    String vc = v.getClass().getName();
                    if (vc.contains("EntitySection") || vc.contains("ClassInstanceMultiMap")
                            || vc.contains("EntityLookup") || vc.contains("EntitySectionStorage")) {
                        removeFromMaps(v, uuid, id, target, depth - 1);
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static final java.util.Map<String, java.util.Optional<Method>> SEND_METHOD_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static void sendToConnection(Object conn, Object packet) {
        String key = conn.getClass().getName() + "#" + packet.getClass().getName();
        java.util.Optional<Method> cached = SEND_METHOD_CACHE.get(key);
        if (cached != null) {
            Method m = cached.orElse(null);
            if (m != null) {
                try { m.invoke(conn, packet); } catch (Throwable ignored) {}
            }
            return;
        }
        Method found = null;
        for (Method m : conn.getClass().getMethods()) {
            if (m.getParameterCount() != 1) continue;
            String n = m.getName();
            if (!(n.equals("send") || n.equals("sendPacket"))) continue;
            if (!m.getParameterTypes()[0].isInstance(packet)) continue;
            try {
                m.setAccessible(true);
                found = m;
                m.invoke(conn, packet);
                break;
            } catch (Throwable ignored) {
            }
        }
        SEND_METHOD_CACHE.put(key, java.util.Optional.ofNullable(found));
    }

    private static void sendDespawn(Object level, int id) {
        if (id < 0) return;
        try {
            Object server = invokeNoArg(level, "getServer");
            Object playerList = invokeNoArg(server, "getPlayerList");
            Object players = invokeNoArg(playerList, "getPlayers");
            if (!(players instanceof java.util.Collection)) return;
            java.util.Collection<?> ps = (java.util.Collection<?>) players;
            Object packet = null;
            try {
                Class<?> c = Class.forName("net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket");
                packet = c.getConstructor(int[].class).newInstance((Object) new int[]{id});
            } catch (Throwable ignored) {
                try {
                    Class<?> c = Class.forName("net.minecraft.network.play.server.SRemoveEntityPacket");
                    packet = c.getConstructor(int.class).newInstance(id);
                } catch (Throwable ignored2) {
                }
            }
            if (packet == null) return;
            for (Object p : ps) {
                try {
                    Field cf = p.getClass().getDeclaredField("connection");
                    cf.setAccessible(true);
                    Object conn = cf.get(p);
                    if (conn != null) sendToConnection(conn, packet);
                } catch (Throwable ignored) {
                }
                try {
                    Class<?> network = Class.forName("com.anotherstar.lolipickaxe.network.ModNetwork");
                    for (Method m : network.getMethods()) {
                        if (m.getName().equals("sendClientEffect") && m.getParameterTypes().length == 3) {
                            m.setAccessible(true);
                            m.invoke(null, p, 3, id);
                            break;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 通用自定义血量：某些实体把血量放在 SynchedEntityData/EntityDataManager 的自定义 accessor 中，
     * 只写原版 DATA_HEALTH_ID 或实例字段不会改变其 getHealth()。这里按字段名含 health 且不含 max
     * 自动识别 accessor 并写入，不针对任何模组。
     */
    private static final java.util.Map<Class<?>, Field[]> HEALTH_ACCESSOR_FIELDS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<Class<?>, java.util.Optional<Method>> ENTITY_DATA_GETTERS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<Class<?>, java.util.Optional<Method>> ENTITY_DATA_SETTERS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static Field[] healthAccessorFields(Class<?> type) {
        return HEALTH_ACCESSOR_FIELDS.computeIfAbsent(type, t -> {
            java.util.List<Field> out = new java.util.ArrayList<>();
            for (Class<?> c = t; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())) continue;
                    String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                    if (!name.contains("health") || name.contains("max")) continue;
                    String ft = field.getType().getName();
                    if (!(ft.endsWith("EntityDataAccessor") || ft.endsWith("DataParameter") || ft.endsWith("DataAccessor"))) continue;
                    try { field.setAccessible(true); out.add(field); } catch (Throwable ignored) {}
                }
            }
            return out.toArray(new Field[0]);
        });
    }

    private static Method entityDataGetter(Class<?> type) {
        java.util.Optional<Method> cached = ENTITY_DATA_GETTERS.get(type);
        if (cached != null) return cached.orElse(null);
        Method found = null;
        for (String mname : new String[]{"getEntityData", "getDataManager"}) {
            try { found = type.getMethod(mname); break; } catch (Throwable ignored) {}
        }
        ENTITY_DATA_GETTERS.put(type, java.util.Optional.ofNullable(found));
        return found;
    }

    private static Method entityDataSetter(Class<?> dataClass) {
        java.util.Optional<Method> cached = ENTITY_DATA_SETTERS.get(dataClass);
        if (cached != null) return cached.orElse(null);
        Method found = null;
        for (Method m : dataClass.getMethods()) {
            if (m.getParameterCount() != 2) continue;
            if (!(m.getName().equals("set") || m.getName().startsWith("func_"))) continue;
            if (!m.getParameterTypes()[0].getName().contains("DataAccessor")
                    && !m.getParameterTypes()[0].getName().contains("DataParameter")) continue;
            found = m;
            break;
        }
        ENTITY_DATA_SETTERS.put(dataClass, java.util.Optional.ofNullable(found));
        return found;
    }

    private static void forceCustomHealthAccessors(LivingEntity target, float value) {
        try {
            Field[] fields = healthAccessorFields(target.getClass());
            if (fields.length == 0) return;
            Method getter = entityDataGetter(target.getClass());
            if (getter == null) return;
            Object data = getter.invoke(target);
            if (data == null) return;
            Method setter = entityDataSetter(data.getClass());
            if (setter == null) return;
            for (Field field : fields) {
                try {
                    Object accessor = field.get(null);
                    if (accessor != null && setter.getParameterTypes()[0].isInstance(accessor)) {
                        setter.invoke(data, accessor, value);
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** 调用所有名字含 health 的单参数 setter（排除 max），覆盖 setNewHealth 等自定义命名。 */
    private static void invokeHealthSetters(LivingEntity target, float value) {
        try {
            for (Method m : target.getClass().getMethods()) {
                String n = m.getName().toLowerCase(java.util.Locale.ROOT);
                if (!n.startsWith("set") || n.contains("max")) continue;
                if (!(n.contains("health") || n.contains("hp") || n.contains("blood")
                        || n.contains("life") || n.contains("current"))) continue;
                if (m.getParameterCount() != 1) continue;
                Class<?> p = m.getParameterTypes()[0];
                try {
                    if (p == float.class) com.anotherstar.lolipickaxe.core.LoliMethodHandles.invoke(target, m, value);
                    else if (p == double.class) com.anotherstar.lolipickaxe.core.LoliMethodHandles.invoke(target, m, (double) value);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void forceCustomHealth(LivingEntity target, float before, float value) {
        // 自定义免伤计时器：写血前清掉，否则很多 Boss 会忽略这次写入。
        clearDamageInvulnerability(target);
        int changed = 0;
        Class<?> type = target.getClass();
        while (type != null && type != Object.class && changed < 4) {
            for (Field field : healthLikeFields(type)) {
                try {
                    float current = field.getType() == float.class ? field.getFloat(target) : (float) field.getDouble(target);
                    if (Math.abs(current - before) > 0.01F
                            && !field.getName().toLowerCase(java.util.Locale.ROOT).contains("health")) continue;
                    if (field.getType() == float.class) {
                        if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putFloat(target, field, value))
                            field.setFloat(target, value);
                    } else {
                        if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putDouble(target, field, value))
                            field.setDouble(target, value);
                    }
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
        if (target == null || target.world.isRemote || target.removed) return;
        if (target instanceof net.minecraft.entity.player.PlayerEntity) return;
        // 还活着才补一次 die（正常掉落）；已经死过的只做移除，避免重复掉落。
        if (target.isAlive()) {
            neutralizeDefenses(target);
            try {
                setHealthRaw(target, 0.0F);
                target.onDeath(source);
                forceDeathFields(target);
            } catch (Throwable ignored) {
            }
        }
        if (!target.removed && !target.isAlive()) {
            target.remove();
        }
    }

    /** 绕过虚拟读层，读取目标真实血量。 */
    public static float readHealthRaw(LivingEntity target) {
        if (target == null) return 0.0F;
        boolean previous = HealthGuard.beginRawRead();
        try {
            return target.getHealth();
        } catch (Throwable ignored) {
            return 0.0F;
        } finally {
            HealthGuard.endRawRead(previous);
        }
    }

    /** 解除假死：清 dead/deathTime，恢复真实血量与姿态。 */
    public static void reviveFields(LivingEntity target) {
        if (target == null || target.world.isRemote) return;
        setField(target, new String[]{"dead", "f_20890_"}, Boolean.FALSE);
        setField(target, new String[]{"deathTime", "f_20919_"}, 0);
        setField(target, new String[]{"hurtTime", "f_20916_"}, 0);
        setField(target, new String[]{"hurtResistantTime", "invulnerableTime", "f_20920_"}, 0);
        float max = Math.max(1.0F, target.getMaxHealth());
        setHealthRaw(target, max);
        if (target instanceof net.minecraft.entity.player.PlayerEntity) { net.minecraft.entity.player.PlayerEntity player = (net.minecraft.entity.player.PlayerEntity) target;
            ((net.minecraftforge.common.extensions.IForgeEntity) player).revive();
            player.setPose(net.minecraft.entity.Pose.STANDING);
        }
    }

    /** 强制把目标标记为已死亡（部分假人重写了 die/remove，需要写字段兜底）。 */
    public static void forceDeathFields(LivingEntity target) {
        if (target == null || target.world.isRemote) return;
        setField(target, new String[]{"dead", "f_20890_"}, Boolean.TRUE);
        setField(target, new String[]{"deathTime", "f_20919_"}, 20);
        setField(target, new String[]{"hurtTime", "f_20916_"}, 0);
        setField(target, new String[]{"hurtResistantTime", "invulnerableTime", "f_20920_"}, 0);
        setField(target, new String[]{"lastHurt", "f_20898_"}, 0.0F);
    }

    /** 最后手段：直接写实体移除字段，防止目标拒绝 remove/discard。 */
    public static void forceRemovedFields(Entity target) {
        if (target == null) return;
        setField(target, new String[]{"removed", "f_146801_"}, Boolean.TRUE);
    }

    private static void setField(Object target, String[] names, Object value) {
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (String name : names) {
                try {
                    java.lang.reflect.Field field = type.getDeclaredField(name);
                    field.setAccessible(true);
                    if (field.getType() == float.class && value instanceof Number) {
                        Number number = (Number) value;
                        if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putFloat(target, field, number.floatValue()))
                            field.setFloat(target, number.floatValue());
                    } else if (field.getType() == int.class && value instanceof Number) {
                        Number number = (Number) value;
                        if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putInt(target, field, number.intValue()))
                            field.setInt(target, number.intValue());
                    } else if (field.getType() == boolean.class && value instanceof Boolean) {
                        Boolean bool = (Boolean) value;
                        if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putBoolean(target, field, bool))
                            field.setBoolean(target, bool);
                    } else if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putObject(target, field, value)) {
                        field.set(target, value);
                    }
                    return;
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
    }

    /** 死亡完成队列：处理“已 die/血量 0 但未被移除”的自定义实体（不依赖 isAlive）。 */
    private static final class DeathTask {
        final LivingEntity target;
        final DamageSource source;
        int ticks;
        DeathTask(LivingEntity target, DamageSource source) {
            this.target = target;
            this.source = source;
        }
    }

    private static final java.util.Map<Object, DeathTask> DEATH_COMPLETION =
            new java.util.concurrent.ConcurrentHashMap<>();

    public static void startDeathCompletion(LivingEntity target, DamageSource source) {
        if (target == null || target.world.isRemote || target.removed) return;
        Object id = invokeNoArg(target, "getUUID", "getUniqueID");
        if (id == null) id = target;
        DEATH_COMPLETION.put(id, new DeathTask(target, source));
    }

    private static void tickDeathCompletion() {
        if (DEATH_COMPLETION.isEmpty()) return;
        java.util.List<java.util.Map.Entry<Object, DeathTask>> tasks =
                new java.util.ArrayList<>(DEATH_COMPLETION.entrySet());
        for (java.util.Map.Entry<Object, DeathTask> entry : tasks) {
            DeathTask task = entry.getValue();
            LivingEntity target = task.target;
            if (target == null || target.world.isRemote || target.removed) {
                DEATH_COMPLETION.remove(entry.getKey());
                continue;
            }
            if (Protection.isProtectedExact(target)) {
                DEATH_COMPLETION.remove(entry.getKey());
                continue;
            }
            if (target.isAlive() || target.getHealth() > 0.01F) {
                if (task.source != null) forceKill(target, task.source);
                if (!target.removed) forceRemoveFromLevel(target);
                DEATH_COMPLETION.remove(entry.getKey());
                continue;
            }
            task.ticks++;
            if (task.ticks >= 20) {
                if (!target.removed) forceRemoveFromLevel(target);
                DEATH_COMPLETION.remove(entry.getKey());
            }
        }
    }

    /** 每 tick 清理仍未被彻底删除的目标（假人、限伤、死亡回血等）。 */
    public static void tickKillQueue() {
        tickDeathCompletion();
        if (KILL_QUEUE.isEmpty()) return;
        java.util.List<java.util.Map.Entry<java.util.UUID, KillTask>> tasks =
                new java.util.ArrayList<>(KILL_QUEUE.entrySet());
        for (java.util.Map.Entry<java.util.UUID, KillTask> entry : tasks) {
            KillTask task = entry.getValue();
            LivingEntity target = task.target();
            int left = task.ticks() - 1;
            KILL_QUEUE.remove(entry.getKey());
            if (left <= 0 || target.removed || target.world.isRemote) continue;
            target.hurtResistantTime = 0;
            target.hurtTime = 0;
            target.setAbsorptionAmount(0.0F);
            boolean alive = target.isAlive();
            setHealthRaw(target, 0.0F);
            if (alive) {
                target.onDeath(task.source());
                forceDeathFields(target);
            }
            if (task.remove()) {
                if (!target.removed) target.remove();
            }
            if (!target.removed) KILL_QUEUE.put(entry.getKey(), new KillTask(target, task.source(), left, task.remove()));
        }
    }

    /** 非生物实体也可被攻击路径直接清除。 */
    public static void forceKill(Entity target, DamageSource source) {
        if (target == null || target.world.isRemote || target.removed) return;
        if (target instanceof LivingEntity) { LivingEntity living = (LivingEntity) target;
            forceKill(living, source);
            return;
        }
        target.remove();
        if (!target.removed) target.remove();
    }
}
