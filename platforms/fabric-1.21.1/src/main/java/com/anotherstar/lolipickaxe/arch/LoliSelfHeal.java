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

    public static boolean retransform() {
        Instrumentation instrumentation = LoliDynamicAgent.instrumentation();
        if (instrumentation == null || !instrumentation.isRetransformClassesSupported()) return false;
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
                    "net.minecraft.world.level.entity.EntityLookup", "net.minecraft.world.level.entity.EntitySection"}) {
                try {
                    Class<?> type = Class.forName(name);
                    if (type != null) classes.add(type);
                } catch (Throwable ignored) {
                }
            }
            if (classes.isEmpty()) return false;
            instrumentation.retransformClasses(classes.toArray(new Class<?>[0]));
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            instrumentation.removeTransformer(transformer);
        }
    }
}
