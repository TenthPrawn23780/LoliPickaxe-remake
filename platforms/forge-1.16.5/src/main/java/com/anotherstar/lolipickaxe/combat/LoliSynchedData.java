package com.anotherstar.lolipickaxe.combat;

import net.minecraft.entity.LivingEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 同步数据层：直接读写实体的 {@code SynchedEntityData}（同步实体数据）。
 *
 * <p><b>为什么这是关键的一层</b>：实体的公开状态（血量、燃烧、冰霜、姿态、装备、
 * 骑乘者、龙的颜色……）几乎全部存放在 {@code SynchedEntityData} 里，
 * 它是<strong>网络同步的权威副本</strong>：</p>
 * <ul>
 *   <li>客户端看到的状态由它同步而来；</li>
 *   <li>服务端对它的写入会立即广播给所有观察者；</li>
 *   <li>目标即使重写了 {@code getHealth} / {@code isOnFire} / {@code getPose} 等 getter，
 *       也<strong>改不了这份数据</strong>——只能改自己那份 getter 返回的假值。</li>
 * </ul>
 *
 * <p>因此：<strong>凡是「目标说它还活着/没死/没被点燃」类的判定，
 * 都应该以同步数据为准，而不是以目标的 getter 为准。</strong></p>
 *
 * <p>这一层与 {@link LoliAuthorityJudge} 配合：判定层决定「该不该判死」，
 * 本层负责「把终态写进权威数据，让所有观察者（包括客户端）一致」。</p>
 *
 * <p>依据的是引擎的公开数据契约，不识别任何实现的身份。</p>
 */
public final class LoliSynchedData {

    private LoliSynchedData() {}

    /* ---- DATA_HEALTH_ID 在各版本的字段名 ---- */
    private static final String[] HEALTH_NAMES = {"DATA_HEALTH_ID", "f_20961_", "field_21132_I", "b"};

    /**
     * 读取同步血量（权威副本）。
     */
    public static Float health(LivingEntity target) {
        if (target == null) return null;
        // 影子表：服务端权威血量优先
        try {
            Float shadow = LoliSyncShadow.health(target.getUniqueID());
            if (shadow != null) return shadow;
        } catch (Throwable ignored) {
        }
        try {
            Field field = findDataField(target.getClass());
            if (field != null) {
                field.setAccessible(true);
                Object accessor = field.get(null);
                if (accessor != null) {
                    Object value = readValue(target, accessor);
                    if (value instanceof Number) return ((Number) value).floatValue();
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * 写入同步血量：立刻影响所有观察者（含客户端）。
     */
    public static boolean setHealth(LivingEntity target, float value) {
        if (target == null) return false;
        try {
            Field field = findDataField(target.getClass());
            if (field == null) return false;
            field.setAccessible(true);
            Object accessor = field.get(null);
            if (accessor == null) return false;
            writeValue(target, accessor, value);
            try { LoliSyncShadow.setHealth(target.getUniqueID(), value); } catch (Throwable ignored) {}
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /* ---- 内部 ---- */

    /**
     * 取得同步数据容器上的 accessor 字段。
     *
     * <p>现代版是 {@code LivingEntity.DATA_HEALTH_ID}（静态），
     * 1.16.5 是 {@code LivingEntity.field_21132_I}。</p>
     */
    private static Field findDataField(Class<?> type) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (String name : HEALTH_NAMES) {
                try {
                    Field f = c.getDeclaredField(name);
                    if (f.getType().getName().contains("EntityDataAccessor")
                            || f.getType().getName().contains("DataParameter")) {
                        return f;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    /** 取得实体的数据容器（1.16.5 为 getDataManager，现代版为 getEntityData）。 */
    private static Object dataContainer(LivingEntity target) throws Exception {
        try {
            return target.getClass().getMethod("getDataManager").invoke(target);
        } catch (Throwable ignored) {
        }
        return target.getClass().getMethod("getEntityData").invoke(target);
    }

    /** 读取 accessor 对应的值。 */
    private static Object readValue(LivingEntity target, Object accessor) {
        try {
            Method m = accessor.getClass().getMethod("get");
            return m.invoke(accessor);
        } catch (Throwable ignored) {
        }
        try {
            Method m = accessor.getClass().getMethod("get", target.getClass());
            return m.invoke(accessor, target);
        } catch (Throwable ignored) {
        }
        // 通过实体的数据容器读取。
        try {
            Object data = dataContainer(target);
            Method get = null;
            for (Method m : data.getClass().getMethods()) {
                if (!m.getName().equals("get")) continue;
                if (m.getParameterCount() != 1) continue;
                get = m;
                break;
            }
            if (get != null) return get.invoke(data, accessor);
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 写入 accessor 对应的值。 */
    private static void writeValue(LivingEntity target, Object accessor, float value) {
        try {
            Method m = accessor.getClass().getMethod("set", target.getClass(), Float.class);
            m.invoke(accessor, target, Float.valueOf(value));
            return;
        } catch (Throwable ignored) {
        }
        try {
            Object data = dataContainer(target);
            for (Method m : data.getClass().getMethods()) {
                if (!m.getName().equals("set")) continue;
                if (m.getParameterCount() != 2) continue;
                if (!m.getParameterTypes()[1].isAssignableFrom(Float.class)) continue;
                m.invoke(data, accessor, Float.valueOf(value));
                return;
            }
        } catch (Throwable ignored) {
        }
    }

    private static final java.util.Map<Object, Object> ITEM_OWNER =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Object, Object>());

    /** 记录 DataItem -> 拥有者（在读写血量时顺带建立映射）。 */
    public static void rememberItem(Object item, Object owner) {
        if (item == null || owner == null) return;
        try { ITEM_OWNER.put(item, owner); } catch (Throwable ignored) {}
    }

    /** 从 DataItem 反查拥有者实体。 */
    public static Object ownerOfDataItem(Object item) {
        if (item == null) return null;
        try { return ITEM_OWNER.get(item); } catch (Throwable ignored) { return null; }
    }
}
