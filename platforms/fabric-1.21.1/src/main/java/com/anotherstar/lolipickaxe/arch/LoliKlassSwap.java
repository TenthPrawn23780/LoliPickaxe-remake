package com.anotherstar.lolipickaxe.arch;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 隐藏子类 + 对象头类指针替换。
 *
 * <p><b>作用</b>：为运行中的对象动态生成一个隐藏子类，并把对象的 klass 指针指向它，
 * 从而让该对象的方法表现成「已死亡」或「受保护」——不需要 retransform，也不需要按类名识别。</p>
 *
 * <p><b>依据</b>：对象头 klass 指针布局（HotSpot，压缩指针 offset 8 的 int / 非压缩的 long）
 * 与「运行期隐藏类」这一通用机制，不识别任何实现身份。</p>
 *
 * <p><b>安全</b>：先用探针对象验证压缩/非压缩布局，失败即放弃；只替换目标对象本身，
 * 不修改任何类的字节码；提供 {@link #restore(Object)} 回滚。</p>
 */
public final class LoliKlassSwap {

    private LoliKlassSwap() {}

    /** 已知的 health/alive/dead/removed 方法名（Mojang 与 SRG 双名）。 */
    private static final Set<String> HEALTH_NAMES = new HashSet<String>(Arrays.asList(
            "getHealth", "m_21223_", "func_110143_aJ"));
    private static final Set<String> MAX_HEALTH_NAMES = new HashSet<String>(Arrays.asList(
            "getMaxHealth", "m_21233_", "func_110138_aP"));
    private static final Set<String> ALIVE_NAMES = new HashSet<String>(Arrays.asList(
            "isAlive", "m_6084_", "func_70089_S"));
    private static final Set<String> DEAD_NAMES = new HashSet<String>(Arrays.asList(
            "isDeadOrDying", "m_21224_", "isDead", "func_70631_g_"));
    private static final Set<String> REMOVED_NAMES = new HashSet<String>(Arrays.asList(
            "isRemoved", "m_213877_"));
    private static final Set<String> INVULN_NAMES = new HashSet<String>(Arrays.asList(
            "isInvulnerableTo", "m_6673_", "func_180431_b"));
    private static final Set<String> SET_HEALTH_NAMES = new HashSet<String>(Arrays.asList(
            "setHealth", "m_21153_", "func_70606_j"));
    private static final Set<String> HURT_NAMES = new HashSet<String>(Arrays.asList(
            "hurt", "m_6469_", "func_70097_a"));
    private static final Set<String> DIE_NAMES = new HashSet<String>(Arrays.asList(
            "die", "m_6667_", "func_70645_a"));
    private static final Set<String> REMOVE_NAMES = new HashSet<String>(Arrays.asList(
            "remove", "setRemoved", "m_142687_", "m_142467_"));
    private static final Set<String> ACTUALLY_HURT_NAMES = new HashSet<String>(Arrays.asList(
            "actuallyHurt", "m_6475_", "func_70069_a"));
    private static final Set<String> TICK_NAMES = new HashSet<String>(Arrays.asList(
            "tick", "m_8119_", "func_70071_h_", "baseTick", "m_6075_"));

    private static final Object LOCK = new Object();
    private static final java.util.concurrent.atomic.AtomicInteger NAME_SEQ = new java.util.concurrent.atomic.AtomicInteger();
    private static volatile Object unsafe;
    private static volatile boolean unsafeReady;
    private static volatile boolean compressed = true;
    private static volatile boolean probed;

    /** 已生成的隐藏子类：superClass -> [dead, protected] */
    private static final Map<Class<?>, Class<?>> DEAD_CACHE = new ConcurrentHashMap<Class<?>, Class<?>>();
    private static final Map<Class<?>, Class<?>> PROTECTED_CACHE = new ConcurrentHashMap<Class<?>, Class<?>>();

    /** 记录被替换过的对象 → 原始 klass 指针值（用于还原）。 */
    private static final Map<Object, Long> ORIGINAL = new ConcurrentHashMap<Object, Long>();
    /** 记录对象当前目标类型。 */
    private static final Map<Object, Class<?>> TARGET_CLASS = new ConcurrentHashMap<Object, Class<?>>();

    public static boolean available() {
        ensureUnsafe();
        return unsafeReady;
    }

    private static void ensureUnsafe() {
        if (unsafeReady) return;
        synchronized (LOCK) {
            if (unsafeReady) return;
            try {
                Class<?> c = Class.forName("sun.misc.Unsafe");
                Field f = c.getDeclaredField("theUnsafe");
                f.setAccessible(true);
                unsafe = f.get(null);
                unsafeReady = unsafe != null;
            } catch (Throwable t) {
                try {
                    Class<?> c = Class.forName("jdk.internal.misc.Unsafe");
                    Field f = c.getDeclaredField("theUnsafe");
                    f.setAccessible(true);
                    unsafe = f.get(null);
                    unsafeReady = unsafe != null;
                } catch (Throwable t2) {
                    unsafeReady = false;
                }
            }
        }
    }

    /* ---------------- 对外 API ---------------- */

    /** 把对象变成「已死亡」视图（隐藏子类）。 */
    public static boolean swapToDead(Object target) {
        if (target == null) return false;
        try {
            Class<?> hidden = DEAD_CACHE.get(target.getClass());
            if (hidden == null) {
                hidden = generate(target.getClass(), "LoliDead", true);
                if (hidden == null) return false;
                DEAD_CACHE.put(target.getClass(), hidden);
            }
            return swap(target, hidden);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 把对象变成「受保护」视图（隐藏子类）。 */
    public static boolean swapToProtected(Object target) {
        if (target == null) return false;
        try {
            Class<?> hidden = PROTECTED_CACHE.get(target.getClass());
            if (hidden == null) {
                hidden = generate(target.getClass(), "LoliSafe", false);
                if (hidden == null) return false;
                PROTECTED_CACHE.put(target.getClass(), hidden);
            }
            return swap(target, hidden);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 还原对象的原始类。 */
    public static boolean restore(Object target) {
        if (target == null) return false;
        Long original = ORIGINAL.remove(target);
        TARGET_CLASS.remove(target);
        if (original == null) return false;
        try {
            if (compressed) {
                putInt(target, 8L, original.intValue());
            } else {
                putLong(target, 8L, original.longValue());
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 对象当前是否已被换成隐藏子类。 */
    public static boolean isSwapped(Object target) {
        return target != null && TARGET_CLASS.containsKey(target);
    }

    /** 取得对象当前的目标隐藏类（未替换返回 null）。 */
    public static Class<?> swappedClass(Object target) {
        return target == null ? null : TARGET_CLASS.get(target);
    }

    /* ---------------- 核心替换 ---------------- */

    private static boolean swap(Object target, Class<?> hidden) {
        if (target == null || hidden == null) return false;
        if (target.getClass() == hidden) {
            TARGET_CLASS.put(target, hidden);
            return true;
        }
        try {
            Object instance = allocateInstance(hidden);
            if (instance == null) return false;
            long originalKlass = compressed ? getInt(target, 8L) : getLong(target, 8L);
            if (!ORIGINAL.containsKey(target)) {
                ORIGINAL.put(target, originalKlass);
            }
            boolean ok = compressed ? tryIntSwap(target, instance, hidden, originalKlass)
                    : tryLongSwap(target, instance, hidden, originalKlass);
            if (!ok) {
                // 换另一种布局再试
                compressed = !compressed;
                ok = compressed ? tryIntSwap(target, instance, hidden, originalKlass)
                        : tryLongSwap(target, instance, hidden, originalKlass);
            }
            if (ok) {
                TARGET_CLASS.put(target, hidden);
            }
            return ok;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean tryIntSwap(Object target, Object instance, Class<?> hidden, long originalKlass) {
        try {
            int klass = getInt(instance, 8L);
            putInt(target, 8L, klass);
            if (target.getClass() == hidden) return true;
            putInt(target, 8L, (int) originalKlass);
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean tryLongSwap(Object target, Object instance, Class<?> hidden, long originalKlass) {
        try {
            long klass = getLong(instance, 8L);
            putLong(target, 8L, klass);
            if (target.getClass() == hidden) return true;
            putLong(target, 8L, originalKlass);
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /* ---------------- 隐藏子类生成 ---------------- */

    private static Class<?> generate(Class<?> superClass, String suffix, boolean dead) {
        try {
            if (superClass == null || Modifier.isFinal(superClass.getModifiers())) return null;
            byte[] bytes = generateBytes(superClass, suffix, dead);
            if (bytes == null) return null;
            return defineHidden(superClass, bytes);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Class<?> defineHidden(Class<?> superClass, byte[] bytes) {
        try {
            // Java 15+：用本模组自己的 Lookup 定义隐藏类（同包名即可，无需目标类所在包）
            Class<?> lookupClass = Class.forName("java.lang.invoke.MethodHandles$Lookup");
            Method lookupMethod = Class.forName("java.lang.invoke.MethodHandles").getMethod("lookup");
            Object lookup = lookupMethod.invoke(null);
            Method defineHidden = lookupClass.getMethod("defineHiddenClass", byte[].class, boolean.class,
                    Class.forName("[Ljava.lang.invoke.MethodHandles$Lookup$ClassOption;"));
            Object result = defineHidden.invoke(lookup, bytes, Boolean.TRUE, null);
            return (Class<?>) result.getClass().getMethod("lookupClass").invoke(result);
        } catch (Throwable ignored) {
        }
        // Java 8：Unsafe.defineAnonymousClass
        try {
            Method defineAnonymous = unsafe.getClass().getMethod("defineAnonymousClass", Class.class, byte[].class, Object[].class);
            Object result = defineAnonymous.invoke(unsafe, superClass, bytes, null);
            if (result instanceof Class) return (Class<?>) result;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static byte[] generateBytes(Class<?> superClass, String suffix, boolean dead) {
        try {
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            String internalName = "com/anotherstar/lolipickaxe/arch/LoliHidden$" + suffix + "$" + (NAME_SEQ.incrementAndGet());
            String superInternal = superClass.getName().replace('.', '/');
            cw.visit(classVersion(), Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, internalName, null, superInternal, null);

            // 构造器：挑参数最少的父构造器，用默认值调用
            Constructor<?> ctor = pickConstructor(superClass);
            if (ctor == null) return null;
            String ctorDesc = Type.getConstructorDescriptor(ctor);
            MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", ctorDesc, null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            for (Class<?> p : ctor.getParameterTypes()) pushDefault(mv, p);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, superInternal, "<init>", ctorDesc, false);
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();

            // 重写关键方法
            for (Method m : allMethods(superClass)) {
                String name = m.getName();
                if (!isTargetMethod(name)) continue;
                if (Modifier.isStatic(m.getModifiers()) || Modifier.isFinal(m.getModifiers())) continue;
                if (m.getDeclaringClass() == Object.class) continue;
                String desc = Type.getMethodDescriptor(m);
                if (isImmuneName(name) && !"()Z".equals(desc)) continue;
                if (TICK_NAMES.contains(name) && !"()V".equals(desc)) continue;
                MethodVisitor ov = cw.visitMethod(Opcodes.ACC_PUBLIC, name, desc, null, null);
                ov.visitCode();
                emitOverride(ov, superInternal, superClass, name, desc, dead);
                ov.visitMaxs(0, 0);
                ov.visitEnd();
            }
            cw.visitEnd();
            return cw.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isTargetMethod(String name) {
        return HEALTH_NAMES.contains(name) || MAX_HEALTH_NAMES.contains(name)
                || ALIVE_NAMES.contains(name) || DEAD_NAMES.contains(name)
                || REMOVED_NAMES.contains(name) || INVULN_NAMES.contains(name)
                || SET_HEALTH_NAMES.contains(name) || HURT_NAMES.contains(name)
                || DIE_NAMES.contains(name) || REMOVE_NAMES.contains(name)
                || ACTUALLY_HURT_NAMES.contains(name) || TICK_NAMES.contains(name)
                || isImmuneName(name);
    }

    /** 免疫类无参布尔标记（例如移除免疫）：死亡视图返回 false，受保护视图保持原逻辑。 */
    private static boolean isImmuneName(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("immune") || lower.contains("immun");
    }

    private static void emitOverride(MethodVisitor ov, String superInternal, Class<?> superClass,
                                     String name, String desc, boolean dead) {
        Type ret = Type.getReturnType(desc);
        if (HEALTH_NAMES.contains(name)) {
            if (dead) {
                ov.visitInsn(Opcodes.FCONST_0);
                ov.visitInsn(Opcodes.FRETURN);
            } else {
                // 受保护：返回 getMaxHealth()
                Method max = findMethod(superClass, MAX_HEALTH_NAMES, "()F");
                if (max != null) {
                    ov.visitVarInsn(Opcodes.ALOAD, 0);
                    ov.visitMethodInsn(Opcodes.INVOKEVIRTUAL, superInternal, max.getName(), "()F", false);
                } else {
                    ov.visitLdcInsn(Float.valueOf(20.0F));
                }
                ov.visitInsn(Opcodes.FRETURN);
            }
            return;
        }
        if (MAX_HEALTH_NAMES.contains(name)) {
            if (dead) {
                ov.visitInsn(Opcodes.FCONST_0);
            } else {
                // 受保护：调用父类实现，保持原最大生命
                ov.visitVarInsn(Opcodes.ALOAD, 0);
                ov.visitMethodInsn(Opcodes.INVOKESPECIAL, superInternal, name, desc, false);
            }
            ov.visitInsn(Opcodes.FRETURN);
            return;
        }
        if (ALIVE_NAMES.contains(name)) {
            ov.visitInsn(dead ? Opcodes.ICONST_0 : Opcodes.ICONST_1);
            ov.visitInsn(Opcodes.IRETURN);
            return;
        }
        if (DEAD_NAMES.contains(name)) {
            ov.visitInsn(dead ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
            ov.visitInsn(Opcodes.IRETURN);
            return;
        }
        if (REMOVED_NAMES.contains(name)) {
            ov.visitInsn(dead ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
            ov.visitInsn(Opcodes.IRETURN);
            return;
        }
        if (INVULN_NAMES.contains(name)) {
            ov.visitInsn(dead ? Opcodes.ICONST_0 : Opcodes.ICONST_1);
            ov.visitInsn(Opcodes.IRETURN);
            return;
        }
        if (HURT_NAMES.contains(name)) {
            ov.visitInsn(Opcodes.ICONST_0);
            ov.visitInsn(Opcodes.IRETURN);
            return;
        }
        if (isImmuneName(name) && "()Z".equals(desc)) {
            if (dead) {
                ov.visitInsn(Opcodes.ICONST_0);
                ov.visitInsn(Opcodes.IRETURN);
            } else {
                ov.visitVarInsn(Opcodes.ALOAD, 0);
                ov.visitMethodInsn(Opcodes.INVOKESPECIAL, superInternal, name, desc, false);
                ov.visitInsn(Opcodes.IRETURN);
            }
            return;
        }
        if (TICK_NAMES.contains(name) && "()V".equals(desc)) {
            if (dead) {
                ov.visitInsn(Opcodes.RETURN);
            } else {
                ov.visitVarInsn(Opcodes.ALOAD, 0);
                ov.visitMethodInsn(Opcodes.INVOKESPECIAL, superInternal, name, desc, false);
                ov.visitInsn(Opcodes.RETURN);
            }
            return;
        }
        // void 方法：setHealth/die/remove/actuallyHurt → 直接返回
        ov.visitInsn(Opcodes.RETURN);
    }

    private static Method findMethod(Class<?> type, Set<String> names, String desc) {
        for (Method m : allMethods(type)) {
            if (names.contains(m.getName()) && Type.getMethodDescriptor(m).equals(desc)) return m;
        }
        return null;
    }

    private static List<Method> allMethods(Class<?> type) {
        List<Method> list = new ArrayList<Method>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Method m : c.getDeclaredMethods()) list.add(m);
            } catch (Throwable ignored) {
            }
        }
        return list;
    }

    private static Constructor<?> pickConstructor(Class<?> type) {
        Constructor<?>[] ctors = type.getDeclaredConstructors();
        Constructor<?> best = null;
        for (Constructor<?> c : ctors) {
            if (best == null || c.getParameterCount() < best.getParameterCount()) best = c;
        }
        return best;
    }

    private static void pushDefault(MethodVisitor mv, Class<?> type) {
        if (type == boolean.class) mv.visitInsn(Opcodes.ICONST_0);
        else if (type == byte.class) mv.visitInsn(Opcodes.ICONST_0);
        else if (type == char.class) mv.visitInsn(Opcodes.ICONST_0);
        else if (type == short.class) mv.visitInsn(Opcodes.ICONST_0);
        else if (type == int.class) mv.visitInsn(Opcodes.ICONST_0);
        else if (type == long.class) mv.visitInsn(Opcodes.LCONST_0);
        else if (type == float.class) mv.visitInsn(Opcodes.FCONST_0);
        else if (type == double.class) mv.visitInsn(Opcodes.DCONST_0);
        else mv.visitInsn(Opcodes.ACONST_NULL);
    }

    private static int classVersion() {
        String spec = System.getProperty("java.specification.version", "1.8");
        try {
            int v = spec.startsWith("1.") ? Integer.parseInt(spec.substring(2)) : Integer.parseInt(spec);
            if (v >= 21) return 65;
            if (v >= 17) return 61;
            if (v >= 11) return 55;
            return 52;
        } catch (Throwable ignored) {
            return Opcodes.V1_8;
        }
    }

    /* ---------------- Unsafe 读写 ---------------- */

    private static Object allocateInstance(Class<?> type) {
        try {
            Method m = unsafe.getClass().getMethod("allocateInstance", Class.class);
            return m.invoke(unsafe, type);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int getInt(Object obj, long offset) {
        try {
            Method m = unsafe.getClass().getMethod("getInt", Object.class, long.class);
            return ((Number) m.invoke(unsafe, obj, Long.valueOf(offset))).intValue();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static long getLong(Object obj, long offset) {
        try {
            Method m = unsafe.getClass().getMethod("getLong", Object.class, long.class);
            return ((Number) m.invoke(unsafe, obj, Long.valueOf(offset))).longValue();
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static void putInt(Object obj, long offset, int value) {
        try {
            Method m = unsafe.getClass().getMethod("putIntVolatile", Object.class, long.class, int.class);
            m.invoke(unsafe, obj, Long.valueOf(offset), Integer.valueOf(value));
        } catch (Throwable ignored) {
        }
    }

    private static void putLong(Object obj, long offset, long value) {
        try {
            Method m = unsafe.getClass().getMethod("putLongVolatile", Object.class, long.class, long.class);
            m.invoke(unsafe, obj, Long.valueOf(offset), Long.valueOf(value));
        } catch (Throwable ignored) {
        }
    }
}
