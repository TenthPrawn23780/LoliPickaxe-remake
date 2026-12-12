package com.anotherstar.lolipickaxe.block;

import com.anotherstar.lolipickaxe.menu.PasswordWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 密码工作台：右键打开密码界面。 */
public class PasswordWorkbenchBlock extends Block {

    public PasswordWorkbenchBlock(Properties props) { super(props); }

    // Forge 1.21.1：Block.use 拆成 useItemOn / useWithoutItem。
    @Override
    public net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return BlockUseCompat.toItemResult(openLegacy(state, level, pos, player));
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openLegacy(state, level, pos, player);
    }

    private InteractionResult openLegacy(BlockState state, Level level, BlockPos pos, Player player) {
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.passwordEnabled) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            MenuProvider provider = new SimpleMenuProvider(
                    (id, inv, p) -> new PasswordWorkbenchMenu(id, inv, pos),
                    Component.translatable("block.lolipickaxe.password_workbench"));
            player.openMenu(provider);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
