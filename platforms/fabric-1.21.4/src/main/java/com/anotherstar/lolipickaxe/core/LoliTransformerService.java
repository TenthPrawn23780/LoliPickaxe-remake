package com.anotherstar.lolipickaxe.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

/** 字节码转换工具：供自愈与 JVMTI 钩子共用。 */
public final class LoliTransformerService {

    private LoliTransformerService() {}

    /** 转换字节码；返回 null 表示不需要转换。 */
    public static byte[] transformBytes(String className, byte[] bytes) {
        if (className == null || bytes == null) return null;
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            if (!LoliUniversalPatcher.patch(node)) return null;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
