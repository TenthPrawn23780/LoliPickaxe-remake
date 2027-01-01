package com.anotherstar.lolipickaxe.arch;

import com.sun.jna.Callback;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;

import java.lang.reflect.Method;

/**
 * JVMTI via JNA：不改启动参数，直接在当前 JVM 里拿 JVMTI 环境并安装 ClassFileLoadHook。
 *
 * <p>与 Java Agent attach 的区别：Java Agent 走 {@code Instrumentation}，
 * 受限于 {@code isRetransformClassesSupported()}；本实现直接调用 JVM 导出的
 * {@code JNI_GetCreatedJavaVMs} 与 JNI 的 {@code GetEnv} 取得 JVMTI 环境，
 * 再用 JVMTI 的 {@code SetEventCallbacks} + {@code SetEventNotificationMode}
 * 打开 {@code JVMTI_EVENT_CLASS_FILE_LOAD_HOOK}。</p>
 *
 * <p>这样可以在不依赖 retransform 能力的前提下，覆盖所有运行期定义的类
 * （包括运行期定义的隐藏类），并且只依据通用技术条件，不识别任何模组身份。</p>
 *
 * <p>所有步骤失败都静默回退，纯 Java 路径继续可用。</p>
 */
public final class LoliJvmti {

    private LoliJvmti() {}

    /* ---- 诊断：记录失败原因，便于在日志中确认 JVMTI 为何不可用 ---- */
    private static volatile String lastError = "";

    public static String lastError() {
        return lastError;
    }

    private static void fail(String reason) {
        lastError = reason == null ? "unknown" : reason;
    }

    /* ---- JNI InvokeInterface 表索引（来自 jni.h 的 JNIInvokeInterface_） ---- */
    private static final int JNI_GET_ENV = 6;

    /* ---- JVMTI 函数表索引（来自 jvmti.h 的 jvmtiInterface_1_） ---- */
    private static final int JVMTI_SET_EVENT_NOTIFICATION_MODE = 1;
    private static final int JVMTI_GET_CURRENT_THREAD = 17;
    private static final int JVMTI_IS_MODIFIABLE_CLASS = 44;
    private static final int JVMTI_ALLOCATE = 45;
    private static final int JVMTI_DEALLOCATE = 46;
    private static final int JVMTI_GET_CLASS_SIGNATURE = 47;
    private static final int JVMTI_GET_LOADED_CLASSES = 77;
    private static final int JVMTI_SET_EVENT_CALLBACKS = 121;
    private static final int JVMTI_GET_POTENTIAL_CAPABILITIES = 139;
    private static final int JVMTI_ADD_CAPABILITIES = 141;
    private static final int JVMTI_RETRANSFORM_CLASSES = 151;
    private static final int JVMTI_REDEFINE_CLASSES = 86;

    /* ---- jvmtiEventCallbacks 的槽位（来自 jvmti.h 的 jvmtiEventCallbacks） ---- */
    private static final int CALLBACK_SLOT_COUNT = 37;
    private static final int CALLBACK_CLASS_FILE_LOAD_HOOK = 4;

    /* ---- JVMTI 能力位 ---- */
    private static final long CAP_CAN_GENERATE_ALL_CLASS_HOOK_EVENTS = 1L << 26;
    private static final long CAP_CAN_RETRANSFORM_CLASSES = 1L << 37;
    private static final long CAP_CAN_REDEFINE_CLASSES = 1L << 9;
    private static final long CAP_CAN_REDEFINE_ANY_CLASS = 1L << 21;

    private static final int JVMTI_VERSION_1_2 = 0x30010200;
    private static final int JVMTI_EVENT_CLASS_FILE_LOAD_HOOK = 54;
    private static final int JVMTI_EVENT_MODE_ENABLE = 1;

    private static volatile boolean installed;
    private static volatile boolean ok;
    private static volatile boolean redefineSupported;
    private static volatile Pointer jvmtiEnv;

    /** ClassFileLoadHook 回调签名必须与 jvmti.h 的 jvmtiEventClassFileLoadHook 一致。 */
    public interface ClassFileLoadHook extends Callback {
        void classFileLoadHook(Pointer jvmtiEnv, Pointer jniEnv, Pointer classBeingRedefined,
                              Pointer loader, String name, Pointer protectionDomain,
                              int classDataLen, Pointer classData,
                              Pointer newClassDataLen, Pointer newClassData);
    }

    /** 字节码转换器：由各平台自己的实现提供，避免跨平台依赖。 */
    public interface ClassTransformer {
        /** 返回新的字节码；返回 null 表示不改��。 */
        byte[] transform(String className, byte[] classData);
    }

