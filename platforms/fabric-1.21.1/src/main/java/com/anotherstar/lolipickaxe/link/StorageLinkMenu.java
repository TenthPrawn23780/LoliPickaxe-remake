package com.anotherstar.lolipickaxe.link;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.menu.ModMenus;

/**
 * 储物室链接方块的六面 I/O 配置菜单。
 *
 * <p>Fabric 的 {@code MenuType} 不携带额外打开数据，因此方块坐标通过原版
 * {@link ContainerData} 数据槽同步到客户端：服务端在构造时写入真实坐标，
 * 客户端在第一次广播后即可用 {@link #pos()} 读取方块实体。语义与 Forge 版
 * （打开时 writeBlockPos / readBlockPos）一致。</p>
 */
public class StorageLinkMenu extends AbstractContainerMenu {

    private final Player player;
    private final int[] faces = new int[6];
    private final int[] types = new int[6];
    private String ownerName = "";
    private String loliName = "";
    private boolean bound;

    /** 服务端持有的真实坐标；客户端从数据槽读取。 */
    private BlockPos pos;

    /** 数据槽：0..2 = x/y/z，3 = 是否已绑定。 */
    private final ContainerData data;

    /** 客户端构造（MenuType 工厂）：坐标先留空，等数据槽同步。 */
    public StorageLinkMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    public StorageLinkMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenus.STORAGE_LINK.get(), id);
        this.player = inventory.player;
        this.pos = pos;
        this.data = new ContainerData() {
            @Override public int get(int index) {
                BlockPos p = StorageLinkMenu.this.pos;
                return switch (index) {
                    case 0 -> p == null ? 0 : p.getX();
                    case 1 -> p == null ? 0 : p.getY();
                    case 2 -> p == null ? 0 : p.getZ();
                    default -> bound ? 1 : 0;
                };
            }

            @Override public void set(int index, int value) {
                // 只有服务端持有真实坐标；客户端收到数据槽后按 x/y/z 组装。
                if (index <= 2 && StorageLinkMenu.this.pos == null) {
                    // 先占位，等三个坐标都到齐再组装（y/z 可能晚于 x）。
                    StorageLinkMenu.this.pending[index] = value;
                    if (StorageLinkMenu.this.pending[0] != null
                            && StorageLinkMenu.this.pending[1] != null
                            && StorageLinkMenu.this.pending[2] != null) {
                        StorageLinkMenu.this.pos = new BlockPos(StorageLinkMenu.this.pending[0],
                                StorageLinkMenu.this.pending[1], StorageLinkMenu.this.pending[2]);
                    }
                } else if (index == 3) {
                    bound = value != 0;
                }
            }

            @Override public int getCount() { return 4; }
        };
        addDataSlots(this.data);
        refresh();
    }

    private final Integer[] pending = new Integer[3];

    /** 客户端每帧刷新绑定信息，避免方块实体同步晚于界面打开时一直显示“未绑定”。 */
    public void refresh() {
        if (pos == null) return;
        if (player.level().getBlockEntity(pos) instanceof StorageLinkBlockEntity link) {
            for (int i = 0; i < 6; i++) {
                faces[i] = link.face(i);
                types[i] = link.type(i);
            }
            bound = link.isBound();
            ownerName = link.ownerName();
            loliName = link.loliName();
        }
    }

    public BlockPos pos() { return pos == null ? BlockPos.ZERO : pos; }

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
    public boolean stillValid(Player player) {
        if (pos == null) return true;
        return player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
