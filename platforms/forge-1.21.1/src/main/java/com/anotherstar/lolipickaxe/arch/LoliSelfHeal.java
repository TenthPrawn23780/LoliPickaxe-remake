package com.anotherstar.lolipickaxe.arch;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;

/** 自愈：动态 attach 后重新检查并补注入自身 Hook；不依赖启动参数，失败回退。 */
public final class LoliSelfHeal {
    private LoliSelfHeal() {}


    private static volatile boolean universalInstalled;
    private static volatile java.lang.reflect.Method universalPatch;

    private static void installUniversal(Instrumentation instrumentation) {
        if (universalInstalled) return;
        universalInstalled = true;
        try {
            instrumentation.addTransformer(new ClassFileTransformer() {
                public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                        ProtectionDomain protectionDomain, byte[] classfileBuffer) {
                    if (className == null || classfileBuffer == null) return null;
                    if (className.startsWith("com/anotherstar/lolipickaxe/")) return null;
                    try {
                        if (new String(classfileBuffer, java.nio.charset.StandardCharsets.ISO_8859_1)
                                .contains("finalizeHealth")) return null;
                        java.lang.reflect.Method method = universalPatch;
                        if (method == null) {
                            Class<?> patcher = Class.forName("com.anotherstar.lolipickaxe.core.LoliUniversalPatcher",
                                    false, LoliSelfHeal.class.getClassLoader());
                            method = patcher.getMethod("patch", byte[].class);
                            method.setAccessible(true);
                            universalPatch = method;
                        }
                        Object result = method.invoke(null, (Object) classfileBuffer);
                        return (byte[]) result;
                    } catch (Throwable ignored) {
                        return null;
                    }
                }
            }, true);
        } catch (Throwable ignored) {
        }
    }

    /** 把所有已加载的 LivingEntity/Player 子类一起重转换，覆盖运行期定义的隐藏类。 */
    private static void retransformSubclasses(Instrumentation instrumentation) {
        try {
            java.util.List<Class<?>> targets = new ArrayList<Class<?>>();
            for (Class<?> type : instrumentation.getAllLoadedClasses()) {
                if (type == null) continue;
                if (type.isInterface() || type.isPrimitive() || type.isArray()) continue;
                Class<?> superClass = type.getSuperclass();
                boolean derived = false;
                for (Class<?> c = superClass; c != null && c != Object.class; c = c.getSuperclass()) {
                    String n = c.getName();
                    if ("net.minecraft.world.entity.LivingEntity".equals(n)
                            || "net.minecraft.entity.LivingEntity".equals(n)
                            || "net.minecraft.world.entity.player.Player".equals(n)
                            || "net.minecraft.entity.player.PlayerEntity".equals(n)) { derived = true; break; }
                }
                if (!derived) continue;
                if (!instrumentation.isModifiableClass(type)) continue;
                targets.add(type);
                if (targets.size() >= 512) break;
            }
            if (targets.isEmpty()) return;
            instrumentation.retransformClasses(targets.toArray(new Class<?>[0]));
        } catch (Throwable ignored) {
        }
    }

    /**
     * 按通用技术条件转换字节码：只处理实体/玩家相关的类，不识别任何模组身份。
     *
     * <p>返回 null 表示不需要转换。</p>
     */
    public static byte[] transformBytes(String className, byte[] bytes) {
        if (className == null || bytes == null) return null;
        try {
            String probe = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
            if (probe.contains("finalizeHealth")) return null;
            Class<?> service = Class.forName("com.anotherstar.lolipickaxe.core.LoliTransformerService",
                    false, LoliSelfHeal.class.getClassLoader());
            Method method = service.getMethod("transformBytes", String.class, byte[].class);
            Object result = method.invoke(null, className.replace('/', '.'), bytes);
            return (byte[]) result;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean retransform() {
        Instrumentation instrumentation = LoliDynamicAgent.instrumentation();
        if (instrumentation == null) return false;
        // 转换链保护：把自己的转换器插到链的最前面。
        LoliTransformerShield.install(instrumentation);
        if (!instrumentation.isRetransformClassesSupported()) return false;
        installUniversal(instrumentation);
        ClassFileTransformer transformer = new ClassFileTransformer() {
            public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                    ProtectionDomain protectionDomain, byte[] classfileBuffer) {
                if (className == null || classfileBuffer == null) return null;
                try {
                    if (new String(classfileBuffer, java.nio.charset.StandardCharsets.ISO_8859_1)
                            .contains("LoliTransformHooks")) return null;
                    Class<?> service = Class.forName("com.anotherstar.lolipickaxe.core.LoliTransformerService",
                            false, LoliSelfHeal.class.getClassLoader());
                    Method method = service.getMethod("transformBytes", String.class, byte[].class);
                    Object result = method.invoke(null, className.replace('/', '.'), classfileBuffer);
                    return (byte[]) result;
                } catch (Throwable ignored) {
                    return null;
                }
            }
        };
        instrumentation.addTransformer(transformer, true);
        try {
            List<Class<?>> classes = new ArrayList<Class<?>>();
            for (String name : new String[]{
                    "net.minecraft.world.entity.Entity", "net.minecraft.entity.Entity",
                    "net.minecraft.world.entity.LivingEntity", "net.minecraft.entity.LivingEntity",
                    "net.minecraft.world.entity.player.Player", "net.minecraft.entity.player.PlayerEntity",
                    "net.minecraft.server.level.ServerPlayer", "net.minecraft.entity.player.ServerPlayerEntity",
                    "net.minecraft.client.player.LocalPlayer", "net.minecraft.client.entity.player.ClientPlayerEntity",
                    "net.minecraft.world.level.entity.EntityLookup", "net.minecraft.world.level.entity.EntitySection",
                    "java.lang.System", "java.lang.Runtime", "java.lang.ClassLoader",
                    "com.sun.tools.attach.VirtualMachine",
                    "net.minecraft.client.renderer.entity.EntityRenderDispatcher",
                    "net.minecraft.client.renderer.entity.EntityRendererManager",
                    "net.minecraft.client.renderer.entity.EntityRenderer"}) {
                try {
                    Class<?> type = Class.forName(name);
                    if (type != null && instrumentation.isModifiableClass(type)) classes.add(type);
                } catch (Throwable ignored) {
                }
            }
            if (classes.isEmpty()) return false;
            // 逐个重转换：某个类不可改不影响其它类
            for (Class<?> c : classes) {
                try { instrumentation.retransformClasses(c); } catch (Throwable ignored) {}
            }
            retransformSubclasses(instrumentation);
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            instrumentation.removeTransformer(transformer);
        }
    }
}
