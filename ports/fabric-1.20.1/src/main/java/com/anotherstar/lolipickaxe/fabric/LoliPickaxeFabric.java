package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.api.PlatformHolder;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric 1.20.1 入口。
 *
 * <p>业务代码（combat/core/storage/mixin 等 80 个共享文件）直接复用主工程，
 * 本类只负责注入平台实现。注册、事件、网络的适配按 EVENT-ADAPT.md 与
 * PACKET-IDS.md 逐步落地。</p>
 */
public final class LoliPickaxeFabric implements ModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger(Constants.MODID);

    @Override
    public void onInitialize() {
        PlatformHolder.install(FabricPlatform.INSTANCE);
        LOGGER.info("[LoliPickaxe/Fabric] 平台层已注入，模组 id={}", Constants.MODID);
        // TODO: 注册 / 事件 / 网络适配层，按 ports/API-DELTA.md 推进。
    }
}
