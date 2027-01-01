package com.anotherstar.lolipickaxe.arch;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.lang.reflect.Field;

/**
 * JNI 原生访问层：直接通过 JNI 操作对象字段。
 *
 * <p><b>为什么需要这一层</b>：Java 反射与 MethodHandle 都可能被拦截
 * （例如某些实现会检查调用栈、拒绝反射调用），也可能被隐藏类绕过。
 * JNI 是虚拟机层面最底层的接口：它不经过任何 Java 层的可重写逻辑，
 * 因此在桌面与移动端都稳定可用，且不需要修改启动参数。</p>
 *
 * <p><b>实现方式</b>：复用 {@link LoliJvmti} 已经取得的 {@code JNIEnv}，
 * 直接调用 JNI 函数表里的
 * {@code GetObjectClass} / {@code GetSuperClass} / {@code GetFieldID}
 * {@code Get/SetBooleanField} / {@code Get/SetIntField} / {@code Get/SetFloatField}
 * {@code Get/SetObjectField}。</p>
 *
 * <p>字段名是引擎公开的字段名，不含任何模组标识。</p>
 */
public final class LoliJniAccessor {

    private LoliJniAccessor() {}

    /* ---- JNINativeInterface_ 索引（来自 jni.h） ---- */
    private static final int JNI_GET_OBJECT_CLASS = 31;
    private static final int JNI_GET_SUPER_CLASS = 32;
    private static final int JNI_GET_FIELD_ID = 94;
    private static final int JNI_GET_BOOLEAN_FIELD = 96;
    private static final int JNI_SET_BOOLEAN_FIELD = 97;
    private static final int JNI_GET_INT_FIELD = 98;
    private static final int JNI_SET_INT_FIELD = 99;
    private static final int JNI_GET_FLOAT_FIELD = 102;
    private static final int JNI_SET_FLOAT_FIELD = 103;
    private static final int JNI_GET_OBJECT_FIELD = 104;
    private static final int JNI_SET_OBJECT_FIELD = 105;

    private static volatile Pointer jniEnv;
    private static volatile Pointer jniTable;
    private static volatile boolean ok;
    private static volatile String lastError = "";

    public static String lastError() {
        return lastError;
    }

    /** 是否可用。 */
    public static boolean isAvailable() {
        return ok;
    }

    /**
     * 绑定 JNIEnv。
     *
     * @param env JNIEnv 指针（由 JVMTI 的 ClassFileLoadHook 回调提供，或由 Agent 路径提供）。
     */
    public static boolean bind(Pointer env) {
        if (env == null) {
            lastError = "jni env is null";
            return false;
        }
        try {
            jniEnv = env;
            jniTable = env.getPointer(0);
            ok = jniTable != null;
            lastError = ok ? "" : "jni function table is null";
            return ok;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            ok = false;
            return false;
        }
    }

    /** 当前 JNIEnv 是否已绑定。 */
    public static boolean bound() {
        return ok && jniEnv != null;
    }

    private static Function fn(int index) {
        Pointer table = jniTable;
        if (table == null) return null;
        try {
            return Function.getFunction(table.getPointer((long) index * Native.POINTER_SIZE));
        } catch (Throwable ignored) {
            return null;
        }
    }

    /* ---- 字段访问 ---- */

