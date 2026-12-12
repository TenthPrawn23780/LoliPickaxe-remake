package com.anotherstar.lolipickaxe.util;

import java.lang.reflect.Field;

/**
 * 读取实体事件包的目标实体 id。
 *
 * <p>注意：这个类**不能**放在 {@code mixin} 包下——Mixin 会把该包内所有类当成
 * mixin，禁止其它类直接引用（会抛
 * {@code IllegalClassLoadError: ... is in a defined mixin package ... cannot be referenced directly}）。</p>
 *
 * <p>1.16.5 的 {@code SEntityStatusPacket} 里这个字段在 MCP 映射中没有稳定名字，
 * 用 {@code @Accessor} 会被注解处理器拒绝（它按映射表校验目标字段）。
 * 这里改用反射，同时尝试 SRG 名与 MCP 名，任一命中即可，且完全不参与注解处理。</p>
 */
public final class PacketFields {

    private static Field entityIdField;

    private PacketFields() {}

    /** 取实体事件包里的实体 id；取不到时返回 -1（调用方按「不匹配」处理）。 */
    public static int entityEventId(Object packet) {
        if (packet == null) return -1;
        try {
            Field f = entityIdField;
            if (f == null) {
                f = find(packet.getClass());
                if (f == null) return -1;
                entityIdField = f;
            }
            return f.getInt(packet);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static Field find(Class<?> type) {
        // 运行时（Forge/SRG）是 field_149164_a；开发/映射环境可能是 entityId。
        for (String name : new String[]{"field_149164_a", "entityId"}) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException ignored) {
                    // 继续找父类
                }
            }
        }
        return null;
    }
}
