package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.container.INamedContainerProvider;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.fml.network.NetworkHooks;

import java.util.UUID;

/** 储物室链接方块：绑定一把萝莉的储物室，并提供六面物品/液体/能量端口。 */
public class StorageLinkBlock extends Block {

    public static final String TAG_LINK_ID = "LoliLinkId";

    public StorageLinkBlock(Block.Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasTileEntity(BlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new StorageLinkBlockEntity();
    }

    @Override
    public ActionResultType use(BlockState state, World world, BlockPos pos,
                                PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (world.isClientSide) return ActionResultType.SUCCESS;
        if (!(world.getBlockEntity(pos) instanceof StorageLinkBlockEntity)) return ActionResultType.PASS;
        StorageLinkBlockEntity link = (StorageLinkBlockEntity) world.getBlockEntity(pos);
        ItemStack held = player.getItemInHand(hand);

        // 手持带储物升级的萝莉右键：直接绑定，并提示（不需要潜行）。
        if (held.getItem() instanceof SmallLoliPickaxeItem && hasStorageUpgrade(held)) {
            // 已被别人绑定的方块不能直接改绑，避免抢链接、破坏别人的自动化。
            if (!link.canConfigure(player)) {
                player.displayClientMessage(
                        new TranslationTextComponent("message.lolipickaxe.link_occupied"), true);
                return ActionResultType.CONSUME;
            }
            UUID id = UUID.randomUUID();
            CompoundNBT tag = held.getOrCreateTag();
            tag.putUUID(TAG_LINK_ID, id);
            link.bind(player.getUUID(), id, player.getGameProfile().getName(),
                    held.getHoverName().getString());
            player.displayClientMessage(new TranslationTextComponent(
                    "message.lolipickaxe.link_bound", held.getHoverName()), true);
            return ActionResultType.CONSUME;
        }

        // 空手右键或潜行右键都打开六面配置界面。
        if (held.isEmpty() || player.isShiftKeyDown()) {
            if (player instanceof ServerPlayerEntity) {
                final BlockPos menuPos = pos;
                INamedContainerProvider provider = new SimpleNamedContainerProvider(
                        (id, inv, p) -> new StorageLinkMenu(id, inv, menuPos),
                        new TranslationTextComponent("container.lolipickaxe.storage_link"));
                NetworkHooks.openGui((ServerPlayerEntity) player, provider,
                        buf -> buf.writeBlockPos(menuPos));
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
