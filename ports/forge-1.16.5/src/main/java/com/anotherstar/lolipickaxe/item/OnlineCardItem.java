package com.anotherstar.lolipickaxe.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * 在线卡：物品上保存图片地址（NBT {@code ImageUrl}），地址由 {@code UpdateCardUrlPacket} 写入。
 *
 * <p>1.16.5 的卡片配置界面尚未接入（1.20.1 由客户端 Screen 完成），
 * 这里先在服务端把当前地址回显给玩家，保证右键有确定行为。</p>
 */
public class OnlineCardItem extends Item {

    public static final String TAG_URL = "ImageUrl";

    public OnlineCardItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!world.isClientSide) {
            String url = stack.getTag() == null ? "" : stack.getTag().getString(TAG_URL);
            player.displayClientMessage(
                    new TranslationTextComponent("message.lolipickaxe.card_url", url), false);
        }
        return ActionResult.success(stack);
    }
}
