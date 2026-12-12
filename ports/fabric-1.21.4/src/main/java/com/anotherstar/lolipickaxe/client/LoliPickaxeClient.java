package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.bridge.EntityJoinLevelEvent;
import com.anotherstar.lolipickaxe.event.LoliGuardEvents;
import com.anotherstar.lolipickaxe.bridge.EventBus;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Fabric 客户端入口。 */
public class LoliPickaxeClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // 客户端包处理实现必须在收包前注入（服务端不安装）。
        com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricClientPacketHandlers.INSTANCE);
        EventBus.register(LoliGuardEvents.class);
        ClientEvents.register();
        ClientKeybinds.register();
        // 源本 client 包的 5 个事件类（Fabric 版以 tick/渲染事件实现）
        ClientDefenseEvents.register();
        ClientGuardEvents.register();
        ClientFluidMining.register();
        ClientUltimateAttack.register();
        ClientOutlineEvents.register();
        ModNetwork.registerClient();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientKeybinds.onClientTick();
            ClientFlightSync.onClientTick();
        });

        // 客户端侧的掉落物保护同样需要知道实体进入世界。
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) ->
                EventBus.post(new EntityJoinLevelEvent(entity, world)));
    }
}
