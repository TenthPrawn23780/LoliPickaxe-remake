package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.util.math.AxisAlignedBB;

/** 实体清理道具：清除附近残留/异常的萝莉实体。 */
public class BugEntityClearItem extends Item {

    public BugEntityClearItem(Properties props) { super(props); }

    @Override
    public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isRemote) {
            int removed = 0;
            for (LoliEntity e : level.getEntitiesWithinAABB(LoliEntity.class, new AxisAlignedBB(player.getPosition()).inflate(64))) {
                if (e.isBugged()) { e.remove(); removed++; }
            }
            level.playSound(null, player.getPosition(), SoundEvents.ITEM_PICKUP, SoundCategory.PLAYERS, 1.0F, 1.0F);
            player.sendStatusMessage(net.minecraft.util.text.ITextnew TranslationTextComponent("message.lolipickaxe.bug_clear", removed), true);
        }
        return ActionResult.sidedSuccess(stack, level.isRemote);
    }
}
