package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.bridge.EntityJoinLevelEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.UUID;

/**
 * 满级阶乘集合萝莉的「制作者召回」。
 *
 * <p>规则：</p>
 * <ol>
 *   <li>满级（阶乘集合 6 级）的萝莉镐离开背包后，若 NBT 里有制作者且制作者在线，
 *       直接回到制作者身上。</li>
 *   <li>没有制作者时，原地悬浮固定并常加载所在区块，等人来取。</li>
 *   <li>若它躺在箱子（或任何 {@link Container} 方块实体）里，区块加载时同样会跑回制作者手里。</li>
 * </ol>
 */
public final class CreatorRecallEvents {

    /** 已经强制加载过的区块，避免每秒重复 setChunkForced（重复加票据会造成卡顿）。 */
    private static final java.util.Set<Long> FORCED_CHUNKS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 已扫描过的区块，避免重复遍历。 */
    private static final java.util.Set<Long> SCANNED_CHUNKS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * 待扫描区块队列：CHUNK_LOAD 回调里只入队（O(1)，绝不碰方块实体），
     * 真正的容器扫描放到 onLevelTick 低频批量执行。
     * 在区块加载事件中同步遍历方块实体会触发连锁加载/死锁，是间歇性「进不去地图」的根因。
     */
    private static final java.util.concurrent.ConcurrentLinkedQueue<LevelChunk> PENDING_CHUNKS =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    private CreatorRecallEvents() {}

    /** 该物品是否属于「满级阶乘集合」召回对象。 */
    private static boolean recallable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
        return Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel;
    }

    /** 把物品交回制作者；成功返回 true。 */
    public static boolean recall(ServerLevel level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty()) return false;
        UUID creator = Factorial.creator(stack);
        if (creator == null) return false;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(creator);
        if (owner == null) return false;
        ItemStack back = stack.copy();
        if (owner.getInventory().add(back)) return true;
        // 背包满了先存入专属储物室；不能走 owner.drop（会再次触发召回形成递归）。
        com.anotherstar.lolipickaxe.storage.UltimateStorage.unlock(owner.getUUID());
        return com.anotherstar.lolipickaxe.storage.UltimateStorage.store(owner.getUUID(), back);
    }

    /** 掉落物进入世界：满级且制作者在线就立刻收回，否则原地固定并常加载区块。 */
    @SubscribeEvent(priority = com.anotherstar.lolipickaxe.bridge.EventPriority.HIGHEST)
    public static void onItemJoin(EntityJoinLevelEvent event) {
        // 死亡掉落收集期间：实体先进入世界再统一结算 LivingDropsEvent，
        // 这里不能抢先召回/补回，否则满级萝莉会回到垂死玩家背包并随死亡丢失。
        if (com.anotherstar.lolipickaxe.util.DropCapture.DROPS.get() != null) return;
        if (!(event.getEntity() instanceof ItemEntity entity)) return;
        if (!(entity.level() instanceof ServerLevel level)) return;
        ItemStack stack = entity.getItem();
        if (!recallable(stack)) return;

        if (recall(level, stack)) {
            event.setCanceled(true);
            return;
        }
        // 没有制作者（或制作者离线）：原地悬浮固定，并常加载所在区块。
        entity.setNoGravity(true);
        entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
        entity.setExtendedLifetime();
        forceLoad(level, entity.blockPosition());
    }

    /** 满级且无制作者的掉落物每秒固定回原位，避免被物理或爆炸推走。 */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel level)) return;
        if (level.getGameTime() % 20L != 0L) return;
        scanPendingChunks(level);
        for (Entity raw : level.getAllEntities()) {
            if (!(raw instanceof ItemEntity)) continue;
            ItemEntity item = (ItemEntity) raw;
            ItemStack stack = item.getItem();
            if (!recallable(stack)) continue;
            if (recall(level, stack)) {
                item.discard();
                continue;
            }
            item.setNoGravity(true);
            item.setDeltaMovement(0.0D, 0.0D, 0.0D);
            forceLoad(level, item.blockPosition());
        }
    }

    /**
     * 区块加载时扫描里面的容器方块实体，把满级萝莉交回制作者。
     *
     * <p>箱子、桶、漏斗这类都实现 {@link Container}，所以一并覆盖。
     * 每个区块只扫一次，避免反复遍历。由 {@code FabricEvents} 在
     * {@code ServerChunkEvents.CHUNK_LOAD} 里直接调用。</p>
     */
    public static void onChunkLoad(ServerLevel level, LevelChunk chunk) {
        if (level == null || chunk == null) return;
        long key = chunk.getPos().toLong();
        if (!SCANNED_CHUNKS.add(key)) return;
        // 只入队，不在这里遍历方块实体——区块加载回调里同步扫容器会连锁加载/死锁，
        // 这正是间歇性「100% 后进不去地图」的根因。
        PENDING_CHUNKS.add(chunk);
    }

    /** 在 tick 中低频批量扫描待处理区块（每 20 tick，最多 8 个），避免阻塞区块加载。 */
    private static void scanPendingChunks(ServerLevel level) {
        for (int n = 0; n < 8; n++) {
            LevelChunk chunk = PENDING_CHUNKS.poll();
            if (chunk == null) break;
            if (chunk.getBlockEntities() == null) continue;
            for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                if (!(blockEntity instanceof Container)) continue;
                Container container = (Container) blockEntity;
                for (int i = 0; i < container.getContainerSize(); i++) {
                    ItemStack stack = container.getItem(i);
                    if (!recallable(stack)) continue;
                    ItemStack copy = stack.copy();
                    if (!recall(level, copy)) continue;
                    container.removeItem(i, stack.getCount());
                }
            }
        }
    }

    /** 常加载该区块，让无制作者的满级萝莉一直留在世界里。 */
    private static void forceLoad(ServerLevel level, net.minecraft.core.BlockPos pos) {
        try {
            int cx = pos.getX() >> 4;
            int cz = pos.getZ() >> 4;
            // 同一个区块只强制加载一次：反复 setChunkForced 会不断加票据，直接把服务器拖卡。
            if (!FORCED_CHUNKS.add((((long) cx) << 32) | (cz & 0xFFFFFFFFL))) return;
            level.setChunkForced(cx, cz, true);
        } catch (Throwable ignored) {
            // 常加载失败不影响物品本身。
        }
    }
}
