package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliStore;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

import java.math.BigInteger;

/**
 * 客户端 → 服务端：储物室操作。
 *
 * <p>储物室不走容器，所有操作都通过这个包发到服务端，由服务端改 NBT 后回推
 * {@link LoliStorageSyncPacket}。服务端每次都会重新找玩家身上的萝莉镐，
 * 不信任客户端传来的任何物品数据。</p>
 */
public final class LoliStorageActionPacket {

    public static final int ACTION_PAGE = 0;
    public static final int ACTION_TAKE = 1;
    public static final int ACTION_STORE_OFFHAND = 2;
    public static final int ACTION_STORE_INVENTORY = 3;

    /** 单次最多取出的数量上限，避免一次塞满背包。 */
    private static final BigInteger TAKE_CAP = BigInteger.valueOf(64L * 36L);

    private int action;
    private int slot;
    private int amount;

    public LoliStorageActionPacket() {}

    public LoliStorageActionPacket(int action, int slot, int amount) {
        this.action = action;
        this.slot = slot;
        this.amount = amount;
    }

    public LoliStorageActionPacket(PacketBuffer buf) {
        this.action = buf.readVarInt();
        this.slot = buf.readVarInt();
        this.amount = buf.readVarInt();
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(action);
        buf.writeVarInt(slot);
        buf.writeVarInt(amount);
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack pickaxe = ModNetwork.heldPickaxe(player);
            if (pickaxe.isEmpty() || !(pickaxe.getItem() instanceof SmallLoliPickaxeItem)) return;

            int page = LoliStore.page(pickaxe);
            switch (action) {
                case ACTION_PAGE: {
                    LoliStore.setPage(pickaxe, slot);
                    break;
                }
                case ACTION_TAKE: {
                    take(player, pickaxe, page, slot, amount);
                    break;
                }
                case ACTION_STORE_OFFHAND: {
                    ItemStack off = player.getHeldItemOffhand();
                    if (off.isEmpty() || off.getItem() instanceof SmallLoliPickaxeItem) return;
                    storeStack(pickaxe, page, off);
                    break;
                }
                case ACTION_STORE_INVENTORY: {
                    storeInventory(player, pickaxe, page);
                    break;
                }
                default:
                    return;
            }
            ModNetwork.sendStorageSync(player, pickaxe);
        });
    }

    /** 从某一格取出物品塞进背包；amount<=0 表示尽量多取。 */
    private static void take(ServerPlayerEntity player, ItemStack pickaxe, int page, int slot, int amount) {
        LoliStore.Page data = LoliStore.readPage(pickaxe, page);
        if (data.empty(slot)) return;

        BigInteger have = data.counts[slot];
        BigInteger want = amount > 0 ? BigInteger.valueOf(amount) : have;
        if (want.compareTo(TAKE_CAP) > 0) want = TAKE_CAP;
        if (want.compareTo(have) > 0) want = have;

        ItemStack proto = data.items[slot].copy();
        proto.setCount(1);

        BigInteger moved = BigInteger.ZERO;
        while (want.signum() > 0) {
            int chunk = want.min(BigInteger.valueOf(64)).intValue();
            ItemStack give = proto.copy();
            give.setCount(chunk);
            player.inventory.addItemStackToInventory(give);
            int added = chunk - give.getCount();
            if (added <= 0) break;
            moved = moved.add(BigInteger.valueOf(added));
            want = want.subtract(BigInteger.valueOf(added));
            if (give.getCount() > 0) break; // 背包满了
        }

        if (moved.signum() <= 0) return;
        BigInteger left = data.counts[slot].subtract(moved);
        if (left.signum() <= 0) data.clear(slot);
        else data.counts[slot] = left;
        LoliStore.writePage(pickaxe, page, data);
    }

    private static void storeStack(ItemStack pickaxe, int page, ItemStack stack) {
        LoliStore.Page data = LoliStore.readPage(pickaxe, page);
        int left = LoliStore.store(data, stack, LoliStore.stackLimit(pickaxe));
        LoliStore.writePage(pickaxe, page, data);
        stack.setCount(left);
    }

    /** 把背包里所有非萝莉物品存进去（跳过萝莉镐本身，避免把钥匙锁进保险柜）。 */
    private static void storeInventory(ServerPlayerEntity player, ItemStack pickaxe, int page) {
        LoliStore.Page data = LoliStore.readPage(pickaxe, page);
        boolean changed = false;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof SmallLoliPickaxeItem) continue;
            ItemStack copy = stack.copy();
            int left = LoliStore.store(data, copy, LoliStore.stackLimit(pickaxe));
            if (left != stack.getCount()) {
                changed = true;
                if (left <= 0) player.inventory.setInventorySlotContents(i, ItemStack.EMPTY);
                else stack.setCount(left);
            }
        }
        if (changed) LoliStore.writePage(pickaxe, page, data);
    }
}
