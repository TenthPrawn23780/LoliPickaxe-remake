package com.anotherstar.lolipickaxe.api;

/** 全平台共享的常量。放在 api 层，避免共享源码反向依赖模组入口类。 */
public final class Constants {

    /** 模组 id，三平台一致，注册名与资源路径都依赖它，不能改。 */
    public static final String MODID = "lolipickaxe";

    private Constants() {}
}
