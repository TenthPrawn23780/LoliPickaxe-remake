package com.anotherstar.lolipickaxe;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 1.16.5 移植用的极简模组入口。
 *
 * <p>原始主类依赖 Forge 注册流程与大量平台代码，这里只保留共享源码需要引用的
 * 常量与日志器，让核心战斗/存储层可以独立编译。后续接入完整注册时，
 * 真正的 {@code @Mod} 主类应把这两个成员改为转发到本类或直接提供同名静态成员。</p>
 */
public final class LoliPickaxe {

    /** 模组 id，与 api.Constants.MODID 保持一致。 */
    public static final String MODID = "lolipickaxe";

    /** 共享层日志出口。 */
    public static final Logger LOGGER = LogManager.getLogger(MODID);

    private LoliPickaxe() {}
}
