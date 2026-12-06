package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** 储物室链接方块：绑定一把萝莉的储物室，并提供六面物品/液体/能量端口。 */
public class StorageLinkBlock extends BaseEntityBlock {

    public static final String TAG_LINK_ID = "LoliLinkId";

    public StorageLinkBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.BaseEntityBlock> codec() {
        // 1.21 新增抽象方法；本方块没有可配置属性，用 unit 承载当前属性即可。
        return com.mojang.serialization.MapCodec.unit(this);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageLinkBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof StorageLinkBlockEntity link && lvl instanceof net.minecraft.server.level.ServerLevel server) {
                StorageLinkBlockEntity.tick(server, pos, st, link);
            }
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof StorageLinkBlockEntity link)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);

        // 手持带储物升级的萝莉右键：直接绑定，并提示（不需要潜行）。
        if (held.getItem() instanceof SmallLoliPickaxeItem && hasStorageUpgrade(held)) {
            // 已被别人绑定的方块不能直接改绑，避免抢链接、破坏别人的自动化。
            if (!link.canConfigure(player)) {
                player.displayClientMessage(Component.literal("§c该链接方块已被其他玩家绑定"), true);
                return InteractionResult.CONSUME;
            }
            UUID id = UUID.randomUUID();
            CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(held);
            tag.putUUID(TAG_LINK_ID, id);
            link.bind(player.getUUID(), id, player.getGameProfile().getName(), held.getHoverName().getString());
            player.displayClientMessage(Component.translatable("message.lolipickaxe.link_bound",
                    held.getHoverName()), true);
            return InteractionResult.CONSUME;
        }

        // 空手右键或潜行右键都打开六面配置界面。
        if (held.isEmpty() || player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer serverPlayer) {
                net.neoforged.neoforge.network.NetworkHooks.openScreen(serverPlayer,
                        new SimpleMenuProvider(
                                (id, inv, p) -> new StorageLinkMenu(id, inv, pos),
                                Component.translatable("container.lolipickaxe.storage_link")), pos);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private static boolean hasStorageUpgrade(ItemStack stack) {
        return stack.getItem() instanceof LoliPickaxeItem
                || (LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) > 0
                    && Factorial.level(stack) > 0);
    }
}
