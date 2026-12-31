package com.anotherstar.lolipickaxe.item;

import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** 退散道具：对可退散萝莉使用即令其消散。 */
public class LoliDispersalItem extends Item implements DispersibleLoli {

    public LoliDispersalItem(Properties props) { super(props); }

    @Override
    public net.minecraft.util.ActionResultType itemInteractionForEntity(ItemStack stack, PlayerEntity player, LivingEntity target, Hand hand) {
        if (player.world.isRemote) return net.minecraft.util.ActionResultType.SUCCESS;
        if (DispersibleLoli.tryDisperse(target, player.world, player, stack)) {
            stack.shrink(1);
            return net.minecraft.util.ActionResultType.CONSUME;
        }
        return net.minecraft.util.ActionResultType.PASS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!level.isRemote) {
            level.playSound(null, player.getPosition(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.6F, 1.4F);
        }
        return ActionResult.resultSuccess(stack);
    }

    @Override
    public boolean disperse(World level, PlayerEntity player, ItemStack stack) {
        return false;
    }
}
