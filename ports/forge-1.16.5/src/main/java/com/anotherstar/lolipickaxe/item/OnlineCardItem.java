package com.anotherstar.lolipickaxe.item;

import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** 在线卡：右键打开与原版一致的图片地址配置页。 */
public class OnlineCardItem extends Item {

    public OnlineCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.anotherstar.lolipickaxe.client.ClientKeybinds.openOnlineCardConfig(stack));
        }
        return ActionResult.sidedSuccess(stack, level.isClientSide);
    }
}
