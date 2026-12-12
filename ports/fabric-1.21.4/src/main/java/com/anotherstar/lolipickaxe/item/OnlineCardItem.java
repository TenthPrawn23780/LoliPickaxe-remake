package com.anotherstar.lolipickaxe.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 在线卡：右键打开与原版一致的图片地址配置页。 */
public class OnlineCardItem extends Item {

    public OnlineCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) { com.anotherstar.lolipickaxe.client.ClientKeybinds.openOnlineCardConfig(stack); }
        return (level.isClientSide ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER);
    }
}
