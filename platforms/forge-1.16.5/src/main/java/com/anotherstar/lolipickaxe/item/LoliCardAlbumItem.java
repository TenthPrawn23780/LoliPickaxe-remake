package com.anotherstar.lolipickaxe.item;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.text.StringTextComponent;

/** 萝莉卡册：右键打开整组卡图浏览。 */
public class LoliCardAlbumItem extends Item {

    public LoliCardAlbumItem(Properties properties) {
        super(properties);
    }

    public static String group(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        if (tag != null && !tag.getString("PictureGroup").isEmpty()) return tag.getString("PictureGroup");
        List<String> groups = LoliCards.groups();
        return groups.isEmpty() ? "" : groups.get(0);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (level.isRemote) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.anotherstar.lolipickaxe.client.LoliCardScreens.openAlbum(stack));
        }
        return ActionResult.resultSuccess(stack);
    }

    @Override
    public void addInformation(ItemStack stack, World level, List<ITextComponent> tooltip, ITooltipFlag flag) {
        String group = group(stack);
        if (!group.isEmpty()) tooltip.add(new StringTextComponent(group));
    }
}
