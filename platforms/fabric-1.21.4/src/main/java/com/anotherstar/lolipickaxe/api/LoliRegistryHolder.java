package com.anotherstar.lolipickaxe.api;

/**
 * 注册表实现的注入点。
 *
 * <p>未注入时所有取值方法返回 {@code null}。调用方必须容忍 null：
 * 注册是在模组构造期完成的，而共享源码可能在构造期之前被加载（例如
 * {@code LivingEntity} 构造里的注入点），这时拿不到任何对象是正常的。</p>
 */
public final class LoliRegistryHolder {

    private static volatile LoliRegistry instance;

    private LoliRegistryHolder() {}

    public static void install(LoliRegistry registry) {
        instance = registry;
    }

    public static LoliRegistry get() {
        return instance;
    }

    /** 便捷取值：未注入时返回 null，调用方自行判空。 */
    public static net.minecraft.world.item.Item itemOrNull(java.util.function.Function<LoliRegistry, net.minecraft.world.item.Item> picker) {
        LoliRegistry registry = instance;
        if (registry == null) return null;
        try {
            return picker.apply(registry);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static net.minecraft.world.entity.EntityType<?> entityOrNull() {
        LoliRegistry registry = instance;
        return registry == null ? null : registry.loliEntity();
    }
}
