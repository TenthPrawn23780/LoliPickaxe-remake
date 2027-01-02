package com.anotherstar.lolipickaxe.combat;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;

/**
 * 字节码完整性自检与重注入：周期性检查关键头层钩子是否仍在，
 * 一旦被外部还原/清空，立即重新注入（不按任何模组名判定）。
 */
public final class LoliBytecodeWatchdog {

    private LoliBytecodeWatchdog() {}

    private static final long CHECK_INTERVAL_MS = 3000L;
    private static volatile long lastCheck;
    private static volatile int reassertCount;
    private static volatile boolean transformerInstalled;

    private static final String[] TARGETS = new String[]{
            "net.minecraft.world.entity.LivingEntity",
            "net.minecraft.entity.LivingEntity",
            "net.minecraft.server.level.ServerLevel",
            "net.minecraft.server.world.ServerWorld",
            "net.minecraft.world.entity.player.Player",
            "net.minecraft.entity.player.PlayerEntity"
    };

    /** 由 ServerLevel.tick 头层守卫每 tick 调用，无事件依赖。 */
    public static void tick() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < CHECK_INTERVAL_MS) return;
        lastCheck = now;
        try {
            Instrumentation inst = com.anotherstar.lolipickaxe.arch.LoliDynamicAgent.instrumentation();
            if (inst == null || !inst.isRetransformClassesSupported()) return;
            install(inst);
            List<Class<?>> missing = new ArrayList<Class<?>>();
            for (String name : TARGETS) {
                Class<?> type = null;
                try { type = Class.forName(name); } catch (Throwable ignored) { continue; }
                if (type == null || !inst.isModifiableClass(type)) continue;
                if (!hasHook(type)) missing.add(type);
            }
            if (missing.isEmpty()) return;
            reassertCount++;
            LoliLog.info("bytecodeReassert", "missing=" + missing.size() + " count=" + reassertCount);
            for (Class<?> c : missing) {
                try { inst.retransformClasses(c); } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            LoliLog.log("bytecodeWatchdogErr", String.valueOf(t));
        }
    }

    private static boolean hasHook(Class<?> type) {
        try {
            Method m = type.getDeclaredMethod("getHealth");
            byte[] bytes = readBytes(type);
            if (bytes != null && new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1)
                    .contains("LoliTransformHooks")) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static byte[] readBytes(Class<?> type) {
        try {
            java.io.InputStream in = type.getClassLoader()
                    .getResourceAsStream(type.getName().replace('.', '/') + ".class");
            if (in == null) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return out.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static synchronized void install(Instrumentation inst) {
        if (transformerInstalled) return;
        transformerInstalled = true;
        try {
            inst.addTransformer(new ClassFileTransformer() {
                public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                        ProtectionDomain domain, byte[] bytes) {
                    if (className == null || bytes == null) return null;
                    if (className.startsWith("com/anotherstar/lolipickaxe/")) return null;
                    try {
                        String probe = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
                        if (probe.contains("LoliTransformHooks")) return null;
                        Class<?> service = Class.forName("com.anotherstar.lolipickaxe.core.LoliTransformerService",
                                false, LoliBytecodeWatchdog.class.getClassLoader());
                        Method method = service.getMethod("transformBytes", String.class, byte[].class);
                        return (byte[]) method.invoke(null, className.replace('/', '.'), bytes);
                    } catch (Throwable ignored) {
                        return null;
                    }
                }
            }, true);
        } catch (Throwable ignored) {
        }
    }
}
