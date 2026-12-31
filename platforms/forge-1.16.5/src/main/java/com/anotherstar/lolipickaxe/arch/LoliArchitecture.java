package com.anotherstar.lolipickaxe.arch;

import com.anotherstar.lolipickaxe.combat.Execution;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/**
 * 通用架构底座：权威实体状态、能力图、影子注册表、增量对账、状态增量、伤害策略管线、平台适配、启动自检。
 * 所有判断基于运行时技术条件（字段/方法/状态/行为），不读取或比较任何特定模组身份。
 */
public final class LoliArchitecture {
    private static final Logger LOG = Logger.getLogger("lolipickaxe.arch");

    public enum State { NORMAL_DEATH, ERASED, PROTECTED, IGNORE }

    public interface PlatformAdapter {
        String name();
        boolean isClientSide();
        java.nio.file.Path configDir();
        java.nio.file.Path gameDir();
        boolean isModLoaded(String modId);
        void info(String message, Object... args);
        void warn(String message, Object... args);
    }

    public static final class GenericPlatformAdapter implements PlatformAdapter {
        public String name() { return "generic"; }
        public boolean isClientSide() { return false; }
        public java.nio.file.Path configDir() { return java.nio.file.Paths.get("config"); }
        public java.nio.file.Path gameDir() { return java.nio.file.Paths.get("."); }
        public boolean isModLoaded(String modId) { return false; }
        public void info(String message, Object... args) { }
        public void warn(String message, Object... args) { }
    }

    public interface DamagePolicy {
        int priority();
        boolean applies(DamageContext context);
        void apply(DamageContext context);
    }

    public static final class DamageContext {
        public final Entity target;
        public final DamageSource source;
        public final float amount;
        public boolean bypassDefense;
        public boolean erase;
        public DamageContext(Entity target, DamageSource source, float amount) {
            this.target = target;
            this.source = source;
            this.amount = amount;
        }
    }

    public static final class Delta {
        public final UUID id;
        public final State state;
        public final float health;
        public final int entityId;
        public final long sequence;
        public Delta(UUID id, State state, float health, int entityId, long sequence) {
            this.id = id; this.state = state; this.health = health; this.entityId = entityId; this.sequence = sequence;
        }
    }

    private static final class StateEntry {
        volatile State state;
        final WeakReference<Entity> ref;
        final int id;
        long sequence;
        StateEntry(Entity entity, State state) {
            this.state = state;
            this.ref = new WeakReference<Entity>(entity);
            this.id = id(entity);
        }
    }

    public static final class Capability {
        public final Field[] healthFields;
        public final Field[] defenseFields;
        public final Method[] healthSetters;
        public final boolean customHealth;
        Capability(Field[] healthFields, Field[] defenseFields, Method[] healthSetters) {
            this.healthFields = healthFields;
            this.defenseFields = defenseFields;
            this.healthSetters = healthSetters;
            this.customHealth = healthFields.length > 0 || healthSetters.length > 0;
        }
    }

    private static final Map<UUID, StateEntry> STATES = new ConcurrentHashMap<UUID, StateEntry>();
    private static final Map<UUID, StateEntry> CANONICAL = new ConcurrentHashMap<UUID, StateEntry>();
    private static final Map<Class<?>, Capability> CAPABILITIES = new ConcurrentHashMap<Class<?>, Capability>();
    private static final java.util.Set<UUID> DIRTY = Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final AtomicBoolean SELF_TEST = new AtomicBoolean(false);
    private static final List<DamagePolicy> POLICIES = new ArrayList<DamagePolicy>();
    private static final PlatformAdapter PLATFORM = new PlatformAdapter() {
        public String name() { return "api"; }
        public boolean isClientSide() { return false; }
        public java.nio.file.Path configDir() { return com.anotherstar.lolipickaxe.api.PlatformHolder.get().configDir(); }
        public java.nio.file.Path gameDir() { return com.anotherstar.lolipickaxe.api.PlatformHolder.get().gameDir(); }
        public boolean isModLoaded(String modId) { return com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded(modId); }
        public void info(String message, Object... args) { com.anotherstar.lolipickaxe.api.PlatformHolder.get().info(message, args); }
        public void warn(String message, Object... args) { com.anotherstar.lolipickaxe.api.PlatformHolder.get().warn(message, args); }
    };
    static {
        POLICIES.add(new DamagePolicy() {
            public int priority() { return 0; }
            public boolean applies(DamageContext context) { return context != null && context.bypassDefense && context.target instanceof LivingEntity; }
            public void apply(DamageContext context) {
                LivingEntity target = (LivingEntity) context.target;
                clearDefenses(target);
                applyHealth(target, 0.0F);
            }
        });
    }


