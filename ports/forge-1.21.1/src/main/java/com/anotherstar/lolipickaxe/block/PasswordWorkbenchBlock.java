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

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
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
