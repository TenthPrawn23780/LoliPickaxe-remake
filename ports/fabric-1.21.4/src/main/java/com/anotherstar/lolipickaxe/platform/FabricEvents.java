package com.anotherstar.lolipickaxe.platform;

import com.anotherstar.lolipickaxe.bridge.EntityItemPickupEvent;
import com.anotherstar.lolipickaxe.bridge.EntityJoinLevelEvent;
import com.anotherstar.lolipickaxe.bridge.EventBus;
import com.anotherstar.lolipickaxe.bridge.PlayerEvent;
import com.anotherstar.lolipickaxe.bridge.PlayerInteractEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 把 Fabric 回调转换为与 Forge 版同名同语义的 bridge 事件。 */
public final class FabricEvents {

    private FabricEvents() {}

    public static void init() {
        // 世界 tick / 玩家 tick
        ServerTickEvents.END_WORLD_TICK.register(world ->
                EventBus.post(new TickEvent.LevelTickEvent(TickEvent.Phase.END, world)));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var level : server.getAllLevels()) {
                for (ServerPlayer player : level.players()) {
                    EventBus.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
                }
            }
        });

        // 服务端生命周期：只为拿到存档目录（储物室备份用）。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(
                com.anotherstar.lolipickaxe.fabric.FabricPlatform::setServer);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(
                s -> com.anotherstar.lolipickaxe.fabric.FabricPlatform.setServer(null));

        // 实体进入世界：只有活体（伤害/萝莉注册）与萝莉掉落物（掉落保护/召回）需要事件，
        // 箭、经验球等普通实体不再触发反射事件分发，避免进图时卡顿。
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof net.minecraft.world.entity.LivingEntity
                    || (entity instanceof net.minecraft.world.entity.item.ItemEntity item
                        && item.getItem().getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) {
                EntityJoinLevelEvent event = new EntityJoinLevelEvent(entity, world);
                EventBus.post(event);
                // Fabric 的 ENTITY_LOAD 是「加载后」回调，无法通过事件阻止实体加入世界；
                // 订阅者（CreatorRecallEvents / DropGuardEvents）setCanceled 前已把物品交回背包，
                // 这里必须兑现取消：丢弃掉落物本体，否则背包补一份 + 掉落物还在 = 复制。
                if (event.isCanceled() && entity instanceof net.minecraft.world.entity.item.ItemEntity) {
                    entity.discard();
                }
            }
        });

        // 区块加载：扫描容器里的满级萝莉，交回制作者（对应 Forge 的 ChunkEvent.Load）。
        final java.util.concurrent.atomic.AtomicInteger chunkDiag = new java.util.concurrent.atomic.AtomicInteger();
        ServerChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            int n = chunkDiag.incrementAndGet();
            if (n <= 3 || n % 25 == 0) {
                com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliDiag] CHUNK_LOAD #" + n
                        + " pos=" + chunk.getPos().x + "," + chunk.getPos().z
                        + " dim=" + world.dimension().location());
            }
            long t0 = System.nanoTime();
            com.anotherstar.lolipickaxe.event.CreatorRecallEvents.onChunkLoad(world, chunk);
            long ms = (System.nanoTime() - t0) / 1000000L;
            if (ms > 50) {
                com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliDiag] CHUNK_LOAD slow #" + n + " " + ms + "ms");
            }
        });

        // 玩家生命周期
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                EventBus.post(new PlayerEvent.PlayerLoggedInEvent(handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                EventBus.post(new PlayerEvent.PlayerLoggedOutEvent(handler.player)));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                EventBus.post(new PlayerEvent.PlayerRespawnEvent(newPlayer)));
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) ->
                EventBus.post(new PlayerEvent.Clone(newPlayer, !alive)));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
                EventBus.post(new PlayerEvent.PlayerChangedDimensionEvent(player)));

        // 右键物品 / 实体
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            PlayerInteractEvent.RightClickItem event = new PlayerInteractEvent.RightClickItem(player, hand, stack);
            EventBus.post(event);
            if (event.isCanceled()) return InteractionResult.SUCCESS;
            return InteractionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            ItemStack stack = player.getItemInHand(hand);
            PlayerInteractEvent.EntityInteract event =
                    new PlayerInteractEvent.EntityInteract(player, hand, entity, stack);
            EventBus.post(event);
            PlayerInteractEvent.EntityInteractSpecific specific =
                    new PlayerInteractEvent.EntityInteractSpecific(player, hand, entity, stack);
            EventBus.post(specific);
            if (event.isCanceled()) return event.getCancellationResult();
            if (specific.isCanceled()) return specific.getCancellationResult();
            return InteractionResult.PASS;
        });

        // 拾取（客户端也注册一份，保证本地判定一致）
        // 拾取与丢弃由 Mixin 触发，不需要额外回调。
    }

    /** 供客户端侧复用的拾取事件构造。 */
    public static boolean firePickup(Player player, ItemEntity item) {
        EntityItemPickupEvent event = new EntityItemPickupEvent(player, item);
        EventBus.post(event);
        return event.isCanceled();
    }

    /** 供客户端侧复用的右键事件构造。 */
    public static boolean fireRightClick(Player player, InteractionHand hand, ItemStack stack) {
        PlayerInteractEvent.RightClickItem event = new PlayerInteractEvent.RightClickItem(player, hand, stack);
        EventBus.post(event);
        return event.isCanceled();
    }

    private static Level levelOf(Entity entity) { return entity.level(); }
}
