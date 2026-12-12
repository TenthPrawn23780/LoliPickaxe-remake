package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import com.anotherstar.lolipickaxe.menu.ModMenus;

/** 储物室链接方块的六面 I/O 配置菜单。 */
public class StorageLinkMenu extends Container {

    private final BlockPos pos;
    private final PlayerEntity player;
    private final int[] faces = new int[6];
    private final int[] types = new int[6];
    private String ownerName = "";
    private String loliName = "";
    private boolean bound;

    public StorageLinkMenu(int id, PlayerInventory inventory, BlockPos pos) {
        super(ModMenus.STORAGE_LINK.get(), id);
        this.pos = pos;
        this.player = inventory.player;
        if (inventory.player.world.getTileEntity(pos) instanceof StorageLinkBlockEntity) { StorageLinkBlockEntity link = (StorageLinkBlockEntity) inventory.player.world.getTileEntity(pos);
            for (int i = 0; i < 6; i++) {
                faces[i] = link.face(i);
                types[i] = link.type(i);
            }
            bound = link.isBound();
            ownerName = link.ownerName();
            loliName = link.loliName();
            if (inventory.player.world instanceof net.minecraft.world.server.ServerWorld) { net.minecraft.world.server.ServerWorld server = (net.minecraft.world.server.ServerWorld) inventory.player.world;
                if (ownerName.isEmpty()) ownerName = link.boundPlayerName(server);
                if (loliName.isEmpty()) loliName = link.boundLoliName(server);
            }
        }
    }

    /** 客户端每帧刷新绑定信息，避免方块实体同步晚于界面打开时一直显示“未绑定”。 */
    public void refresh() {
        if (player.world.getTileEntity(pos) instanceof StorageLinkBlockEntity) { StorageLinkBlockEntity link = (StorageLinkBlockEntity) player.world.getTileEntity(pos);
            for (int i = 0; i < 6; i++) {
                faces[i] = link.face(i);
                types[i] = link.type(i);
            }
            bound = link.isBound();
            ownerName = link.ownerName();
            loliName = link.loliName();
        }
    }

    public BlockPos pos() { return pos; }

    public String ownerName() { return ownerName; }

    public String loliName() { return loliName; }

    public boolean bound() { return bound; }

    public int face(int index) {
        return index >= 0 && index < 6 ? faces[index] : StorageLinkBlockEntity.FACE_NONE;
    }

    public void setFaceLocal(int index, int mode) {
        if (index >= 0 && index < 6) faces[index] = mode;
    }

    public int type(int index) {
        return index >= 0 && index < 6 ? types[index] : StorageLinkBlockEntity.TYPE_ITEM;
    }

    public void setTypeLocal(int index, int type) {
        if (index >= 0 && index < 6) types[index] = type;
    }

    @Override
    public boolean canInteractWith(PlayerEntity player) {
        return player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public ItemStack transferStackInSlot(PlayerEntity player, int index) { return ItemStack.EMPTY; }
}