    private static volatile ClassTransformer transformer;

    public static void setTransformer(ClassTransformer transformer) {
        LoliJvmti.transformer = transformer;
    }

    /** 是否已成功安装 JVMTI 钩子。 */
    public static boolean isInstalled() {
        return ok;
    }

    /**
     * 安装 JVMTI ClassFileLoadHook。
     *
     * @return true 表示安装成功。
     */
    public static synchronized boolean install() {
        if (installed) return ok;
        installed = true;
        try {
            Function getVms = findGetCreatedJavaVMs();
            if (getVms == null) {
                fail("JNI_GetCreatedJavaVMs not found in process/libjvm/libart");
                return false;
            }
            PointerByReference vmRef = new PointerByReference();
            IntByReference count = new IntByReference();
            int rc = getVms.invokeInt(new Object[]{vmRef, 1, count});
            if (rc != 0 || count.getValue() < 1) {
                fail("JNI_GetCreatedJavaVMs rc=" + rc + " count=" + count.getValue());
                return false;
            }
            Pointer vm = vmRef.getValue();
            Pointer invokeTable = vm.getPointer(0);
            if (invokeTable == null) {
                fail("invoke table is null");
                return false;
            }

            // JNI GetEnv(vm, &env, JVMTI_VERSION_1_2)
            Function getEnv = Function.getFunction(invokeTable.getPointer((long) JNI_GET_ENV * Native.POINTER_SIZE));
            PointerByReference envRef = new PointerByReference();
            int envRc = getEnv.invokeInt(new Object[]{vm, envRef, Integer.valueOf(JVMTI_VERSION_1_2)});
            if (envRc != 0) {
                fail("JNI GetEnv rc=" + envRc);
                return false;
            }
            Pointer env = envRef.getValue();
            if (env == null) {
                fail("jvmti env is null");
                return false;
            }

            Pointer table = env.getPointer(0);
            if (table == null) {
                fail("jvmti function table is null");
                return false;
            }

            // 取得 JNIEnv：让 JNI 原生访问层立即可用（无需等类加载回调）。
            // JNI 的 GetEnv 在 JNIInvokeInterface_ 中同样是第 6 号（与 JVMTI 共用同一张表）。
            try {
                Function jniGetEnv = Function.getFunction(
                        invokeTable.getPointer((long) JNI_GET_ENV * Native.POINTER_SIZE));
                PointerByReference jniEnvRef = new PointerByReference();
                int jniRc = jniGetEnv.invokeInt(new Object[]{vm, jniEnvRef, Integer.valueOf(0x00010004)});
                if (jniRc == 0 && jniEnvRef.getValue() != null) {
                    LoliJniAccessor.bind(jniEnvRef.getValue());
                }
            } catch (Throwable ignored) {
            }

            // 能力检查：需要「生成全部类钩子事件」与「重转换类」。
            Function getPotential = Function.getFunction(table.getPointer((long) JVMTI_GET_POTENTIAL_CAPABILITIES * Native.POINTER_SIZE));
            Memory caps = new Memory(64);
            try {
                caps.clear();
                int capRc = getPotential.invokeInt(new Object[]{env, caps});
                if (capRc != 0) {
                    fail("GetPotentialCapabilities rc=" + capRc);
                    return false;
                }
                long available = caps.getLong(0);
                long want = CAP_CAN_GENERATE_ALL_CLASS_HOOK_EVENTS | CAP_CAN_RETRANSFORM_CLASSES;
                if ((available & want) != want) {
                    fail("capabilities missing: have=" + Long.toHexString(available)
                            + " want=" + Long.toHexString(want));
                    return false;
                }
                // 双通道：额外请求 RedefineClasses 能力（可用才请求）。
                long extra = 0;
                if ((available & CAP_CAN_REDEFINE_CLASSES) != 0) extra |= CAP_CAN_REDEFINE_CLASSES;
                if ((available & CAP_CAN_REDEFINE_ANY_CLASS) != 0) extra |= CAP_CAN_REDEFINE_ANY_CLASS;
                redefineSupported = (extra & CAP_CAN_REDEFINE_CLASSES) != 0;

                Function addCapabilities = Function.getFunction(table.getPointer((long) JVMTI_ADD_CAPABILITIES * Native.POINTER_SIZE));
                Memory add = new Memory(64);
                try {
                    add.clear();
                    add.setLong(0, want | extra);
                    int addRc = addCapabilities.invokeInt(new Object[]{env, add});
                    if (addRc != 0) {
                        fail("AddCapabilities rc=" + addRc);
                        return false;
                    }
                } finally {
                    add.close();
                }
            } finally {
                caps.close();
            }

            // 安装回调。
            Function setCallbacks = Function.getFunction(table.getPointer((long) JVMTI_SET_EVENT_CALLBACKS * Native.POINTER_SIZE));
            Memory callbacks = new Memory((long) CALLBACK_SLOT_COUNT * Native.POINTER_SIZE);
            ClassFileLoadHook hook = new ClassFileLoadHook() {
                public void classFileLoadHook(Pointer hookEnv, Pointer jniEnv, Pointer classBeingRedefined,
                                             Pointer loader, String name, Pointer protectionDomain,
                                             int classDataLen, Pointer classData,
                                             Pointer newClassDataLen, Pointer newClassData) {
                    onClassFileLoad(hookEnv, jniEnv, classBeingRedefined, loader, name, protectionDomain,
                            classDataLen, classData, newClassDataLen, newClassData);
                }
            };
            try {
                callbacks.clear();
                Pointer trampoline = com.sun.jna.CallbackReference.getFunctionPointer(hook);
                callbacks.setPointer((long) CALLBACK_CLASS_FILE_LOAD_HOOK * Native.POINTER_SIZE, trampoline);
                int cbRc = setCallbacks.invokeInt(new Object[]{env, callbacks});
                if (cbRc != 0) {
                    fail("SetEventCallbacks rc=" + cbRc);
                    return false;
                }

                // 打开事件。
                Function setMode = Function.getFunction(table.getPointer((long) JVMTI_SET_EVENT_NOTIFICATION_MODE * Native.POINTER_SIZE));
                int modeRc = setMode.invokeInt(new Object[]{env, Integer.valueOf(JVMTI_EVENT_MODE_ENABLE),
                        Integer.valueOf(JVMTI_EVENT_CLASS_FILE_LOAD_HOOK), Pointer.NULL});
                if (modeRc != 0) {
                    fail("SetEventNotificationMode rc=" + modeRc);
                    return false;
                }
            } finally {
                callbacks.close();
            }

            jvmtiEnv = env;
            ok = true;
            lastError = "";
            return true;
        } catch (Throwable t) {
            fail(t.getClass().getSimpleName() + ": " + t.getMessage());
            ok = false;
            return false;
        }
    }

