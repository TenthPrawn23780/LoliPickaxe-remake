package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * 血量终态写入器：直接修复 SynchedEntityData.DataItem.f_135391_（1.20.1 真实血量存储），
 * 并清理第三方写入的「血量上限/影子血量」NBT，防止读取路径持续把血量压回负值。
 *
 * <p>只依据公开 JVM/游戏数据结构与标签语义，不识别任何模组身份。</p>
 */
public final class LoliHealthSink {

    private LoliHealthSink() {}

    private static volatile Object unsafe;
    private static volatile long dataItemValueOffset = -1L;
    private static volatile boolean offsetReady;
    private static volatile long lastLog;

    private static void init() {
        if (offsetReady) return;
        offsetReady = true;
        try {
            Class<?> u = Class.forName("sun.misc.Unsafe");
            Field uf = u.getDeclaredField("theUnsafe");
            uf.setAccessible(true);
            unsafe = uf.get(null);
            Class<?> dataItem = findClass("net.minecraft.network.syncher.SynchedEntityData$DataItem",
                    "net.minecraft.network.datasync.EntityDataManager$DataEntry");
            if (dataItem != null) {
                for (Field f : LoliReflect.allFields(dataItem)) {
                    Object t = f.getType();
                    if (t == Object.class) {
                        String n = f.getName();
                        if ("f_135391_".equals(n) || "value".equals(n) || "field_21132_a".equals(n)) {
                            Method off = unsafe.getClass().getMethod("objectFieldOffset", Field.class);
                            off.setAccessible(true);
                            Object r = off.invoke(unsafe, f);
                            if (r instanceof Number) {
                                dataItemValueOffset = ((Number) r).longValue();
                                break;
                            }
                        }
                    }
                }
            }
            if (dataItemValueOffset < 0L) {
                LoliLog.info("healthSinkInit", "DataItem.value offset not found");
            }
        } catch (Throwable t) {
            LoliLog.info("healthSinkInit", "failed: " + t);
        }
    }

    private static Class<?> findClass(String... names) {
        for (String n : names) {
            try { return Class.forName(n); } catch (Throwable ignored) {}
        }
        return null;
    }

