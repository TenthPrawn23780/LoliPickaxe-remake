package com.anotherstar.lolipickaxe.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** 在线卡：右键打开与原版一致的图片地址配置页。 */
public class OnlineCardItem extends Item {

    public OnlineCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.anotherstar.lolipickaxe.client.ClientKeybinds.openOnlineCardConfig(stack));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
