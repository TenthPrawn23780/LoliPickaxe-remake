package com.anotherstar.lolipickaxe.arch;

import java.lang.instrument.ClassDefinition;
import java.lang.instrument.Instrumentation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Native 层桥接：把 JVMTI/JNI 能力收敛成窄命令，不向游戏代码泄漏任何原生指针或内部状态。
 *
 * <p><b>定位</b>：Native 层只是<strong>小型、受约束的执行后端</strong>，
 * 不是业务规则的第二份实现。秒杀策略、防御分类和物品规则都在 Java 层，
 * 这里只提供「Java 层安全完成不了」的底层动作。</p>
 *
 * <p><b>命令契约</b>：</p>
 * <table border="1">
 *   <tr><th>命令</th><th>参数</th><th>返回</th></tr>
 *   <tr><td>{@code ping}</td><td>无</td><td>版本/可用状态字符串</td></tr>
 *   <tr><td>{@code init}</td><td>无</td><td>boolean</td></tr>
 *   <tr><td>{@code retransformClasses}</td><td>{@code Class<?>[]}</td><td>成功数量</td></tr>
 *   <tr><td>{@code redefineClassesBatch}</td><td>{@code Class<?>[]} + 同长度 {@code byte[][]}</td><td>boolean</td></tr>
 *   <tr><td>{@code restore}</td><td>类名前缀</td><td>成功数量</td></tr>
 * </table>
 *
 * <p><b>并发</b>：同一时刻只允许一个请求在飞行；用锁 + 请求序列号保证并发不会互相覆盖。
 * 超时后清理槽位并恢复中断状态，同时输出命令名与异常上下文。</p>
 *
 * <p><b>线程约束</b>：所有命令都不允许在类加载回调里调用（避免递归重定义）；
 * 需要重定义时由调用方提交到单工作线程队列。</p>
 */
public final class LoliNativeBridge {

    private LoliNativeBridge() {}

    /** 单请求在飞的锁。 */
    private static final ReentrantLock LOCK = new ReentrantLock();
    /** 单次命令超时（毫秒）。 */
    private static final long TIMEOUT_MS = 5000L;
    /** 请求序列号：用于识别并发覆盖。 */
    private static final AtomicLong SEQUENCE = new AtomicLong();
    /** 是否已完成初始化。 */
    private static volatile boolean initialized;
    /** 最近一次错误（命令名 + 上下文）。 */
    private static volatile String lastError = "";

    public static String lastError() {
        return lastError;
    }

    /**
     * {@code ping}：版本与可用状态。
     *
     * <p>无参数、无副作用、永远可调用。</p>
     */
    public static String ping() {
        boolean jvmti = LoliJvmti.isInstalled();
        boolean agent = LoliDynamicAgent.isAttached();
        boolean jni = LoliJniAccessor.isAvailable();
        return "lolipickaxe-native jvmti=" + jvmti + " agent=" + agent + " jni=" + jni
                + " java=" + System.getProperty("java.version", "?");
    }

    /**
     * {@code init}：初始化 Native 层。幂等。
     *
     * @return true 表示至少有一条底层通道可用。
     */
    public static synchronized boolean init() {
        if (initialized) return true;
        // 依次尝试 JVMTI、动态 Agent；任一成功即视为可用。
        boolean ok = false;
        try {
            ok |= LoliJvmti.install();
        } catch (Throwable t) {
            record("init.jvmti", t);
        }
        try {
            ok |= LoliDynamicAgent.attach();
        } catch (Throwable t) {
            record("init.agent", t);
        }
        initialized = true;
        return ok;
    }

    /**
     * {@code retransformClasses}：对已加载的目标类请求重转换。
     *
     * @param classes 目标类数组；null 或空数组直接返回 0。
     * @return 成功数量。
     */
    public static int retransformClasses(Class<?>[] classes) {
        if (classes == null || classes.length == 0) return 0;
        long seq = SEQUENCE.incrementAndGet();
        if (!acquire("retransformClasses#" + seq)) return 0;
        try {
            Instrumentation instrumentation = LoliDynamicAgent.instrumentation();
            if (instrumentation != null && instrumentation.isRetransformClassesSupported()) {
                return retransformViaInstrumentation(instrumentation, classes, seq);
            }
            // 回退到 JVMTI 通道。
            if (LoliJvmti.isInstalled() && LoliJvmti.retransform(classes)) return classes.length;
            return 0;
        } catch (Throwable t) {
            record("retransformClasses#" + seq, t);
            return 0;
        } finally {
            LOCK.unlock();
        }
    }

