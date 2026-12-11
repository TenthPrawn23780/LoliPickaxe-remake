package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.menu.ModMenus;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;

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
        this.pos = pos == null ? BlockPos.ZERO : pos;
        this.player = inventory.player;
        if (inventory.player.level.getBlockEntity(this.pos) instanceof StorageLinkBlockEntity) {
            StorageLinkBlockEntity link =
                    (StorageLinkBlockEntity) inventory.player.level.getBlockEntity(this.pos);
            for (int i = 0; i < 6; i++) {
                faces[i] = link.face(i);
                types[i] = link.type(i);
            }
            bound = link.isBound();
            ownerName = link.ownerName();
            loliName = link.loliName();
            if (inventory.player.level instanceof ServerWorld) {
                ServerWorld server = (ServerWorld) inventory.player.level;
                if (ownerName.isEmpty()) ownerName = link.boundPlayerName(server);
                if (loliName.isEmpty()) loliName = link.boundLoliName(server);
            }
        }
    }

    /** 客户端每 tick 刷新绑定信息，避免方块实体同步晚于界面打开时一直显示“未绑定”。 */
    public void refresh() {
        if (!(player.level.getBlockEntity(pos) instanceof StorageLinkBlockEntity)) return;
        StorageLinkBlockEntity link = (StorageLinkBlockEntity) player.level.getBlockEntity(pos);
        for (int i = 0; i < 6; i++) {
            faces[i] = link.face(i);
            types[i] = link.type(i);
        }
        bound = link.isBound();
        ownerName = link.ownerName();
        loliName = link.loliName();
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
    public boolean stillValid(PlayerEntity player) {
        return player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(PlayerEntity player, int index) { return ItemStack.EMPTY; }
}
