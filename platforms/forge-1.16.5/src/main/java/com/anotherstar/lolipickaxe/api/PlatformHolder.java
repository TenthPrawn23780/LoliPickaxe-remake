package com.anotherstar.lolipickaxe.api;

/**
 * 平台实现的注入点。
 *
 * <p>各平台的模组入口在最早期调用 {@link #install(Platform)}。
 * 未注入时所有委托方法都走 {@link FallbackPlatform}，保证任何情况下都不会 NPE —— 
 * 例如客户端在服务端逻辑之前抢先访问配置路径时。</p>
 */
public final class PlatformHolder {

    private static volatile Platform instance;

    private PlatformHolder() {}

    public static void install(Platform platform) {
        instance = platform;
    }

    public static Platform get() {
        Platform current = instance;
        if (current == null) return FallbackPlatform.INSTANCE;
        return current;
    }

    /** 极端情况下的兜底实现：路径指向当前目录，模组一律视为未加载。 */
    private enum FallbackPlatform implements Platform {
        INSTANCE;

        @Override public java.nio.file.Path configDir() { return java.nio.file.Paths.get("config"); }
        @Override public java.nio.file.Path gameDir() { return java.nio.file.Paths.get("."); }
        @Override public boolean isModLoaded(String modId) { return false; }
        @Override public void info(String message, Object... args) { }
        @Override public void warn(String message, Object... args) { }
    }
}
