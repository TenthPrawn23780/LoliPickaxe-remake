package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

import java.util.List;

/** 实体清理道具：清除附近残留/异常的萝莉实体。 */
public class BugEntityClearItem extends Item {

    /** 单次清理半径与 {@code ForceEntityCleanupPacket} 保持一致的量级。 */
    public static final double RADIUS = 64.0D;

    public BugEntityClearItem(Item.Properties props) {
        super(props);
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!world.isClientSide) {
            int removed = 0;
            List<LoliEntity> entities = world.getEntitiesOfClass(LoliEntity.class,
                    new AxisAlignedBB(player.blockPosition()).inflate(RADIUS),
                    entity -> entity.isBugged());
            for (LoliEntity entity : entities) {
                entity.remove();
                removed++;
            }
            world.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP,
                    SoundCategory.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(new TranslationTextComponent(
                    "message.lolipickaxe.bug_clear", Integer.valueOf(removed)), true);
        }
        return ActionResult.success(stack);
    }
}