    /**
     * 定位 {@code JNI_GetCreatedJavaVMs}。
     *
     * <p>不同运行时的 libjvm 位置不同，因此按可靠性依次尝试：</p>
     * <ol>
     *   <li>当前进程已加载的符号（Android 的 libart 与桌面 libjvm 都在进程内）；</li>
     *   <li>按常见名字加载共享库；</li>
     *   <li>扫描 {@code java.library.path} 与常见 JVM 安装目录。</li>
     * </ol>
     */
    private static Function findGetCreatedJavaVMs() {
        // ① 当前进程符号句柄：Android / 已加载 libjvm 的场景最可靠。
        try {
            NativeLibrary process = NativeLibrary.getProcess();
            Pointer fn = process.getFunction("JNI_GetCreatedJavaVMs");
            if (fn != null) return Function.getFunction(fn);
        } catch (Throwable ignored) {
        }
        // ② 按名字加载共享库。
        for (String name : new String[]{"jvm", "art", "dvm", "libjvm.so", "libart.so", "libdvm.so"}) {
            try {
                NativeLibrary lib = NativeLibrary.getInstance(name);
                Pointer fn = lib.getFunction("JNI_GetCreatedJavaVMs");
                if (fn != null) return Function.getFunction(fn);
            } catch (Throwable ignored) {
            }
        }
        // ③ 扫描目录。
        java.util.List<String> dirs = new java.util.ArrayList<String>();
        String path = System.getProperty("java.library.path", "");
        for (String part : path.split(java.io.File.pathSeparator)) {
            if (!part.isEmpty()) dirs.add(part);
        }
        String home = System.getProperty("java.home", "");
        if (!home.isEmpty()) {
            dirs.add(home + "/lib");
            dirs.add(home + "/lib/server");
            dirs.add(home + "/lib/aarch64");
            dirs.add(home + "/lib/arm");
        }
        for (String dir : dirs) {
            for (String file : new String[]{"libjvm.so", "libart.so", "libdvm.so", "jvm.dll"}) {
                try {
                    java.io.File f = new java.io.File(dir, file);
                    if (!f.isFile()) continue;
                    NativeLibrary lib = NativeLibrary.getInstance(f.getAbsolutePath());
                    Pointer fn = lib.getFunction("JNI_GetCreatedJavaVMs");
                    if (fn != null) return Function.getFunction(fn);
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    /** ClassFileLoadHook 的实际处理：按通用技术条件决定是否转换。 */
    private static void onClassFileLoad(Pointer hookEnv, Pointer jniEnv, Pointer classBeingRedefined,
                                        Pointer loader, String name, Pointer protectionDomain,
                                        int classDataLen, Pointer classData,
                                        Pointer newClassDataLen, Pointer newClassData) {
        try {
            ClassTransformer current = transformer;
            if (current == null) return;
            if (name == null || classData == null || classDataLen <= 0) return;
            if (name.startsWith("com/anotherstar/lolipickaxe/")) return;
            // 绑定 JNIEnv：让 JNI 原生访问层可用（跨桌面与移动端，无需改启动参数）。
            if (!LoliJniAccessor.bound()) {
                try {
                    LoliJniAccessor.bind(jniEnv);
                } catch (Throwable ignored) {
                }
            }
            // 已经是原始字节码时不必重复转换。
            String probe = new String(classData.getByteArray(0, classDataLen), java.nio.charset.StandardCharsets.ISO_8859_1);
            if (probe.contains("finalizeHealth")) return;
            byte[] original = classData.getByteArray(0, classDataLen);
            byte[] patched = current.transform(name, original);
            if (patched == null || patched.length == 0) return;
            // 用 JVMTI Allocate 分配新字节码并回填。
            Function allocate = jvmtiFunction(JVMTI_ALLOCATE);
            if (allocate == null) return;
            Pointer buffer = allocate.invokePointer(new Object[]{jvmtiEnv, Integer.valueOf(patched.length)});
            if (buffer == null) return;
            buffer.write(0, patched, 0, patched.length);
            if (newClassDataLen != null) newClassDataLen.setInt(0, patched.length);
            if (newClassData != null) newClassData.setPointer(0, buffer);
        } catch (Throwable ignored) {
        }
    }

    /** 从 JVMTI 环境取函数。 */
    private static Function jvmtiFunction(int index) {
        try {
            Pointer env = jvmtiEnv;
            if (env == null) return null;
            Pointer table = env.getPointer(0);
            if (table == null) return null;
            return Function.getFunction(table.getPointer((long) index * Native.POINTER_SIZE));
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 让 JVMTI 重新转换指定类（若该 JVM 支持）。
     *
     * <p><b>实现要点</b>：不能把 Java {@code Class} 对象直接当 jclass 传给 JVMTI
     * （JNA 无法把 Java 对象转换成合法 JNI 句柄）。因此先调用
     * {@code GetLoadedClasses} 取得虚拟机自己给出的 jclass 句柄，
     * 再用 {@code GetClassSignature} 把句柄映射到类名，最后用匹配到的句柄
     * 调用 {@code RetransformClasses}。</p>
     */
    public static boolean retransform(Class<?>... classes) {
        if (classes == null || classes.length == 0) return false;
        try {
            Pointer env = jvmtiEnv;
            if (env == null) return false;
            Function retransform = jvmtiFunction(JVMTI_RETRANSFORM_CLASSES);
            Function getLoaded = jvmtiFunction(JVMTI_GET_LOADED_CLASSES);
            Function getSignature = jvmtiFunction(JVMTI_GET_CLASS_SIGNATURE);
            Function deallocate = jvmtiFunction(JVMTI_DEALLOCATE);
            if (retransform == null || getLoaded == null || getSignature == null) return false;

            // 目标类名（内部名形式，例如 net/minecraft/world/entity/Entity）
            java.util.Set<String> wanted = new java.util.HashSet<String>();
            for (Class<?> c : classes) {
                if (c != null) wanted.add(c.getName().replace('.', '/'));
            }
            if (wanted.isEmpty()) return false;

            Memory count = new Memory(4);
            PointerByReference listRef = new PointerByReference();
            int rc = getLoaded.invokeInt(new Object[]{env, count, listRef});
            if (rc != 0) return false;
            int n = count.getInt(0);
            Pointer list = listRef.getValue();
            if (list == null || n <= 0) return false;

            java.util.List<Pointer> matched = new java.util.ArrayList<Pointer>();
            for (int i = 0; i < n; i++) {
                Pointer jclass = list.getPointer((long) i * Native.POINTER_SIZE);
                if (jclass == null) continue;
                PointerByReference sigRef = new PointerByReference();
                PointerByReference genRef = new PointerByReference();
                int sigRc = getSignature.invokeInt(new Object[]{env, jclass, sigRef, genRef});
                if (sigRc != 0) continue;
                Pointer sigPtr = sigRef.getValue();
                if (sigPtr == null) continue;
                try {
                    String sig = sigPtr.getString(0);
                    if (sig != null && sig.startsWith("L") && sig.endsWith(";")) {
                        String internal = sig.substring(1, sig.length() - 1);
                        if (wanted.contains(internal)) matched.add(jclass);
                    }
                } finally {
                    if (deallocate != null) {
                        try { deallocate.invokeInt(new Object[]{env, sigPtr}); } catch (Throwable ignored) {}
                    }
                }
            }
            // 释放 GetLoadedClasses 分配的数组
            if (deallocate != null && list != null) {
                try { deallocate.invokeInt(new Object[]{env, list}); } catch (Throwable ignored) {}
            }
            if (matched.isEmpty()) return false;

            Memory array = new Memory((long) matched.size() * Native.POINTER_SIZE);
            try {
                for (int i = 0; i < matched.size(); i++) {
                    array.setPointer((long) i * Native.POINTER_SIZE, matched.get(i));
                }
                int rrc = retransform.invokeInt(new Object[]{
                        env, Integer.valueOf(matched.size()), array});
                return rrc == 0;
            } finally {
                array.close();
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 是否支持 JVMTI RedefineClasses 通道。 */
    public static boolean redefineSupported() {
        return redefineSupported;
    }

    /** JVMTI 双通道之 RedefineClasses：按完整类字节码重定义已加载类。 */
    public static boolean redefine(Class<?> target, byte[] bytes) {
        if (target == null || bytes == null || bytes.length == 0) return false;
        return redefine(target.getName().replace('.', '/'), bytes);
    }

    /** 按内部类名重定义。 */
    public static boolean redefine(String internalName, byte[] bytes) {
        if (internalName == null || bytes == null || bytes.length == 0) return false;
        try {
            Pointer env = jvmtiEnv;
            if (env == null || !redefineSupported) return false;
            Function redefine = jvmtiFunction(JVMTI_REDEFINE_CLASSES);
            if (redefine == null) return false;
            Pointer jclass = findJClass(internalName);
            if (jclass == null) return false;
            Memory classBytes = new Memory(bytes.length);
            Memory defs = new Memory(3L * Native.POINTER_SIZE);
            try {
                classBytes.write(0, bytes, 0, bytes.length);
                defs.setPointer(0, jclass);
                defs.setInt(Native.POINTER_SIZE, bytes.length);
                defs.setPointer(2L * Native.POINTER_SIZE, classBytes);
                int rc = redefine.invokeInt(new Object[]{env, 1, defs});
                return rc == 0;
            } finally {
                classBytes.close();
                defs.close();
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 通过 GetLoadedClasses + GetClassSignature 找到内部名对应的 jclass 句柄。 */
    private static Pointer findJClass(String internalName) {
        try {
            Pointer env = jvmtiEnv;
            if (env == null) return null;
            Function getLoaded = jvmtiFunction(JVMTI_GET_LOADED_CLASSES);
            Function getSignature = jvmtiFunction(JVMTI_GET_CLASS_SIGNATURE);
            Function deallocate = jvmtiFunction(JVMTI_DEALLOCATE);
            if (getLoaded == null || getSignature == null) return null;
            Memory count = new Memory(4);
            PointerByReference listRef = new PointerByReference();
            int rc = getLoaded.invokeInt(new Object[]{env, count, listRef});
            if (rc != 0) return null;
            int n = count.getInt(0);
            Pointer list = listRef.getValue();
            if (list == null || n <= 0) return null;
            Pointer found = null;
            try {
                for (int i = 0; i < n; i++) {
                    Pointer jclass = list.getPointer((long) i * Native.POINTER_SIZE);
                    if (jclass == null) continue;
                    PointerByReference sigRef = new PointerByReference();
                    PointerByReference genRef = new PointerByReference();
                    int sigRc = getSignature.invokeInt(new Object[]{env, jclass, sigRef, genRef});
                    if (sigRc != 0) continue;
                    Pointer sigPtr = sigRef.getValue();
                    if (sigPtr == null) continue;
                    try {
                        String sig = sigPtr.getString(0);
                        if (sig != null && sig.startsWith("L") && sig.endsWith(";")) {
                            String internal = sig.substring(1, sig.length() - 1);
                            if (internal.equals(internalName)) {
                                found = jclass;
                                break;
                            }
                        }
                    } finally {
                        if (deallocate != null) {
                            try { deallocate.invokeInt(new Object[]{env, sigPtr}); } catch (Throwable ignored) {}
                        }
                    }
                }
            } finally {
                if (deallocate != null && list != null) {
                    try { deallocate.invokeInt(new Object[]{env, list}); } catch (Throwable ignored) {}
                }
            }
            return found;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
