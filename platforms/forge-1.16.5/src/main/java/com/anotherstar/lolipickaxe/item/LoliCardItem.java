package com.anotherstar.lolipickaxe.item;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;
import java.util.Random;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.text.StringTextComponent;

/** 萝莉卡：右键查看卡面，首次获得时随机分配一张原版卡图。 */
public class LoliCardItem extends Item {

    public LoliCardItem(Properties properties) {
        super(properties);
    }

    public static String picture(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        return tag == null ? "" : tag.getString("picture");
    }

    @Override
    public void inventoryTick(ItemStack stack, World level, Entity entity, int slot, boolean selected) {
        if (!level.isRemote || !picture(stack).isEmpty()) return;
        List<LoliCards.Card> cards = LoliCards.cards();
        if (cards.isEmpty()) return;
        String id = cards.get(new Random().nextInt(cards.size())).id();
        stack.getOrCreateTag().putString("picture", id);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (level.isRemote) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.anotherstar.lolipickaxe.client.LoliCardScreens.openCard(stack));
        }
        return ActionResult.resultSuccess(stack);
    }

    @Override
    public void addInformation(ItemStack stack, World level, List<ITextComponent> tooltip, ITooltipFlag flag) {
        String id = picture(stack);
        if (!id.isEmpty()) tooltip.add(new StringTextComponent(LoliCards.byId(id).display()));
    }
}
