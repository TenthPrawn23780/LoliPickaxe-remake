package com.anotherstar.lolipickaxe.api;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

/**
 * 链接方块的外部容器访问抽象。
 *
 * <p>Forge 用 {@code getCapability(ForgeCapabilities.*)}，Fabric 用 Transfer API
 * ({@code ItemStorage.SIDED} / {@code FluidStorage.SIDED})。链接方块的数据与逻辑
 * 与平台无关，只有「如何读写邻居容器」不同，收敛到本接口后即可共享主体。</p>
 */
public interface LinkTransferBridge {

    /** 从邻居容器抽取最多 count 个物品，返回实际抽到的。 */
    ItemStack extractItems(TileEntity neighbor, Direction side, int count);

    /** 向邻居容器插入物品，返回没插进去的剩余。 */
    ItemStack insertItem(TileEntity neighbor, Direction side, ItemStack stack);

    /** 从邻居容器抽取指定液体，返回实际抽到的数量（0 表示不支持）。 */
    long extractFluid(TileEntity neighbor, Direction side, String fluidId, int count);

    /**
     * 从邻居容器抽取一种液体（不限定种类），返回 {液体注册名, 数量}；
     * 没有可抽取的液体返回 null。用于「输入端口」把邻居的液体存进储物室。
     */
    String[] extractAnyFluid(TileEntity neighbor, Direction side, int count);

    /** 向邻居容器插入液体，返回实际接收量。 */
    int insertFluid(TileEntity neighbor, Direction side, String fluidId, int amount);

    /** 向邻居能量容器输入能量，返回是否支持。 */
    boolean receiveEnergy(TileEntity neighbor, Direction side, int amount);
}
