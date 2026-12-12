package com.anotherstar.lolipickaxe.block;

import com.anotherstar.lolipickaxe.menu.PasswordWorkbenchMenu;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResultType;
import net.minecraft.inventory.container.INamedContainerProvider;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;

/** 密码工作台：右键打开密码界面。 */
public class PasswordWorkbenchBlock extends Block {

    public PasswordWorkbenchBlock(AbstractBlock.Properties props) { super(props); }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.passwordEnabled) {
            return ActionResultType.FAIL;
        }
        if (!level.isRemote) {
            INamedContainerProvider provider = new SimpleNamedContainerProvider(
                    (id, inv, p) -> new PasswordWorkbenchMenu(id, inv, pos),
                    new TranslationTextComponent("block.lolipickaxe.password_workbench"));
            player.openContainer(provider);
        }
        return ActionResultType.func_233537_a_(level.isRemote);
    }
}
