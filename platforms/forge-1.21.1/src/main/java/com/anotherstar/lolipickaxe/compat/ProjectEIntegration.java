package com.anotherstar.lolipickaxe.compat;

/**
 * ProjectE 可选模组兼容 stub。
 *
 * <p>Forge 1.21.1 源工程引用了此类但未随源码提供；NeoForge 移植保持 stub 空实现，
 * 不引入 ProjectE 硬依赖，避免可选模组缺失时崩溃。需要真正 EMC 集成时在此实现。</p>
 */
public final class ProjectEIntegration {

    private ProjectEIntegration() {}

    /** 幂等初始化：当前仅记录日志，不做任何 EMC 注册。 */
    public static void init() {
        // 可选模组：未安装/未适配时保持空操作。
    }

    /** 由 IMC 队列阶段调用；stub 无操作。 */
    public static void register() {
        // no-op
    }

    /** EMC 重算后清理自定义条目；stub 无操作。 */
    public static void purge() {
        // no-op
    }
}
