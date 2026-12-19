package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * 满级阶乘集合萝莉的「制作者召回」。
 *
 * <p>规则：</p>
 * <ol>
 *   <li>满级（阶乘集合 6 级）的萝莉镐离开背包后，若 NBT 里有制作者且制作者在线，
 *       直接回到制作者身上。</li>
 *   <li>没有制作者时，原地悬浮固定并常加载所在区块，等人来取。</li>
 *   <li>若它躺在箱子（或任何 {@link IInventory} 方块实体）里，区块加载时同样会跑回制作者手里。</li>
 * </ol>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class CreatorRecallEvents {

    /** 已经强制加载过的区块，避免每秒重复调用 forceChunk（重复加票据会造成卡顿）。 */
    private static final java.util.Set<Long> FORCED_CHUNKS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 已扫描过的区块，避免重复遍历。 */
    private static final java.util.Set<Long> SCANNED_CHUNKS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private CreatorRecallEvents() {}

    /** 该物品是否属于「满级阶乘集合」召回对象。 */
    private static boolean recallable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
        return Factorial.level(stack) >= UpgradeType.FACTORIAL.maxLevel;
    }

    /** 把物品交回制作者；成功返回 true。 */
    public static boolean recall(ServerWorld level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty()) return false;
        UUID creator = Factorial.creator(stack);
        if (creator == null) return false;
        MinecraftServer server = level.getServer();
        if (server == null) return false;
        PlayerEntity owner = server.getPlayerList().getPlayerByUUID(creator);
        if (owner == null) return false;
        ItemStack back = stack.copy();
        if (owner.inventory.addItemStackToInventory(back)) return true;
        // 背包满了先存入专属储物室；不能走 owner.drop（会再次触发召回形成递归）。
        com.anotherstar.lolipickaxe.storage.UltimateStorage.unlock(owner.getUniqueID());
        return com.anotherstar.lolipickaxe.storage.UltimateStorage.store(owner.getUniqueID(), back);
    }

    /** 掉落物进入世界：满级且制作者在线就立刻收回，否则原地固定并常加载区块。 */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onItemJoin(EntityJoinWorldEvent event) {
        if (!(event.getEntity() instanceof ItemEntity)) return;
        ItemEntity entity = (ItemEntity) event.getEntity();
        if (!(entity.world instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) entity.world;
        ItemStack stack = entity.getItem();
        if (!recallable(stack)) return;

        if (recall(level, stack)) {
            event.setCanceled(true);
            return;
        }
        // 没有制作者（或制作者离线）：原地悬浮固定，并常加载所在区块。
        entity.setNoGravity(true);
        entity.setMotion(0.0D, 0.0D, 0.0D);
        entity.setNoDespawn();
        forceLoad(level, entity.getPosition());
    }

    /** 满级且无制作者的掉落物每秒固定回原位，避免被物理或爆炸推走。 */
    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.world instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.world;
        if (level.getGameTime() % 20L != 0L) return;
        for (net.minecraft.entity.Entity raw : level.getEntitiesIteratable()) {
            if (!(raw instanceof ItemEntity)) continue;
            ItemEntity item = (ItemEntity) raw;
            ItemStack stack = item.getItem();
            if (!recallable(stack)) continue;
            if (recall(level, stack)) {
                item.remove();
                continue;
            }
            item.setNoGravity(true);
            item.setMotion(0.0D, 0.0D, 0.0D);
            forceLoad(level, item.getPosition());
        }
    }

    /**
     * 区块加载时扫描里面的容器方块实体，把满级萝莉交回制作者。
     *
     * <p>箱子、桶、漏斗这类都实现 {@link IInventory}，所以一并覆盖。
     * 每个区块只扫一次，避免反复遍历。</p>
     */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.getWorld();
        if (!(event.getChunk() instanceof Chunk)) return;
        Chunk chunk = (Chunk) event.getChunk();
        long key = chunk.getPos().asLong();
        if (!SCANNED_CHUNKS.add(key)) return;

        for (TileEntity tileEntity : chunk.getTileEntityMap().values()) {
            if (!(tileEntity instanceof IInventory)) continue;
            IInventory container = (IInventory) tileEntity;
            for (int i = 0; i < container.getSizeInventory(); i++) {
                ItemStack stack = container.getStackInSlot(i);
                if (!recallable(stack)) continue;
                ItemStack copy = stack.copy();
                if (!recall(level, copy)) continue;
                container.removeStackFromSlot(i);
            }
        }
    }

    /** 世界卸载时清掉扫描记录，下次进服重新扫。 */
    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        SCANNED_CHUNKS.clear();
    }

    /** 常加载该区块，让无制作者的满级萝莉一直留在世界里。 */
    private static void forceLoad(ServerWorld level, BlockPos pos) {
        try {
            ChunkPos chunkPos = new ChunkPos(pos);
            // 同一个区块只强制加载一次：反复 forceChunk 会不断加票据，直接把服务器拖卡。
            if (!FORCED_CHUNKS.add(chunkPos.asLong())) return;
            level.getChunkProvider().forceChunk(chunkPos, true);
        } catch (Throwable ignored) {
            // 常加载失败不影响物品本身。
        }
    }
}