    private LoliArchitecture() {}

    public static PlatformAdapter platform() { return PLATFORM; }

    public static void register(Entity entity) {
        if (entity == null) return;
        UUID uuid = uuid(entity);
        StateEntry old = STATES.get(uuid);
        State state = old == null ? State.NORMAL_DEATH : old.state;
        if (entity instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) state = State.PROTECTED;
        if (state == State.NORMAL_DEATH) {
            STATES.remove(uuid);
            CANONICAL.remove(uuid);
            return;
        }
        StateEntry entry = new StateEntry(entity, state);
        STATES.put(uuid, entry);
        CANONICAL.put(uuid, entry);
        if (state == State.PROTECTED) markDirty(uuid);
    }

    public static void markProtected(Entity entity) {
        if (entity == null) return;
        StateEntry entry = entry(entity, State.PROTECTED);
        entry.state = State.PROTECTED;
        CANONICAL.put(uuid(entity), entry);
        markDirty(uuid(entity));
        broadcastProtection(entity);
    }

    public static void markErased(Entity entity) {
        if (entity == null) return;
        StateEntry entry = entry(entity, State.ERASED);
        entry.state = State.ERASED;
        markDirty(uuid(entity));
        HEALTH_BROADCAST.remove(uuid(entity));
        PROTECTION_BROADCAST.remove(uuid(entity));
    }

    public static void markNormal(Entity entity) {
        if (entity == null) return;
        UUID uuid = uuid(entity);
        STATES.remove(uuid);
        CANONICAL.remove(uuid);
        DIRTY.remove(uuid);
        HEALTH_BROADCAST.remove(uuid);
        PROTECTION_BROADCAST.remove(uuid);
    }

    public static State state(Entity entity) {
        if (entity == null) return State.NORMAL_DEATH;
        StateEntry entry = STATES.get(uuid(entity));
        return entry == null ? State.NORMAL_DEATH : entry.state;
    }

    public static boolean isProtected(Entity entity) {
        return entity != null && isProtected(uuid(entity));
    }

    public static boolean isProtected(UUID uuid) {
        StateEntry entry = STATES.get(uuid);
        return entry != null && entry.state == State.PROTECTED;
    }

    public static boolean isErased(UUID uuid) {
        StateEntry entry = STATES.get(uuid);
        return entry != null && entry.state == State.ERASED;
    }

    public static void markDirty(UUID uuid) {
        if (uuid != null) DIRTY.add(uuid);
    }

    public static void unregister(Entity entity) {
        if (entity == null) return;
        UUID uuid = uuid(entity);
        STATES.remove(uuid);
        CANONICAL.remove(uuid);
        DIRTY.remove(uuid);
    }

    private static StateEntry entry(Entity entity, State fallback) {
        UUID uuid = uuid(entity);
        StateEntry entry = STATES.get(uuid);
        if (entry == null) {
            entry = new StateEntry(entity, fallback);
            STATES.put(uuid, entry);
        }
        return entry;
    }

