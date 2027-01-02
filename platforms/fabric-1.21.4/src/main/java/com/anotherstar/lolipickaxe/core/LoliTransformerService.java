package com.anotherstar.lolipickaxe.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

/** 字节码转换工具：供自愈与 JVMTI 钩子共用。 */
public final class LoliTransformerService {

    private LoliTransformerService() {}

    public static final java.util.concurrent.atomic.AtomicLong TRANSFORMED_COUNT =
            new java.util.concurrent.atomic.AtomicLong();

    private static final java.util.Set<String> TRANSFORMED_NAMES =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 转换字节码；返回 null 表示不需要转换。 */
    public static byte[] transformBytes(String className, byte[] bytes) {
        if (className == null || bytes == null) return null;
        try {
            // 字节码自保护：本模组关键类被外部改动时恢复原始字节。
            byte[] guarded = com.anotherstar.lolipickaxe.combat.LoliSelfProtect.guard(
                    className == null ? null : className.replace('.', '/'), bytes);
            if (guarded != null) return guarded;
            // 运行时类替换：注册的替换字节码优先
            byte[] replaced = com.anotherstar.lolipickaxe.core.LoliMethodPatcher.apply(
                    className == null ? null : className.replace('.', '/'), bytes);
            if (replaced != null) return replaced;
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            if (!LoliUniversalPatcher.patch(node)) return null;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            TRANSFORMED_COUNT.incrementAndGet();
            try {
                if (TRANSFORMED_NAMES.add(className)) {
                    com.anotherstar.lolipickaxe.combat.LoliLog.info("transform", "class=" + className);
                }
            } catch (Throwable ignored) {
            }
            return writer.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