    public static boolean getBoolean(Object target, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return false;
            Function f = fn(JNI_GET_BOOLEAN_FIELD);
            if (f == null) return false;
            Object v = f.invokeObject(new Object[]{jniEnv, id.owner, id.fieldId, target});
            return v != null && ((Number) v).intValue() != 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean setBoolean(Object target, boolean value, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return false;
            Function f = fn(JNI_SET_BOOLEAN_FIELD);
            if (f == null) return false;
            f.invokeInt(new Object[]{jniEnv, id.owner, id.fieldId, target, Integer.valueOf(value ? 1 : 0)});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int getInt(Object target, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return 0;
            Function f = fn(JNI_GET_INT_FIELD);
            if (f == null) return 0;
            Object v = f.invokeObject(new Object[]{jniEnv, id.owner, id.fieldId, target});
            return v == null ? 0 : ((Number) v).intValue();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public static boolean setInt(Object target, int value, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return false;
            Function f = fn(JNI_SET_INT_FIELD);
            if (f == null) return false;
            f.invokeInt(new Object[]{jniEnv, id.owner, id.fieldId, target, Integer.valueOf(value)});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static float getFloat(Object target, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return 0.0F;
            Function f = fn(JNI_GET_FLOAT_FIELD);
            if (f == null) return 0.0F;
            Object v = f.invokeObject(new Object[]{jniEnv, id.owner, id.fieldId, target});
            return v == null ? 0.0F : ((Number) v).floatValue();
        } catch (Throwable ignored) {
            return 0.0F;
        }
    }

    public static boolean setFloat(Object target, float value, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return false;
            Function f = fn(JNI_SET_FLOAT_FIELD);
            if (f == null) return false;
            f.invokeInt(new Object[]{jniEnv, id.owner, id.fieldId, target, Float.valueOf(value)});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static Object getObject(Object target, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return null;
            Function f = fn(JNI_GET_OBJECT_FIELD);
            if (f == null) return null;
            return f.invokeObject(new Object[]{jniEnv, id.owner, id.fieldId, target});
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean setObject(Object target, Object value, String... names) {
        try {
            FieldId id = findField(target, names);
            if (id == null) return false;
            Function f = fn(JNI_SET_OBJECT_FIELD);
            if (f == null) return false;
            f.invokeInt(new Object[]{jniEnv, id.owner, id.fieldId, target, value});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /* ---- 内部 ---- */

    private static final class FieldId {
        final Pointer owner;
        final Pointer fieldId;
        FieldId(Pointer owner, Pointer fieldId) {
            this.owner = owner;
            this.fieldId = fieldId;
        }
    }

    /**
     * 在继承链上查找字段，并取得 JNI 的 fieldId。
     *
     * <p>字段签名由 Java 反射取得字段类型后推导，因此任何 JNI 都能拿到正确的签名。</p>
     */
    private static FieldId findField(Object target, String[] names) {
        if (target == null || names == null || names.length == 0) return null;
        Function getObjectClass = fn(JNI_GET_OBJECT_CLASS);
        Function getSuperClass = fn(JNI_GET_SUPER_CLASS);
        Function getFieldId = fn(JNI_GET_FIELD_ID);
        if (getObjectClass == null || getFieldId == null) return null;
        // 先用 Java 反射确定每个名字对应的签名（在类上找，不在实例上找）。
        String[] signatures = new String[names.length];
        Class<?> type = target.getClass();
        for (int i = 0; i < names.length; i++) {
            signatures[i] = signatureOf(type, names[i]);
        }
        try {
            Pointer cls = getObjectClass.invokePointer(new Object[]{jniEnv, target});
            while (cls != null) {
                for (int i = 0; i < names.length; i++) {
                    if (signatures[i] == null) continue;
                    try {
                        Memory sig = new Memory(signatures[i].length() + 1);
                        sig.setString(0, signatures[i]);
                        Pointer fid = getFieldId.invokePointer(
                                new Object[]{jniEnv, cls, names[i], sig});
                        if (fid != null) return new FieldId(cls, fid);
                    } catch (Throwable ignored) {
                    }
                }
                if (getSuperClass == null) break;
                cls = getSuperClass.invokePointer(new Object[]{jniEnv, cls});
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 由 Java 反射的字段类型推导 JNI 签名。 */
    private static String signatureOf(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                return signatureOfType(f.getType());
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static String signatureOfType(Class<?> type) {
        if (type == boolean.class) return "Z";
        if (type == byte.class) return "B";
        if (type == char.class) return "C";
        if (type == short.class) return "S";
        if (type == int.class) return "I";
        if (type == long.class) return "J";
        if (type == float.class) return "F";
        if (type == double.class) return "D";
        return "L" + type.getName().replace('.', '/') + ";";
    }
}