    /** 保护受保护实体的血量不被外部压成非法值；返回是否执行了修复。 */
    public static boolean enforce(net.minecraft.entity.LivingEntity living) {
        if (living == null) return false;
        try { LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        if (!Protection.isProtectedExact(living)) return false;
        init();
        float max = living.getMaxHealth();
        if (!Float.isFinite(max) || max < 1.0F) max = 20.0F;
        float raw = Execution.readHealthRaw(living);
        if (Float.isFinite(raw) && raw >= max) return false;

        // ① 清理第三方挂在实体持久 NBT 上的血量上限/影子血量，避免读血时被 Math.min 压回。
        try { clearHealthOverrides(living); } catch (Throwable ignored) {}

        // ② 同步数据 DataItem.f_135391_ 直写（绕过 setHealth / SynchedEntityData.set 拦截）。
        try { patchDataItem(living, max); } catch (Throwable ignored) {}

        // ③ 标准同步数据 + 白名单 setHealth 兜底。
        try { LoliSynchedData.setHealth(living, max); } catch (Throwable ignored) {}
        try {
            boolean prev = HealthGuard.beginHealthWrite();
            try { living.setHealth(max); }
            finally { HealthGuard.endHealthWrite(prev); }
        } catch (Throwable ignored) {}
        try {
            if (living instanceof net.minecraft.entity.player.PlayerEntity) {
                net.minecraft.entity.player.PlayerEntity p = (net.minecraft.entity.player.PlayerEntity) living;
                p.deathTime = 0;
                p.hurtTime = 0;
            }
        } catch (Throwable ignored) {}

        long now = System.currentTimeMillis();
        if (now - lastLog > 3000L) {
            lastLog = now;
            LoliLog.info("healthSink",
                    "class=" + living.getClass().getName() + " raw=" + raw + " -> " + max
                            + " dataItemOffset=" + dataItemValueOffset);
        }
        return true;
    }

    /** 用 Unsafe.putObject 直写 DataItem.f_135391_，不经过任何 set() 方法。 */
    private static void patchDataItem(net.minecraft.entity.LivingEntity living, float max) {
        Object data = null;
        try { data = living.getClass().getMethod("getDataManager").invoke(living); }
        catch (Throwable ignored) {
            try { data = living.getClass().getMethod("getEntityData").invoke(living); } catch (Throwable ignored2) {}
        }
        if (data == null) return;
        Object acc = invokeAccessor();
        if (acc == null) return;
        int id = accessorId(acc);
        if (id < 0) return;
        Object item = dataItemById(data, id);
        if (item == null) return;
        try { LoliSynchedData.rememberItem(item, living); } catch (Throwable ignored) {}
        if (unsafe != null && dataItemValueOffset >= 0L) {
            try {
                Method put = unsafe.getClass().getMethod("putObject", Object.class, long.class, Object.class);
                put.setAccessible(true);
                put.invoke(unsafe, item, Long.valueOf(dataItemValueOffset), Float.valueOf(max));
                return;
            } catch (Throwable ignored) {}
        }
        for (Field f : LoliReflect.allFields(item.getClass())) {
            if (f.getType() != Object.class) continue;
            try {
                f.setAccessible(true);
                f.set(item, Float.valueOf(max));
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static int accessorId(Object acc) {
        for (Field f : LoliReflect.allFields(acc.getClass())) {
            if (f.getType() == int.class || f.getType() == Integer.class) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(acc);
                    if (v instanceof Number) return ((Number) v).intValue();
                } catch (Throwable ignored) {}
            }
        }
        try {
            Method m = acc.getClass().getMethod("m_135015_");
            m.setAccessible(true);
            return ((Number) m.invoke(acc)).intValue();
        } catch (Throwable ignored) {}
        return -1;
    }

    private static Object dataItemById(Object data, int id) {
        for (Field f : LoliReflect.allFields(data.getClass())) {
            try {
                f.setAccessible(true);
                Object v = f.get(data);
                if (v instanceof Map) {
                    Object item = ((Map<?, ?>) v).get(Integer.valueOf(id));
                    if (item != null) return item;
                } else if (v != null && v.getClass().isArray()
                        && id < java.lang.reflect.Array.getLength(v)) {
                    Object item = java.lang.reflect.Array.get(v, id);
                    if (item != null) return item;
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /**
     * 按通用语义清理实体持久 NBT 里会影响血量读写的浮点覆盖项
     * （含 health_limit / shadow_health 等键），不按任何模组身份识别。
     */
    private static void clearHealthOverrides(net.minecraft.entity.LivingEntity living) {
        net.minecraft.nbt.CompoundNBT persistent = living.getPersistentData();
        clearNestedFloats(persistent, "entity_data_container");
        clearNestedFloats(persistent, "omnimobs_entity_data_container");
    }

    private static void clearNestedFloats(net.minecraft.nbt.CompoundNBT root, String suffix) {
        for (Object ko : new java.util.ArrayList<Object>(root.keySet())) {
            String key = String.valueOf(ko);
            if (!key.endsWith(suffix)) continue;
            try {
                net.minecraft.nbt.INBT tag = root.get(key);
                if (!(tag instanceof net.minecraft.nbt.CompoundNBT)) continue;
                net.minecraft.nbt.CompoundNBT nested = (net.minecraft.nbt.CompoundNBT) tag;
                for (Object nko : new java.util.ArrayList<Object>(nested.keySet())) {
                    String nk = String.valueOf(nko);
                    String low = nk.toLowerCase(java.util.Locale.ROOT);
                    if (low.contains("health") || low.contains("shadow") || low.contains("limit")) {
                        nested.remove(nk);
                        LoliLog.log("healthNbtClear", "key=" + nk, 3000L);
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    private static Object invokeAccessor() {
        for (String n : new String[]{"DATA_HEALTH_ID", "field_21132_I"}) {
            try {
                Field f = net.minecraft.entity.LivingEntity.class.getDeclaredField(n);
                f.setAccessible(true);
                Object v = f.get(null);
                if (v != null) return v;
            } catch (Throwable ignored) {}
        }
        return null;
    }
}
