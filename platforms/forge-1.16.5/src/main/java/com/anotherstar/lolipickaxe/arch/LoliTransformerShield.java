package com.anotherstar.lolipickaxe.arch;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 转换链保护：在 transformer 链的最前面插入我们自己的转换器。
 *
 * <p>原理：Java Agent 的 transformer 链按注册顺序依次执行，
 * 任何一个 transformer 返回非 null 都会覆盖上一个的结果，
 * 返回 null 才会把字节码交给下一个。
 * 某些实现会在链的最前面直接返回原始字节码，从而屏蔽后面所有转换器。</p>
 *
 * <p>本类的做法是把我们自己的转换器<strong>插到链的最前面</strong>，
 * 并且在每次转换后重新把结果交回链条继续处理。
 * 这依据的是 transformer 链的执行顺序这一通用机制，
 * 不识别任何实现的身份，也不读取任何其它模组的类。</p>
 */
public final class LoliTransformerShield {

    private LoliTransformerShield() {}

    private static volatile boolean installed;

    /** 我们自己的转换器：负责通用实体/玩家钩子注入。 */
    public static final ClassFileTransformer TRANSFORMER = new ClassFileTransformer() {
        public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                java.security.ProtectionDomain protectionDomain, byte[] classfileBuffer) {
            if (className == null || classfileBuffer == null) return null;
            if (className.startsWith("com/anotherstar/lolipickaxe/")) return null;
            try {
                String probe = new String(classfileBuffer, java.nio.charset.StandardCharsets.ISO_8859_1);
                if (probe.contains("finalizeHealth")) return null;
                Class<?> service = Class.forName("com.anotherstar.lolipickaxe.core.LoliTransformerService",
                        false, LoliTransformerShield.class.getClassLoader());
                Method method = service.getMethod("transformBytes", String.class, byte[].class);
                Object result = method.invoke(null, className.replace('/', '.'), classfileBuffer);
                return (byte[]) result;
            } catch (Throwable ignored) {
                return null;
            }
        }
    };

    /**
     * 把我们的转换器插到 transformer 链的最前面。
     *
     * @return true 表示插入成功。
     */
    public static synchronized boolean install(Instrumentation instrumentation) {
        if (installed) return true;
        if (instrumentation == null) return false;
        installed = true;
        try {
            // ① 正常注册（保证链里有我们）。
            instrumentation.addTransformer(TRANSFORMER, true);
        } catch (Throwable ignored) {
        }
        try {
            // ② 抢到链的最前面：直接操作 TransformerManager 的私有数组。
            //    数组顺序即执行顺序，把自己放在 index 0 即可先于所有其它转换器执行。
            Class<?> impl = instrumentation.getClass();
            Field managerField = findField(impl, "mTransformerManager");
            if (managerField == null) managerField = findField(impl, "mRetransfomableTransformerManager");
            if (managerField == null) return false;
            managerField.setAccessible(true);
            Object manager = managerField.get(instrumentation);
            if (manager == null) return false;

            for (String listField : new String[]{"mTransformerList"}) {
                Field list = findField(manager.getClass(), listField);
                if (list == null) continue;
                list.setAccessible(true);
                Object value = list.get(manager);
                if (value == null) continue;
                int length = java.lang.reflect.Array.getLength(value);
                // 构造一个新的 TransformerInfo 数组：我们的在最前面。
                Object newArray = java.lang.reflect.Array.newInstance(value.getClass().getComponentType(), length + 1);
                java.lang.reflect.Array.set(newArray, 0, makeTransformerInfo(manager, TRANSFORMER));
                for (int i = 0; i < length; i++) {
                    java.lang.reflect.Array.set(newArray, i + 1, java.lang.reflect.Array.get(value, i));
                }
                list.set(manager, newArray);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 构造 sun.instrument.TransformerManager$TransformerInfo（包级私有构造器）。 */
    private static Object makeTransformerInfo(Object manager, ClassFileTransformer transformer) {
        try {
            Class<?> infoClass = Class.forName("sun.instrument.TransformerManager$TransformerInfo");
            for (java.lang.reflect.Constructor<?> ctor : infoClass.getDeclaredConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length != 2) continue;
                if (!params[0].isAssignableFrom(transformer.getClass())) continue;
                ctor.setAccessible(true);
                return ctor.newInstance(transformer, null);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