    public static Capability capability(Class<?> type) {
        if (type == null) type = Entity.class;
        Capability cap = CAPABILITIES.get(type);
        if (cap != null) return cap;
        List<Field> health = new ArrayList<Field>();
        List<Field> defense = new ArrayList<Field>();
        List<Method> setters = new ArrayList<Method>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || Modifier.isFinal(f.getModifiers())) continue;
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (f.getType() == float.class || f.getType() == double.class) {
                    if (!n.contains("max") && !n.contains("regen") && !n.contains("cooldown")
                            && !n.contains("absorb") && !n.contains("timer") && !n.contains("time")
                            && (n.contains("health") || n.contains("healt") || n.contains("hp")
                            || n.contains("life") || n.contains("current") || n.contains("blood")
                            || n.contains("shadow") || n.contains("生命") || n.contains("血量"))) {
                        try { f.setAccessible(true); health.add(f); } catch (Throwable ignored) {}
                    }
                }
                if (n.contains("invulner") || n.contains("immune") || n.contains("undamage")
                        || n.contains("preventdeath") || n.contains("deathprotect")
                        || n.contains("shield") || n.contains("damagelimit") || n.contains("damagecap")
                        || n.contains("healthlimit") || n.contains("shadowhealth")
                        || n.contains("resurrect") || n.contains("revive")) {
                    try { f.setAccessible(true); defense.add(f); } catch (Throwable ignored) {}
                }
            }
            for (Method m : c.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers()) || m.getParameterTypes().length != 1) continue;
                String n = m.getName().toLowerCase(Locale.ROOT);
                if (!n.startsWith("set") || n.contains("max")) continue;
                if (n.contains("health") || n.contains("hp") || n.contains("blood")
                        || n.contains("life") || n.contains("current")) {
                    Class<?> p = m.getParameterTypes()[0];
                    if (p == float.class || p == double.class) {
                        try { m.setAccessible(true); setters.add(m); } catch (Throwable ignored) {}
                    }
                }
            }
        }
        cap = new Capability(health.toArray(new Field[0]), defense.toArray(new Field[0]), setters.toArray(new Method[0]));
        CAPABILITIES.put(type, cap);
        return cap;
    }

    public static Field[] healthFields(Class<?> type) {
        return capability(type).healthFields;
    }

    public static Field[] defenseFields(Class<?> type) {
        return capability(type).defenseFields;
    }

    public static Delta delta(Entity entity) {
        if (entity == null) return null;
        return new Delta(uuid(entity), state(entity), entity instanceof LivingEntity ? ((LivingEntity) entity).getHealth() : 0.0F,
                id(entity), SEQUENCE.incrementAndGet());
    }

    public static void applyDelta(Delta delta) {
        if (delta == null) return;
        StateEntry entry = STATES.get(delta.id);
        if (entry == null) return;
        entry.state = delta.state;
        entry.sequence = delta.sequence;
    }

    public static void runDamagePolicies(DamageContext context) {
        if (context == null || context.target == null) return;
        List<DamagePolicy> copy;
        synchronized (POLICIES) { copy = new ArrayList<DamagePolicy>(POLICIES); }
        Collections.sort(copy, new Comparator<DamagePolicy>() {
            public int compare(DamagePolicy a, DamagePolicy b) { return Integer.compare(a.priority(), b.priority()); }
        });
        for (DamagePolicy policy : copy) {
            try {
                if (policy.applies(context)) policy.apply(context);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void tick() {
        long start = System.nanoTime();
        int budget = 8;
        Iterator<UUID> it = DIRTY.iterator();
        while (it.hasNext() && budget-- > 0) {
            if (System.nanoTime() - start > 2000000L) break;
            UUID id = it.next();
            it.remove();
            StateEntry entry = STATES.get(id);
            if (entry == null) continue;
            Entity entity = entry.ref.get();
            if (entity == null) {
                STATES.remove(id);
                CANONICAL.remove(id);
                continue;
            }
            if (entry.state == State.ERASED && entity instanceof LivingEntity && !removed(entity)) {
                Execution.forceRemoveFromLevel((LivingEntity) entity);
                STATES.remove(id);
                CANONICAL.remove(id);
            } else if (entry.state == State.PROTECTED && removed(entity)) {
                restoreEntity(entity);
            }
        }
    }

    private static void restoreEntity(Entity entity) {
        try {
            setField(entity, "removed", Boolean.FALSE);
            setField(entity, "removalReason", null);
            Object level = level(entity);
            Method method = findMethod(level.getClass(), "addFreshEntity", Entity.class);
            if (method == null) method = findMethod(level.getClass(), "addEntity", Entity.class);
            if (method != null) method.invoke(level, entity);
        } catch (Throwable ignored) {
        }
    }

    private static Method findMethod(Class<?> type, String name, Class<?> parameter) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, parameter);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static void setField(Object target, String name, Object value) {
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (Throwable ignored) {
            }
        }
    }


    private static Method findNoArg(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static UUID uuid(Entity entity) {
        try {
            Method m = findNoArg(entity.getClass(), "getUUID");
            if (m != null) return (UUID) m.invoke(entity);
        } catch (Throwable ignored) {
        }
        try {
            Method m = findNoArg(entity.getClass(), "getUniqueID");
            if (m != null) return (UUID) m.invoke(entity);
        } catch (Throwable ignored) {
        }
        return new UUID(0L, 0L);
    }

    private static int id(Entity entity) {
        try {
            Method m = findNoArg(entity.getClass(), "getId");
            if (m != null) return ((Number) m.invoke(entity)).intValue();
        } catch (Throwable ignored) {
        }
        try {
            Method m = findNoArg(entity.getClass(), "getEntityId");
            if (m != null) return ((Number) m.invoke(entity)).intValue();
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private static boolean removed(Entity entity) {
        try {
            Method m = findNoArg(entity.getClass(), "isRemoved");
            if (m != null) return Boolean.TRUE.equals(m.invoke(entity));
        } catch (Throwable ignored) {
        }
        for (String name : new String[]{"removed", "f_146801_"}) {
            try {
                Field f = execFindField(entity.getClass(), name);
                if (f != null) {
                    f.setAccessible(true);
                    return Boolean.TRUE.equals(f.get(entity));
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static Object level(Entity entity) {
        try {
            Method m = findNoArg(entity.getClass(), "level");
            if (m != null) return m.invoke(entity);
        } catch (Throwable ignored) {
        }
        for (String name : new String[]{"world", "level"}) {
            try {
                Field f = execFindField(entity.getClass(), name);
                if (f != null) {
                    f.setAccessible(true);
                    return f.get(entity);
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Field execFindField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }


    public static void clearDefenses(LivingEntity target) {
        if (target == null) return;
        for (Field f : capability(target.getClass()).defenseFields) {
            try {
                f.setAccessible(true);
                Class<?> t = f.getType();
                if (t == boolean.class) f.setBoolean(target, false);
                else if (t == int.class) f.setInt(target, 0);
                else if (t == float.class) f.setFloat(target, 0.0F);
                else if (t == double.class) f.setDouble(target, 0.0D);
                else if (t == long.class) f.setLong(target, 0L);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void applyHealth(LivingEntity target, float value) {
        if (target == null) return;
        for (Field f : capability(target.getClass()).healthFields) {
            try {
                f.setAccessible(true);
                if (f.getType() == float.class) f.setFloat(target, value);
                else if (f.getType() == double.class) f.setDouble(target, value);
            } catch (Throwable ignored) {
            }
        }
        for (Method m : capability(target.getClass()).healthSetters) {
            try {
                m.setAccessible(true);
                if (m.getParameterTypes()[0] == float.class) m.invoke(target, value);
                else m.invoke(target, (double) value);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void eraseRelated(LivingEntity target, DamageSource source) {
        if (target == null) return;
        try {
            Method getPassengers = findNoArg(target.getClass(), "getPassengers");
            if (getPassengers != null) {
                Object value = getPassengers.invoke(target);
                if (value instanceof java.util.Collection) {
                    for (Object o : new ArrayList<Object>((java.util.Collection<?>) value)) {
                        if (o instanceof LivingEntity && o != target) Execution.forceKill((LivingEntity) o, source);
                    }
                }
            }
            Method getVehicle = findNoArg(target.getClass(), "getVehicle");
            if (getVehicle == null) getVehicle = findNoArg(target.getClass(), "getRidingEntity");
            if (getVehicle != null) {
                Object value = getVehicle.invoke(target);
                if (value instanceof LivingEntity && value != target) Execution.forceKill((LivingEntity) value, source);
            }
        } catch (Throwable ignored) {
        }
    }


    private static Method findMethodByArity(Class<?> type, String name, int arity) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterTypes().length == arity) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return null;
    }

    public static void registerPolicy(DamagePolicy policy) {
        if (policy == null) return;
        synchronized (POLICIES) { POLICIES.add(policy); }
    }

    public static void eraseArea(Object level, double x, double y, double z, double radius, DamageSource source) {
        if (level == null || radius <= 0) return;
        try {
            Object aabb = null;
            for (String name : new String[]{"net.minecraft.world.phys.AABB", "net.minecraft.util.math.AxisAlignedBB"}) {
                try {
                    Class<?> c = Class.forName(name);
                    aabb = c.getConstructor(double.class, double.class, double.class, double.class, double.class, double.class)
                            .newInstance(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
                    break;
                } catch (Throwable ignored) {
                }
            }
            if (aabb == null) return;
            Method method = findMethodByArity(level.getClass(), "getEntitiesOfClass", 3);
            if (method == null) method = findMethodByArity(level.getClass(), "getEntitiesWithinAABB", 3);
            if (method == null) return;
            Object result = method.invoke(level, LivingEntity.class, aabb, (java.util.function.Predicate<Entity>) e -> true);
            if (!(result instanceof java.util.Collection)) return;
            for (Object o : new ArrayList<Object>((java.util.Collection<?>) result)) {
                if (!(o instanceof LivingEntity)) continue;
                LivingEntity entity = (LivingEntity) o;
                if (state(entity) == State.PROTECTED) continue;
                if (entity.getClass().getName().contains("Player")) continue;
                Execution.forceKill(entity, source);
            }
        } catch (Throwable ignored) {
        }
    }


    public static final class SpawnBan {
        final Class<?> type;
        final Object level;
        final double x, y, z, radius;
        final long expiresAt;
        final String dimension;
        SpawnBan(Class<?> type, Object level, String dimension, double x, double y, double z, double radius, long expiresAt) {
            this.type = type; this.level = level; this.dimension = dimension;
            this.x = x; this.y = y; this.z = z; this.radius = radius; this.expiresAt = expiresAt;
        }
    }

    private static final java.util.List<SpawnBan> SPAWN_BANS = new java.util.concurrent.CopyOnWriteArrayList<SpawnBan>();

    public static void banSpawn(Class<?> type, Object level, double x, double y, double z, double radius, long ttlMillis) {
        if (type == null) return;
        long expires = ttlMillis <= 0 ? Long.MAX_VALUE : System.currentTimeMillis() + ttlMillis;
        SPAWN_BANS.add(new SpawnBan(type, level, dimensionKey(level), x, y, z, Math.max(0.0D, radius), expires));
        saveSpawnBans();
    }

    public static boolean shouldBlockSpawn(Entity entity) {
        if (entity == null) return false;
        try {
            if (Execution.shouldBlockClass(entity.getClass())) return true;
        } catch (Throwable ignored) {
        }
        long now = System.currentTimeMillis();
        for (SpawnBan ban : SPAWN_BANS) {
            if (ban.expiresAt < now) {
                SPAWN_BANS.remove(ban);
                continue;
            }
            try {
                if (!ban.type.isInstance(entity)) continue;
                String currentDimension = dimensionKey(level(entity));
                if (ban.dimension != null && !ban.dimension.isEmpty()
                        && !ban.dimension.equals(currentDimension)) continue;
                double dx = coord(entity, "getX", "getPosX") - ban.x;
                double dy = coord(entity, "getY", "getPosY") - ban.y;
                double dz = coord(entity, "getZ", "getPosZ") - ban.z;
                if (dx * dx + dy * dy + dz * dz <= ban.radius * ban.radius) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static double coord(Entity entity, String... names) {
        for (String name : names) {
            try {
                Method m = findNoArg(entity.getClass(), name);
                if (m != null) {
                    Object v = m.invoke(entity);
                    if (v instanceof Number) return ((Number) v).doubleValue();
                }
            } catch (Throwable ignored) {
            }
        }
        return 0.0D;
    }


    private static final class HealthBroadcast {
        final float health;
        final long time;
        HealthBroadcast(float health, long time) { this.health = health; this.time = time; }
    }

    private static final Map<UUID, HealthBroadcast> HEALTH_BROADCAST = new ConcurrentHashMap<UUID, HealthBroadcast>();
    private static final java.util.Set<UUID> PROTECTION_BROADCAST = Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());

    private static Object invokeNoArg(Object target, String... names) {
        for (String name : names) {
            try {
                Method m = findNoArg(target.getClass(), name);
                if (m != null) return m.invoke(target);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static void sendClientEffect(Object player, int type, int ticks) {
        try {
            Class<?> network = Class.forName("com.anotherstar.lolipickaxe.network.ModNetwork");
            for (Method m : network.getMethods()) {
                if (m.getName().equals("sendClientEffect") && m.getParameterTypes().length == 3) {
                    m.setAccessible(true);
                    m.invoke(null, player, type, ticks);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void broadcastHealth(Entity entity, float health) {
        if (entity == null) return;
        UUID uuid = uuid(entity);
        long now = System.currentTimeMillis();
        HealthBroadcast last = HEALTH_BROADCAST.get(uuid);
        if (last != null && now - last.time < 50L) return;
        if (last != null && Math.abs(last.health - health) < 0.01F && now - last.time < 500L) return;
        HEALTH_BROADCAST.put(uuid, new HealthBroadcast(health, now));
        try {
            Object level = level(entity);
            if (level == null) return;
            Object server = invokeNoArg(level, "getServer");
            if (server == null) return;
            Object playerList = invokeNoArg(server, "getPlayerList");
            if (playerList == null) return;
            Object players = invokeNoArg(playerList, "getPlayers");
            if (!(players instanceof java.util.Collection)) return;
            int encoded = Math.min(Math.max((int) (health * 100.0F), 0), 2000000000);
            for (Object p : (java.util.Collection<?>) players) sendClientEffect(p, 100000 + id(entity), encoded);
        } catch (Throwable ignored) {
        }
    }


    private static String dimensionKey(Object level) {
        if (level == null) return null;
        try {
            Method m = findNoArg(level.getClass(), "dimension");
            if (m == null) m = findNoArg(level.getClass(), "getDimensionKey");
            if (m != null) {
                Object key = m.invoke(level);
                if (key != null) {
                    try {
                        Method loc = findNoArg(key.getClass(), "location");
                        if (loc == null) loc = findNoArg(key.getClass(), "getLocation");
                        if (loc != null) return String.valueOf(loc.invoke(key));
                    } catch (Throwable ignored) {
                    }
                    return String.valueOf(key);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static java.nio.file.Path spawnBanFile() {
        try {
            return com.anotherstar.lolipickaxe.api.PlatformHolder.get().configDir()
                    .resolve("lolipickaxe-spawn-bans.txt");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void saveSpawnBans() {
        try {
            java.nio.file.Path file = spawnBanFile();
            if (file == null) return;
            java.nio.file.Files.createDirectories(file.getParent());
            java.util.List<String> lines = new ArrayList<String>();
            for (SpawnBan ban : SPAWN_BANS) {
                if (ban.expiresAt < System.currentTimeMillis()) continue;
                lines.add(ban.type.getName() + "|" + (ban.dimension == null ? "" : ban.dimension)
                        + "|" + ban.x + "|" + ban.y + "|" + ban.z + "|" + ban.radius + "|" + ban.expiresAt);
            }
            java.nio.file.Files.write(file, lines, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    private static void loadSpawnBans() {
        try {
            java.nio.file.Path file = spawnBanFile();
            if (file == null || !java.nio.file.Files.exists(file)) return;
            java.util.List<String> lines = java.nio.file.Files.readAllLines(file, java.nio.charset.StandardCharsets.UTF_8);
            for (String line : lines) {
                try {
                    String[] p = line.split("\\|", -1);
                    if (p.length < 7) continue;
                    long expires = Long.parseLong(p[6]);
                    if (expires < System.currentTimeMillis()) continue;
                    Class<?> type = Class.forName(p[0]);
                    SPAWN_BANS.add(new SpawnBan(type, null, p[1], Double.parseDouble(p[2]),
                            Double.parseDouble(p[3]), Double.parseDouble(p[4]), Double.parseDouble(p[5]), expires));
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }


    public static void broadcastProtection(Entity entity) {
        if (entity == null) return;
        UUID uuid = uuid(entity);
        if (!PROTECTION_BROADCAST.add(uuid)) return;
        try {
            Object level = level(entity);
            if (level == null) return;
            Object server = invokeNoArg(level, "getServer");
            if (server == null) return;
            Object playerList = invokeNoArg(server, "getPlayerList");
            if (playerList == null) return;
            Object players = invokeNoArg(playerList, "getPlayers");
            if (!(players instanceof java.util.Collection)) return;
            for (Object p : (java.util.Collection<?>) players) sendClientEffect(p, 200000 + id(entity), 1);
        } catch (Throwable ignored) {
        }
    }


    public static boolean isAndroid() {
        try {
            String osVersion = System.getProperty("os.version", "");
            String vmName = System.getProperty("java.vm.name", "");
            String vendor = System.getProperty("java.vendor", "");
            if (osVersion.toLowerCase(java.util.Locale.ROOT).contains("android")) return true;
            if (vmName.toLowerCase(java.util.Locale.ROOT).contains("dalvik")) return true;
            if (vendor.equalsIgnoreCase("N/A")) return true;
            return new java.io.File("/system/build.prop").exists();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void selfTest() {
        loadSpawnBans();
        if (!SELF_TEST.compareAndSet(false, true)) return;
        if (!isAndroid()) {
            try {
                LoliDynamicAgent.attach();
                LoliSelfHeal.retransform();
            } catch (Throwable ignored) {
            }
        }
        try {
            Class<?> hooks = Class.forName("com.anotherstar.lolipickaxe.core.LoliTransformHooks");
            boolean ok = hasMethod(hooks, "allowRemove") && hasMethod(hooks, "allowDie") && hasMethod(hooks, "allowHurt");
            LOG.info("LoliPickaxe architecture self-test: hooks=" + (ok ? "ok" : "partial"));
        } catch (Throwable t) {
            LOG.info("LoliPickaxe architecture self-test: reflection fallback enabled");
        }
    }

    private static boolean hasMethod(Class<?> type, String name) {
        for (Method m : type.getDeclaredMethods()) if (m.getName().equals(name)) return true;
        return false;
    }
}
