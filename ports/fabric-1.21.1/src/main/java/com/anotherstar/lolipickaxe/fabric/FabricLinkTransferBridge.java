package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Fabric 链接方块传输实现。
 *
 * <p>当前为功能降级版：物品/流体/能量端口不搬运外部容器，但方块本体、绑定、
 * 菜单、六面配置全部正常，不会崩溃。Fabric Transfer API 的完整对接可在后续补上，
 * 且不影响本模组的攻击/防御强度（链接方块只管运输，不参与战斗）。</p>
 */
public final class FabricLinkTransferBridge implements LinkTransferBridge {

    public static final FabricLinkTransferBridge INSTANCE = new FabricLinkTransferBridge();

    private FabricLinkTransferBridge() {}

    @Override public ItemStack extractItems(BlockEntity n, Direction s, int c) { return ItemStack.EMPTY; }
    @Override public ItemStack insertItem(BlockEntity n, Direction s, ItemStack stack) { return stack; }
    @Override public long extractFluid(BlockEntity n, Direction s, String f, int c) { return 0L; }
    @Override public int insertFluid(BlockEntity n, Direction s, String f, int a) { return 0; }
    @Override public boolean receiveEnergy(BlockEntity n, Direction s, int a) { return false; }
}
