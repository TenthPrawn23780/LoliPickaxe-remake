package com.anotherstar.lolipickaxe.api;

import java.nio.file.Path;

/**
 * 平台抽象：路径、模组探测与日志。
 *
 * <p>这是多平台移植的第一层。共享源码（{@code ports/shared-sources.txt} 里的文件）
 * 不允许直接引用 {@code FMLPaths} / {@code ModList} / {@code FabricLoader}，
 * 一律经过这里，由各平台的实现类提供具体行为。</p>
 *
 * <p>1.20.1 Forge 实现见 {@code api/forge/ForgePlatform}。
 * 移植时只需新增一个实现并在入口注入，共享源码无需改动。</p>
 */
public interface Platform {

    /** 配置文件目录（各平台约定不同：Forge 是 config/，Fabric 也是 config/）。 */
    Path configDir();

    /** 游戏根目录（存档、日志所在）。 */
    Path gameDir();

    /**
     * 当前存档根目录（{@code saves/<世界名>}）；没有运行中的服务端时返回 {@code null}。
     *
     * <p>储物室内容会在该目录下再备份一份，读不到时只影响备份，不影响主目录。</p>
     */
    default Path worldDir() { return null; }

    /** 是否加载了指定模组（软兼容判定，任何时候都必须可安全调用）。 */
    boolean isModLoaded(String modId);

    /** 写一条信息级日志。 */
    void info(String message, Object... args);

    /** 写一条警告级日志。 */
    void warn(String message, Object... args);
}
