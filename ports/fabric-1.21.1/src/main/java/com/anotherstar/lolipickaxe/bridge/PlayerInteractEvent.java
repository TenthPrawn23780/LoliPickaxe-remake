package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 玩家交互事件，嵌套类与 Forge 对齐。 */
public class PlayerInteractEvent extends Event {

    private final Player entity;
    private final InteractionHand hand;
    private final Level level;
    private final ItemStack itemStack;
    private final BlockPos pos;
    private InteractionResult cancellationResult = InteractionResult.PASS;

    protected PlayerInteractEvent(Player entity, InteractionHand hand, Level level, ItemStack itemStack, BlockPos pos) {
        this.entity = entity;
        this.hand = hand;
        this.level = level;
        this.itemStack = itemStack;
        this.pos = pos;
    }

    public Player getEntity() { return entity; }
    public InteractionHand getHand() { return hand; }
    public Level getLevel() { return level; }
    public ItemStack getItemStack() { return itemStack; }
    public BlockPos getPos() { return pos; }
    public void setCancellationResult(InteractionResult result) { this.cancellationResult = result; }
    public InteractionResult getCancellationResult() { return cancellationResult; }

    public static class RightClickItem extends PlayerInteractEvent {
        public RightClickItem(Player player, InteractionHand hand, ItemStack stack) {
            super(player, hand, player.level(), stack, BlockPos.ZERO);
        }
    }

    public static class LeftClickBlock extends PlayerInteractEvent {
        public LeftClickBlock(Player player, InteractionHand hand, BlockPos pos, ItemStack stack) {
            super(player, hand, player.level(), stack, pos);
        }
    }

    public static class EntityInteract extends PlayerInteractEvent {
        private final Entity target;

        public EntityInteract(Player player, InteractionHand hand, Entity target, ItemStack stack) {
            super(player, hand, player.level(), stack, BlockPos.ZERO);
            this.target = target;
        }

        public Entity getTarget() { return target; }
    }

    public static class EntityInteractSpecific extends EntityInteract {
        public EntityInteractSpecific(Player player, InteractionHand hand, Entity target, ItemStack stack) {
            super(player, hand, target, stack);
        }
    }
}
