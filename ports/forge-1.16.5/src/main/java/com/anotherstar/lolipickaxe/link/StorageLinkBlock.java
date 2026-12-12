package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResultType;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.block.ContainerBlock;
import net.minecraft.tileentity.TileEntityTicker;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.block.BlockRenderType;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockRayTraceResult;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** 储物室链接方块：绑定一把萝莉的储物室，并提供六面物品/液体/能量端口。 */
public class StorageLinkBlock extends BaseEntityBlock {

    public static final String TAG_LINK_ID = "LoliLinkId";

    public StorageLinkBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public TileEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageLinkBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends TileEntity> BlockEntityTicker<T> getTicker(World level, BlockState state, TileEntityType<T> type) {
        if (level.isRemote) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof StorageLinkBlockEntity link && lvl instanceof net.minecraft.world.server.ServerWorld server) {
                StorageLinkBlockEntity.tick(server, pos, st, link);
            }
        };
    }

    @Override
    public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player,
                                 Hand hand, BlockRayTraceResult hit) {
        if (level.isRemote) return ActionResultType.SUCCESS;
        if (!(level.getTileEntity(pos) instanceof StorageLinkBlockEntity link)) return ActionResultType.PASS;
        ItemStack held = player.getItemInHand(hand);

        // 手持带储物升级的萝莉右键：直接绑定，并提示（不需要潜行）。
        if (held.getItem() instanceof SmallLoliPickaxeItem && hasStorageUpgrade(held)) {
            // 已被别人绑定的方块不能直接改绑，避免抢链接、破坏别人的自动化。
            if (!link.canConfigure(player)) {
                player.sendStatusMessage(new StringTextComponent("§c该链接方块已被其他玩家绑定"), true);
                return ActionResultType.CONSUME;
            }
            UUID id = UUID.randomUUID();
            CompoundNBT tag = held.getOrCreateTag();
            tag.putUUID(TAG_LINK_ID, id);
            link.bind(player.getUUID(), id, player.getGameProfile().getName(), held.getDisplayName().getString());
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.link_bound",
                    held.getDisplayName()), true);
            return ActionResultType.CONSUME;
        }

        // 空手右键或潜行右键都打开六面配置界面。
        if (held.isEmpty() || player.isShiftKeyDown()) {
            if (player instanceof ServerPlayerEntity serverPlayer) {
                net.minecraftforge.fml.network.NetworkHooks.openScreen(serverPlayer,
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
