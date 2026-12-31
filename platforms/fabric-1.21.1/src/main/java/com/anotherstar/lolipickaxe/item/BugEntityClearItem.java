package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** 实体清理道具：清除附近残留/异常的萝莉实体。 */
public class BugEntityClearItem extends Item {

    public BugEntityClearItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            int removed = 0;
            for (LoliEntity e : level.getEntitiesOfClass(LoliEntity.class, new AABB(player.blockPosition()).inflate(64))) {
                if (e.isBugged()) { e.discard(); removed++; }
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.lolipickaxe.bug_clear", removed), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
