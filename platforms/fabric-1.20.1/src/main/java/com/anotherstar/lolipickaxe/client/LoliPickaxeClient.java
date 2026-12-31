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
        EventBus.register(LoliGuardEvents.class);
        ClientEvents.register();
        ClientKeybinds.register();
        // 客户端收包处理必须在注册 receiver 之前注入，否则 S→C 包会拿到 null。
        com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricClientPacketHandlers.INSTANCE);
        ModNetwork.registerClient();

        // 左键液体挖掘 + 完全体实体瞄准（主工程 ClientFluidMining/ClientUltimateAttack）。
        ClientFluidMining.register();
        // 准星描边（主工程 ClientOutlineEvents）。
        ClientOutlineEvents.register();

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
