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
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliDiag] onInitializeClient begin");
        // 客户端包处理实现必须在收包前注入（服务端不安装）。
        com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricClientPacketHandlers.INSTANCE);
        EventBus.register(LoliGuardEvents.class);
        ClientEvents.register();
        ClientKeybinds.register();
        // 源本 client 包的 5 个事件类（Fabric 版以 tick/渲染事件实现）
        ClientFluidMining.register();
        ClientUltimateAttack.register();
        ClientOutlineEvents.register();
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliDiag] about to ModNetwork.registerClient");
        ModNetwork.registerClient();
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliDiag] onInitializeClient END");

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientKeybinds.onClientTick();
            ClientFlightSync.onClientTick();
        });

        // 客户端侧的掉落物保护同样需要知道实体进入世界；只有萝莉掉落物需要，避免进图时给每个实体发事件。
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof net.minecraft.world.entity.item.ItemEntity item
                    && item.getItem().getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) {
                EventBus.post(new EntityJoinLevelEvent(entity, world));
            }
        });
    }
}