    private static int retransformViaInstrumentation(Instrumentation instrumentation,
                                                     Class<?>[] classes, long seq) {
        int ok = 0;
        // 批量执行，每批最多 32 个类，降低 VM operation/safepoint 次数。
        final int batch = 32;
        for (int start = 0; start < classes.length; start += batch) {
            int end = Math.min(classes.length, start + batch);
            List<Class<?>> list = new ArrayList<Class<?>>();
            for (int i = start; i < end; i++) {
                Class<?> c = classes[i];
                if (c == null) continue;
                if (!instrumentation.isModifiableClass(c)) continue;
                list.add(c);
            }
            if (list.isEmpty()) continue;
            try {
                instrumentation.retransformClasses(list.toArray(new Class<?>[0]));
                ok += list.size();
            } catch (Throwable t) {
                record("retransformClasses#" + seq + ".batch", t);
                // 单批失败时降级为逐个处理。
                for (Class<?> c : list) {
                    try {
                        instrumentation.retransformClasses(c);
                        ok++;
                    } catch (Throwable t2) {
                        record("retransformClasses#" + seq + "." + c.getName(), t2);
                    }
                }
            }
        }
        return ok;
    }

    /**
     * {@code redefineClassesBatch}：批量重定义类。
     *
     * @param classes  类数组
     * @param bytecodes 同长度字节码数组
     * @return true 表示全部成功。
     */
    public static boolean redefineClassesBatch(Class<?>[] classes, byte[][] bytecodes) {
        if (classes == null || bytecodes == null) return false;
        if (classes.length == 0 || classes.length != bytecodes.length) return false;
        long seq = SEQUENCE.incrementAndGet();
        if (!acquire("redefineClassesBatch#" + seq)) return false;
        try {
            // 通道①：Instrumentation.redefineClasses
            Instrumentation instrumentation = LoliDynamicAgent.instrumentation();
            if (instrumentation != null && instrumentation.isRedefineClassesSupported()) {
                final int batch = 32;
                boolean ok = true;
                for (int start = 0; start < classes.length; start += batch) {
                    int end = Math.min(classes.length, start + batch);
                    List<ClassDefinition> defs = new ArrayList<ClassDefinition>();
                    for (int i = start; i < end; i++) {
                        if (classes[i] == null || bytecodes[i] == null) continue;
                        defs.add(new ClassDefinition(classes[i], bytecodes[i]));
                    }
                    if (defs.isEmpty()) continue;
                    try {
                        instrumentation.redefineClasses(defs.toArray(new ClassDefinition[0]));
                    } catch (Throwable t) {
                        record("redefineClassesBatch#" + seq + ".batch", t);
                        ok = false;
                        break;
                    }
                }
                if (ok) return true;
            }
            // 通道②：JVMTI RedefineClasses（双通道之一）
            if (LoliJvmti.isInstalled() && LoliJvmti.redefineSupported()) {
                boolean ok = true;
                for (int i = 0; i < classes.length; i++) {
                    if (classes[i] == null || bytecodes[i] == null) { ok = false; continue; }
                    if (!LoliJvmti.redefine(classes[i], bytecodes[i])) {
                        // 回退到 JVMTI Retransform 通道
                        if (!LoliJvmti.retransform(classes[i])) ok = false;
                    }
                }
                if (ok) return true;
            }
            lastError = "redefineClassesBatch#" + seq + ": redefine not supported";
            return false;
        } catch (Throwable t) {
            record("redefineClassesBatch#" + seq, t);
            return false;
        } finally {
            LOCK.unlock();
        }
    }

    /** 单类重定义：走 Instrumentation / JVMTI 双通道。 */
    public static boolean redefineClass(Class<?> type, byte[] bytes) {
        if (type == null || bytes == null) return false;
        return redefineClassesBatch(new Class<?>[]{type}, new byte[][]{bytes});
    }

