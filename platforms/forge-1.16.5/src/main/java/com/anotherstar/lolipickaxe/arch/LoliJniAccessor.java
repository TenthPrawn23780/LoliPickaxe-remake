package com.anotherstar.lolipickaxe.arch;

import com.sun.jna.Function;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

/**
 * JNI 层：只做<strong>安全</strong>的 JNI 调用，不把 Java 对象当 jobject 传给原生函数。
 *
 * <p><b>重要约束</b>：JNA 无法把任意 Java 对象转换为合法的 JNI 句柄
 * （直接传会崩溃）。因此本类只做不需要 jobject 参数的操作：
 * 保存 JNIEnv、读取 JNI 版本、以及为 JVMTI 回调提供上下文。
 * 需要操作实体字段时，走 Java 层（Unsafe/反射），不走 JNI。</p>
 *
 * <p>JNI 的真正价值在于 {@link LoliJvmti} 的 {@code ClassFileLoadHook}：
 * 那是虚拟机在类加载时主动把字节码交给我们的回调，不需要我们构造任何句柄。</p>
 */
public final class LoliJniAccessor {

    private LoliJniAccessor() {}

    /* ---- JNINativeInterface_ 索引（来自 jni.h，含 reserved 槽） ---- */
    private static final int JNI_GET_VERSION = 4;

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

    public static boolean bound() {
        return ok && jniEnv != null;
    }

    /** 读取 JNI 版本（唯一不接收 jobject 的常用函数）。 */
    public static int version() {
        try {
            Pointer table = jniTable;
            if (table == null) return 0;
            Function f = Function.getFunction(table.getPointer((long) JNI_GET_VERSION * Native.POINTER_SIZE));
            if (f == null) return 0;
            return f.invokeInt(new Object[]{jniEnv});
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** 供诊断：当前 JNI 状态描述。 */
    public static String status() {
        if (!ok) return "unavailable(" + lastError + ")";
        return "ok(version=0x" + Integer.toHexString(version()) + ")";
    }
}
