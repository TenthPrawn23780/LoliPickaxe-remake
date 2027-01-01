package com.anotherstar.lolipickaxe.nativemixin;

/**
 * NativeMixin 的示例用法：受保护实体的 isAlive 读端强制返回 true。
 */
@LoliMixin(targets = {"net/minecraft/world/entity/LivingEntity", "net/minecraft/entity/LivingEntity"})
public final class LoliNativeDemoMixin {

    private LoliNativeDemoMixin() {}

    @LoliInject(methods = {"isAlive", "m_6084_", "func_70089_S"}, desc = "()Z", at = "RETURN")
    public static double isAlive(Object target, double value) {
        try {
            if (com.anotherstar.lolipickaxe.core.LoliTransformHooks.isProtected(target)) {
                return 1.0;
            }
        } catch (Throwable ignored) {
        }
        return value;
    }
}