    /**
     * {@code restore}：恢复指定前缀的类到原始字节码。
     *
     * @param prefix 类名前缀（例如 {@code net.minecraft.world.entity.}）
     * @return 成功数量。
     */
    public static int restore(String prefix) {
        if (prefix == null || prefix.isEmpty()) return 0;
        long seq = SEQUENCE.incrementAndGet();
        if (!acquire("restore#" + seq)) return 0;
        try {
            Instrumentation instrumentation = LoliDynamicAgent.instrumentation();
            if (instrumentation == null) {
                lastError = "restore#" + seq + ": no instrumentation";
                return 0;
            }
            List<Class<?>> targets = new ArrayList<Class<?>>();
            for (Class<?> c : instrumentation.getAllLoadedClasses()) {
                if (c == null) continue;
                if (!c.getName().startsWith(prefix)) continue;
                if (!instrumentation.isModifiableClass(c)) continue;
                targets.add(c);
            }
            if (targets.isEmpty()) return 0;
            int ok = 0;
            for (int start = 0; start < targets.size(); start += 32) {
                int end = Math.min(targets.size(), start + 32);
                List<Class<?>> batch = new ArrayList<Class<?>>(targets.subList(start, end));
                try {
                    instrumentation.retransformClasses(batch.toArray(new Class<?>[0]));
                    ok += batch.size();
                } catch (Throwable t) {
                    record("restore#" + seq + ".batch", t);
                }
            }
            return ok;
        } catch (Throwable t) {
            record("restore#" + seq, t);
            return 0;
        } finally {
            LOCK.unlock();
        }
    }


    /* ---------------- 重转换工作线程（规范：单工作线程 + 阻塞队列 + 去重 + 批量） ---------------- */

    /** 待重转换的类名集合（去重）。 */
    private static final java.util.Set<String> PENDING_NAMES =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    /** 单工作线程 + 阻塞队列。 */
    private static final java.util.concurrent.BlockingQueue<Class<?>> QUEUE =
            new java.util.concurrent.LinkedBlockingQueue<Class<?>>();
    private static volatile Thread worker;

    /**
     * 提交一个重转换请求：去重后入队，由单工作线程批量执行。
     *
     * <p>不在类加载回调里直接重转换，避免递归重定义与死锁。</p>
     */
    public static void requestRetransform(Class<?> type) {
        if (type == null) return;
        if (!PENDING_NAMES.add(type.getName())) return;
        QUEUE.offer(type);
        ensureWorker();
    }

    private static synchronized void ensureWorker() {
        if (worker != null && worker.isAlive()) return;
        Thread t = new Thread(new Runnable() {
            public void run() {
                while (true) {
                    try {
                        java.util.List<Class<?>> batch = new java.util.ArrayList<Class<?>>();
                        Class<?> first = QUEUE.poll(500, java.util.concurrent.TimeUnit.MILLISECONDS);
                        if (first == null) {
                            if (Thread.currentThread().isInterrupted()) return;
                            continue;
                        }
                        batch.add(first);
                        QUEUE.drainTo(batch, 31);
                        for (Class<?> c : batch) PENDING_NAMES.remove(c.getName());
                        retransformClasses(batch.toArray(new Class<?>[0]));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    } catch (Throwable t) {
                        record("retransformWorker", t);
                    }
                }
            }
        }, "lolipickaxe-native-retransform");
        t.setDaemon(true);
        worker = t;
        t.start();
    }

    /** 是否已初始化。 */
    public static boolean isInitialized() {
        return initialized;
    }

    /* ---------------- 并发与错误处理 ---------------- */

    /**
     * 获取单请求在飞锁。
     *
     * <p>超时后清理并恢复中断状态，同时输出命令名与异常上下文。</p>
     */
    private static boolean acquire(String command) {
        try {
            if (LOCK.tryLock(TIMEOUT_MS, TimeUnit.MILLISECONDS)) return true;
            lastError = command + ": busy (timeout " + TIMEOUT_MS + "ms)";
            return false;
        } catch (InterruptedException e) {
            // 恢复中断状态。
            Thread.currentThread().interrupt();
            lastError = command + ": interrupted";
            return false;
        }
    }

    /** 记录错误（命令名 + 异常上下文）。 */
    private static void record(String command, Throwable t) {
        String message = command + ": " + t.getClass().getName() + ": " + t.getMessage();
        lastError = message;
        try {
            System.err.println("[LoliPickaxe] native command failed: " + message);
        } catch (Throwable ignored) {
        }
    }
}
