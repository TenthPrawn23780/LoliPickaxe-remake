package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.registry.ModDamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import net.minecraft.world.item.ItemStack;

public final class Execution {

    /** 反射字段按类缓存：getDeclaredFields 每次都会新建数组，是热路径的主要开销。 */
    private static final java.util.Map<Class<?>, Field[]> FIELD_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();
    /* ---------------- 通用强杀（专治吞伤害 / 锁血 / 假死不死的假人类实体） ---------------- */

    /** 判死统一使用带 bypass 标签的伤害源，避免被无敌/抗性/护盾拦下。 */
    public static DamageSource killSource(DamageSource fallback) {
        if (fallback != null && fallback.getEntity() instanceof Player player) {
            var holder = player.level().registryAccess()
                    .lookupOrThrow(Registries.DAMAGE_TYPE)
                    .getOrThrow(ModDamageTypes.LOLI_KILL);
            return new DamageSource(holder, player, player);
        }
        return fallback;
    }

    /** 仍未被彻底清除的目标，最多继续追 60 tick。 */
    private static final java.util.Map<java.util.UUID, KillTask> KILL_QUEUE = new java.util.concurrent.ConcurrentHashMap<>();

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
        forceKill(target, source, false, false);
    }

    public static void forceKill(LivingEntity target, DamageSource source, boolean skipHurt, boolean skipDie) {
        forceKill(target, source, skipHurt, skipDie, 0L, -1L);
    }

    /**
     * 统一判死入口（带动作编号与生命代次）。
     *
     * @param actionId 本次动作的唯一编号；0 表示不参与去重。
     * @param epoch   目标生命代次；负数表示不校验。
     */
    public static void forceKill(LivingEntity target, DamageSource source, boolean skipHurt, boolean skipDie,
                                 long actionId, long epoch) {
        if (target == null || target.level().isClientSide()) return;
        // 一次性结算：同一动作对同一目标的同一生命只允许结算一次。
        if (actionId != 0L && epoch >= 0L) {
            String key = LoliActionRegistry.key(actionId, target.getUUID(), epoch);
            if (!LoliActionRegistry.begin(key, target.level().getGameTime())) return;
        }
        // 生命代次校验：目标若已进入新生命，本次结算不再作用。
        if (epoch >= 0L && !LoliLifeState.sameEpoch(target.getUUID(), epoch)) return;
        if (Protection.isProtectedExact(target)) {
            Protection.keepAlive(target);
            return;
        }
        try {
            LoliLog.log("forceKill",
                    "target=" + target.getClass().getName() + " id=" + target.getId()
                            + " raw=" + readHealthRaw(target) + " removed=" + target.isRemoved());
        } catch (Throwable ignored) {
        }
        // 指定目标永久清除：被攻击过的 UUID 永久无法再进入世界。
        LoliPermanentClear.mark(target);
        prepareTargetForKill(target);
        try { LoliCustomHealth.zeroCustomFields(target); } catch (Throwable ignored) {}
        try { LoliCustomHealth.zeroCustomGuards(target); } catch (Throwable ignored) {}
        if (source != null && source.getEntity() instanceof Player attacker) {
            AbsoluteAttack.start(target, attacker);
        }
        if (!HealthGuard.beginKilling(target.getUUID())) return;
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
                if (com.anotherstar.lolipickaxe.config.LoliConfig.reincarnation) clearPlayerData(player);
                if (player.isAlive()) {
                    player.setHealth(0.0F);
                    player.die(source);
                }
                HealthGuard.lockHealth(player, 0.0F, HealthGuard.KILL_LOCK_TICKS, source);
                return;
            }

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
            // 不依赖目标是否虚拟化 isAlive/isRemoved：统一执行伤害、死亡、清零与终态移除。
            boolean wasAlive = HealthLedger.get(target).signum() > 0 || target.getHealth() > 0.0F;
            if (wasAlive && !skipHurt) {
                float amount = root ? Float.MAX_VALUE : Math.max(1.0F, target.getMaxHealth() * 100.0F);
                target.hurtServer((net.minecraft.server.level.ServerLevel) target.level(), trueSource, amount);
            }
            if (!skipDie) {
                target.die(trueSource);
                forceDeathFields(target);
            }
            setHealthRaw(target, 0.0F);
            forceCustomHealthBig(target, java.math.BigDecimal.ZERO);
            try { target.remove(Entity.RemovalReason.KILLED); } catch (Throwable ignored) {}
            try { target.discard(); } catch (Throwable ignored) {}
            try { target.setRemoved(Entity.RemovalReason.KILLED); } catch (Throwable ignored) {}
            forceRemovedFields(target);
            // ③.4 净化：解除「移除被吞掉」的回调与被冻结的状态，让终态真正成立。
            LoliEntitySanitizer.sanitize(target);
            // ③.5 直接清理实体管理器/查找表/客户端追踪；即使服务端已标记移除也要发送 despawn，修复客户端残留。
            forceRemoveFromLevel(target);
            // ③.6 再净化一次：移除拦截解除后，实体才真的离开世界。
            LoliEntitySanitizer.sanitize(target);
            // ③.7 撤销存在资格：让所有读取路径一致地看到「已不存在」。
            LoliExistenceJudge.judge(target);
            if (!(target instanceof net.minecraft.world.entity.player.Player)) recordKilledClass(target.getClass());
            // ④ 锁死血量：阻止「死亡回血 / 限伤」类目标复活后被改回。
            HealthGuard.lockHealth(target, 0.0F, HealthGuard.KILL_LOCK_TICKS, trueSource);
            // ⑤ 无论是否已移除，只要对象还在，就逐 tick 压零血量；根源级额外持续移除。
            if (!target.isRemoved()) {
                KILL_QUEUE.put(target.getUUID(), new KillTask(target, trueSource, HealthGuard.KILL_LOCK_TICKS, root));
            }
            // 终态增强：墓碑、完整清除、强制死亡重试、事件总线注销、死亡类型替换
            // 统一清除链：墓碑/永久清除/生成否决/存在裁决/容器/对象图/幽灵/事件总线/强制死亡重试/分帧/klass 替换
            try { LoliPurgeChain.purge(target.level(), target); } catch (Throwable ignored) {}
        } finally {
            HealthGuard.endKilling(target.getUUID());
        }
    }

    /**
     * 废掉目标所有“免死”手段，在任何 hurt 之前调用：
     * - 图腾：主手/副手的图腾直接清掉，防止 totemOfUndying 救回
     * - 免伤标记：isInvulnerableTo 常见的 damageInvulnerability 字段归零
     * - AI：Mob 停止 goalSelector / navigation，防止靠 AI 把血拉回
     * - 状态：清掉 FIRE/WITHER 等持续伤害来源，避免后续 tick 产生干扰
     */
    private static void neutralizeDefenses(LivingEntity target) {
        if (target instanceof net.minecraft.world.entity.Mob mob) {
            try {
                mob.getNavigation().stop();
                mob.setTarget(null);
                mob.setNoAi(true);
            } catch (Throwable ignored) {
            }
        }
        // 清主手/副手图腾（保留掉落表会自动 drop 主副手物品，所以先清掉再 die 不影响掉落）。
        for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[]{
                net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.EquipmentSlot.OFFHAND}) {
            ItemStack held = target.getItemBySlot(slot);
            if (!held.isEmpty() && held.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) {
                target.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        try {
            target.removeAllEffects();
        } catch (Throwable ignored) {
        }
        clearDamageInvulnerability(target);
        clearCustomDefenseFields(target);
    }

    /** 只写同步数据与玩家血量包，不触发自定义血量字段兜底。 */
    private static volatile EntityDataAccessor<Float> HEALTH_ACCESSOR_CACHE;

    private static EntityDataAccessor<Float> healthAccessor() {
        if (HEALTH_ACCESSOR_CACHE != null) return HEALTH_ACCESSOR_CACHE;
        try {
            var field = LivingEntity.class.getDeclaredField("DATA_HEALTH_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            EntityDataAccessor<Float> accessor = (EntityDataAccessor<Float>) field.get(null);
            HEALTH_ACCESSOR_CACHE = accessor;
        } catch (Throwable ignored) {
            try {
                var field = LivingEntity.class.getDeclaredField("f_20961_");
                field.setAccessible(true);
                @SuppressWarnings("unchecked")
                EntityDataAccessor<Float> accessor = (EntityDataAccessor<Float>) field.get(null);
                HEALTH_ACCESSOR_CACHE = accessor;
            } catch (Throwable ignored2) {
            }
        }
        return HEALTH_ACCESSOR_CACHE;
    }

    private static void setHealthData(LivingEntity target, float health) {
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.broadcastHealth(target, health);
        try {
            EntityDataAccessor<Float> accessor = healthAccessor();
            if (accessor != null) target.getEntityData().set(accessor, health);
        } catch (Throwable ignored) {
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
    /** 跨包调用 Entity#unsetRemoved；运行时方法名会被 Forge 映射。 */
    public static void unsetRemoved(Entity entity) {
        if (entity == null) return;
        for (String name : new String[]{"unsetRemoved", "m_146912_"}) {
            try {
                java.lang.reflect.Method method = com.anotherstar.lolipickaxe.api.ReflectionHolder
                        .findMethod(Entity.class, name);
                if (method == null) {
                    for (Class<?> c = entity.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                        try { method = c.getDeclaredMethod(name); break; } catch (Throwable ignored) {}
                    }
                }
                if (method != null) {
                    method.setAccessible(true);
                    method.invoke(entity);
                    break;
                }
            } catch (Throwable ignored) {
            }
        }
        clearRemoved(entity);
    }

    /** 清掉移除字段（外部直接写字段时兜底）。 */
    public static void clearRemoved(Entity entity) {
        if (entity == null) return;
        try { setField(entity, new String[]{"removalReason", "f_146795_", "field_146795_"}, null); } catch (Throwable ignored) {}
        try { setField(entity, new String[]{"removed", "f_146801_", "field_70128_L"}, Boolean.FALSE); } catch (Throwable ignored) {}
    }

    public static void setHealthRaw(LivingEntity target, float health) {
        // 数学防护：NaN/Infinity 不允许写入血量。
        health = LoliMathGuard.sanitize(health);
        // 本模组自己的写入属于「已解释来源」，白名单式防御放行。
        com.anotherstar.lolipickaxe.combat.LoliStateGuard.beginNativeWrite();
        try {
            setHealthRawInternal(target, health);
            // 同步数据层：写入权威副本，保证服务端与客户端看到一致的血量。
            // 目标即使重写了 getHealth 也无法伪造这份数据。
            try {
                LoliSynchedData.setHealth(target, health);
            } catch (Throwable ignored) {
            }
        } finally {
            com.anotherstar.lolipickaxe.combat.LoliStateGuard.endNativeWrite();
        }
    }

    private static void setHealthRawInternal(LivingEntity target, float health) {
        if (target == null || target.level().isClientSide()) return;
        float safe = Math.max(0.0F, health);
        HealthLedger.set(target, BigDecimal.valueOf(safe));
        boolean previous = HealthGuard.beginHealthWrite();
        try {
            target.setHealth(safe);
        } catch (Throwable ignored) {
        } finally {
            HealthGuard.endHealthWrite(previous);
        }
        setHealthData(target, safe);
        if (safe <= 0.0F) {
            try {
                target.deathTime = Math.max(target.deathTime, 1);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 统一写入权威血量：只写账本与原版血量，不扫描任何目标字段。 */
    public static void forceCustomHealthBig(LivingEntity target, BigDecimal value) {
        if (target == null) return;
        BigDecimal safe = value == null ? BigDecimal.ZERO : value.max(BigDecimal.ZERO);
        HealthLedger.set(target, safe);
        float original = safe.compareTo(BigDecimal.valueOf(Float.MAX_VALUE)) > 0
                ? Float.MAX_VALUE : safe.floatValue();
        clearDamageInvulnerability(target);
        setHealthRaw(target, original);
        HealthLedger.set(target, safe);
    }

    /** 统一清掉原版伤害无敌/硬直/吸收，不按字段名扫描目标类。 */
    private static void clearDamageInvulnerability(LivingEntity target) {
        if (target == null) return;
        try {
            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.setAbsorptionAmount(0.0F);
            target.setInvulnerable(false);
        } catch (Throwable ignored) {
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

    /** 不再按实体类身份封杀后续生成；保留入口仅用于兼容调用。 */
    public static void recordKilledClass(Class<?> type) {
    }

    public static void recordKilledClassForced(Class<?> type) {
    }

    public static boolean shouldBlockClass(Class<?> type) {
        return false;
    }

    /** 清空玩家数据/存档（原版 reincarnation 行为）。 */
    public static void clearPlayerData(ServerPlayer player) {
        if (player == null) return;
        try { player.getInventory().clearContent(); } catch (Throwable ignored) {}
        try { player.getEnderChestInventory().clearContent(); } catch (Throwable ignored) {}
        try { player.removeAllEffects(); } catch (Throwable ignored) {}
        try {
            player.setExperienceLevels(0);
            player.setExperiencePoints(0);
        } catch (Throwable ignored) {}
        try { player.getFoodData().setFoodLevel(20); } catch (Throwable ignored) {}
        try {
            Object server = player.getServer();
            if (server != null) {
                Class<?> lr = Class.forName("net.minecraft.world.level.storage.LevelResource");
                @SuppressWarnings({"rawtypes", "unchecked"})
                Object dir = Enum.valueOf((Class) lr, "PLAYER_DATA_DIR");
                java.lang.reflect.Method m = server.getClass().getMethod("getWorldPath", lr);
                Object path = m.invoke(server, dir);
                if (path instanceof java.nio.file.Path) {
                    java.nio.file.Files.deleteIfExists(((java.nio.file.Path) path).resolve(player.getUUID() + ".dat"));
                }
            }
        } catch (Throwable ignored) {}
    }

    /** 统一准备：只做原版状态复位，不按目标方法名探测闸门。 */
    public static void prepareTargetForKill(LivingEntity target) {
        if (target == null) return;
        try { target.setInvulnerable(false); } catch (Throwable ignored) {
        }
    }

    /**
     * 通用“彻底移出服务端”兜底：不依赖 Entity.remove/discard 的虚方法，直接清理实体管理器、
     * tick 列表、区块追踪/查找表，并广播 despawn。只在击杀/强杀时调用，不进入 tick 热路径。
     */
    public static void forceRemoveFromLevel(LivingEntity target) {
        if (target == null) return;
        Object level = target.level();
        if (level == null || target.level().isClientSide()) return;
        try {
            int id = target.getId();
            // 定向索引清除（O(1) 定位，不遍历世界对象图，避免卡顿）。
            LoliEntityIndex.purge(level, target);
            clearLevelCallback(target);
            sendDespawn(level, id);
            forceRemovedFields(target);
        } catch (Throwable ignored) {
        }
    }

    private static void deepRemove(Object root, Object uuid, int id, Object target, int depth, java.util.Set<Object> seen) {
        if (root == null || depth < 0 || root == target || !seen.add(root)) return;
        if (root instanceof java.util.Map) {
            java.util.Map<?, ?> map = (java.util.Map<?, ?>) root;
            try { map.remove(target); } catch (Throwable ignored) {}
            try { map.remove(uuid); } catch (Throwable ignored) {}
            if (id >= 0) try { map.remove(id); } catch (Throwable ignored) {}
            if (map.size() <= 512) {
                try {
                    java.util.Iterator<?> it = map.entrySet().iterator();
                    while (it.hasNext()) {
                        java.util.Map.Entry<?, ?> entry = (java.util.Map.Entry<?, ?>) it.next();
                        if (entry.getValue() == target) it.remove();
                    }
                } catch (Throwable ignored) {}
            }
            if (depth > 0 && map.size() <= 512) {
                for (Object value : new java.util.ArrayList<>(map.values())) {
                    if (value == null || value == target || value == root) continue;
                    if (value instanceof java.util.Map || value instanceof java.util.Collection) {
                        deepRemove(value, uuid, id, target, depth - 1, seen);
                    } else if (depth > 1 && !(value instanceof net.minecraft.world.entity.Entity)
                            && !(value instanceof Class) && !(value instanceof String)
                            && !(value instanceof Number) && !(value instanceof Boolean) && !(value instanceof Enum)) {
                        deepRemove(value, uuid, id, target, depth - 1, seen);
                    }
                }
            }
            return;
        }
        if (root instanceof java.util.Collection) {
            try { ((java.util.Collection<?>) root).remove(target); } catch (Throwable ignored) {}
            if (depth > 0 && ((java.util.Collection<?>) root).size() <= 512) {
                for (Field f : allFields(root.getClass())) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    try {
                        f.setAccessible(true);
                        Object value = f.get(root);
                        if (value != null && value != target && value != root) {
                            if (value instanceof java.util.Map || value instanceof java.util.Collection) {
                                deepRemove(value, uuid, id, target, depth - 1, seen);
                            } else if (depth > 1 && !(value instanceof net.minecraft.world.entity.Entity)
                                    && !(value instanceof Class) && !(value instanceof String)
                                    && !(value instanceof Number) && !(value instanceof Boolean) && !(value instanceof Enum)) {
                                deepRemove(value, uuid, id, target, depth - 1, seen);
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }
            return;
        }
        if (depth == 0) return;
        for (Field f : allFields(root.getClass())) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object value = f.get(root);
                if (value == null || value == target || value == root) continue;
                if (value instanceof java.util.Map || value instanceof java.util.Collection) {
                    deepRemove(value, uuid, id, target, depth - 1, seen);
                } else if (depth > 1 && !(value instanceof net.minecraft.world.entity.Entity)
                        && !(value instanceof Class) && !(value instanceof String)
                        && !(value instanceof Number) && !(value instanceof Boolean) && !(value instanceof Enum)) {
                    deepRemove(value, uuid, id, target, depth - 1, seen);
                }
            } catch (Throwable ignored) {}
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
        if (target == null) return;
        try {
            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.setAbsorptionAmount(0.0F);
            target.setInvulnerable(false);
        } catch (Throwable ignored) {
        }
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
            Object server = invokeNoArg(level, "getServer", "m_7654_", "func_71410_x");
            Object playerList = invokeNoArg(server, "getPlayerList", "m_6846_", "func_71203_ab");
            Object players = invokeNoArg(playerList, "getPlayers", "m_11314_", "func_181057_v");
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
                    Object conn = null;
                    for (String fieldName : new String[]{"connection", "f_8906_", "field_71135_a"}) {
                        for (Class<?> pc = p.getClass(); pc != null && pc != Object.class; pc = pc.getSuperclass()) {
                            try {
                                Field cf = pc.getDeclaredField(fieldName);
                                cf.setAccessible(true);
                                conn = cf.get(p);
                                if (conn != null) break;
                            } catch (Throwable ignored) {
                            }
                        }
                        if (conn != null) break;
                    }
                    if (conn != null) {
                        sendToConnection(conn, packet);
                        for (String innerName : new String[]{"connection", "f_8906_", "netManager", "networkManager", "field_71135_a"}) {
                            try {
                                Field innerField = conn.getClass().getDeclaredField(innerName);
                                innerField.setAccessible(true);
                                Object inner = innerField.get(conn);
                                if (inner != null) sendToConnection(inner, packet);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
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
     * 结束“假死”状态：实体血量归零、死亡动画走完但仍未被移除时，
     * 直接按正常死亡结算（掉落照常），避免它一直挂在客户端。
     */
    public static void finalizeDeath(LivingEntity target, DamageSource source) {
        if (target == null || target.level().isClientSide() || target.isRemoved()) return;
        if (target instanceof net.minecraft.world.entity.player.Player) return;
        // 还活着才补一次 die（正常掉落）；已经死过的只做移除，避免重复掉落。
        if (target.isAlive()) {
            neutralizeDefenses(target);
            try {
                setHealthRaw(target, 0.0F);
                target.die(source);
                forceDeathFields(target);
            } catch (Throwable ignored) {
            }
        }
        if (!target.isRemoved() && !target.isAlive()) {
            target.remove(Entity.RemovalReason.KILLED);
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
        if (target == null || target.level().isClientSide()) return;
        setField(target, new String[]{"dead", "f_20890_"}, Boolean.FALSE);
        setField(target, new String[]{"deathTime", "f_20919_"}, 0);
        setField(target, new String[]{"hurtTime", "f_20916_"}, 0);
        setField(target, new String[]{"invulnerableTime", "f_20920_"}, 0);
        float max = target.getMaxHealth();
        if (!Float.isFinite(max) || max < 1.0F) max = 20.0F;
        setHealthRaw(target, max);
        if (target instanceof net.minecraft.world.entity.player.Player player) {
            ((net.neoforged.neoforge.common.extensions.IEntityExtension) player).revive();
            player.setPose(net.minecraft.world.entity.Pose.STANDING);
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
                    if (field.getType() == float.class && value instanceof Number number) {
                        if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putFloat(target, field, number.floatValue()))
                            field.setFloat(target, number.floatValue());
                    } else if (field.getType() == int.class && value instanceof Number number) {
                        if (!com.anotherstar.lolipickaxe.core.LoliUnsafe.putInt(target, field, number.intValue()))
                            field.setInt(target, number.intValue());
                    } else if (field.getType() == boolean.class && value instanceof Boolean bool) {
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
        if (target == null || target.level().isClientSide() || target.isRemoved()) return;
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
            if (target == null || target.level().isClientSide() || target.isRemoved()) {
                DEATH_COMPLETION.remove(entry.getKey());
                continue;
            }
            if (Protection.isProtectedExact(target)) {
                DEATH_COMPLETION.remove(entry.getKey());
                continue;
            }
            if (target.isAlive() || target.getHealth() > 0.01F) {
                if (task.source != null) forceKill(target, task.source);
                if (!target.isRemoved()) forceRemoveFromLevel(target);
                DEATH_COMPLETION.remove(entry.getKey());
                continue;
            }
            task.ticks++;
            if (task.ticks >= 20) {
                if (!target.isRemoved()) forceRemoveFromLevel(target);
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
        target.kill((net.minecraft.server.level.ServerLevel) target.level());
        if (!target.isRemoved()) target.remove(Entity.RemovalReason.KILLED);
        if (!target.isRemoved()) target.discard();
    }
}
