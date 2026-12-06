package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.ClientHandlersHolder;
import net.fabricmc.api.ClientModInitializer;

/** Fabric 客户端入口：注入客户端包处理实现。 */
public final class LoliPickaxeFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // TODO: 注入 FabricClientPacketHandlers 实现。
        // 未注入时 ClientHandlersHolder.get() 返回 NOOP，包不会崩，只是界面不刷新。
    }
}
