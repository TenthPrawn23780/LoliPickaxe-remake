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

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null) {
                com.anotherstar.lolipickaxe.api.Registries121.set(client.level.registryAccess());
            }
            ClientKeybinds.onClientTick();
            ClientFlightSync.onClientTick();
            ClientFluidMining.onClientTick();
        });

        // 物体描边：1.21 Fabric 对应 1.20.1 的 RenderLevelStageEvent.AFTER_TRANSLUCENT_BLOCKS。
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> ClientOutlineEvents.onRenderLevel());

        // 客户端侧的掉落物保护同样需要知道实体进入世界；只有萝莉掉落物需要，避免进图时给每个实体发事件。
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof net.minecraft.world.entity.item.ItemEntity item
                    && item.getItem().getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) {
                EventBus.post(new EntityJoinLevelEvent(entity, world));
            }
        });
    }
}
