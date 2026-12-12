package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.bridge.EntityJoinLevelEvent;
import com.anotherstar.lolipickaxe.event.LoliGuardEvents;
import com.anotherstar.lolipickaxe.bridge.EventBus;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

/** Fabric 客户端入口。 */
public class LoliPickaxeClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // 客户端包处理实现必须在收包前注入（服务端不安装，对应源本的 ForgeClientPacketHandlers）。
        com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricClientPacketHandlers.INSTANCE);
        EventBus.register(LoliGuardEvents.class);
        ClientEvents.register();
        ClientKeybinds.register();
        ModNetwork.registerClient();

        // START 阶段：与 1.20.1 的 TickEvent.ClientTickEvent(START) 一致，只算一次本地防御缓存。
        ClientTickEvents.START_CLIENT_TICK.register(client -> ClientDefenseEvents.onClientTick());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientKeybinds.onClientTick();
            ClientFlightSync.onClientTick();
            ClientFluidMining.onClientTick();
            ClientGuardEvents.tick();
        });

        // 物体描边：1.21 Fabric 对应 1.20.1 的 RenderLevelStageEvent.AFTER_TRANSLUCENT_BLOCKS。
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> ClientOutlineEvents.onRenderLevel());

        // 客户端侧的掉落物保护同样需要知道实体进入世界。
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) ->
                EventBus.post(new EntityJoinLevelEvent(entity, world)));
    }
}
