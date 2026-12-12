package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ContainerBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import java.util.UUID;

/** 储物室链接方块：绑定一把萝莉的储物室，并提供六面物品/液体/能量端口。 */
public class StorageLinkBlock extends ContainerBlock {

    public static final String TAG_LINK_ID = "LoliLinkId";

    public StorageLinkBlock(AbstractBlock.Properties properties) {
        super(properties);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new StorageLinkBlockEntity();
    }

    /** 1.16.5 的 ITileEntityProvider 入口（ContainerBlock 必须实现）。 */
    @Override
    public TileEntity createNewTileEntity(IBlockReader world) {
        return new StorageLinkBlockEntity();
    }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World level, BlockPos pos, PlayerEntity player,
                                             Hand hand, BlockRayTraceResult hit) {
        if (level.isRemote) return ActionResultType.SUCCESS;
        if (!(level.getTileEntity(pos) instanceof StorageLinkBlockEntity)) return ActionResultType.PASS;
        StorageLinkBlockEntity link = (StorageLinkBlockEntity) level.getTileEntity(pos);
        ItemStack held = player.getHeldItem(hand);

        // 手持带储物升级的萝莉右键：直接绑定，并提示（不需要潜行）。
        if (held.getItem() instanceof SmallLoliPickaxeItem && hasStorageUpgrade(held)) {
            // 已被别人绑定的方块不能直接改绑，避免抢链接、破坏别人的自动化。
            if (!link.canConfigure(player)) {
                player.sendStatusMessage(new StringTextComponent("§c该链接方块已被其他玩家绑定"), true);
                return ActionResultType.CONSUME;
            }
            UUID id = UUID.randomUUID();
            CompoundNBT tag = held.getOrCreateTag();
            tag.putUniqueId(TAG_LINK_ID, id);
            link.bind(player.getUniqueID(), id, player.getGameProfile().getName(), held.getDisplayName().getString());
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.link_bound",
                    held.getDisplayName()), true);
            return ActionResultType.CONSUME;
        }

        // 空手右键或潜行右键都打开六面配置界面。
        if (held.isEmpty() || player.isSneaking()) {
            if (player instanceof ServerPlayerEntity) {
                ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
                net.minecraftforge.fml.network.NetworkHooks.openGui(serverPlayer,
                        new SimpleNamedContainerProvider(
                                (id, inv, p) -> new StorageLinkMenu(id, inv, pos),
                                new TranslationTextComponent("container.lolipickaxe.storage_link")), pos);
            }
            return ActionResultType.CONSUME;
        }
        return ActionResultType.PASS;
    }

    private static boolean hasStorageUpgrade(ItemStack stack) {
        return stack.getItem() instanceof LoliPickaxeItem
                || (LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) > 0
                    && Factorial.level(stack) > 0);
    }
}
