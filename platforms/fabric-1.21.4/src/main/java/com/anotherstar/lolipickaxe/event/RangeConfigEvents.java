package com.anotherstar.lolipickaxe.event;

import net.minecraft.nbt.CompoundTag;
import com.anotherstar.lolipickaxe.bridge.PlayerInteractEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 右键切换挖掘范围 / 潜行范围攻击（主工程 event/RangeConfigEvents 的 Fabric 对应实现）。 */
public final class RangeConfigEvents {

    private RangeConfigEvents() {}

    @SubscribeEvent(receiveCanceled = true)
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (level.isClientSide()) return;
        if (!HeldLoliEvents.hasAnyUpgrade(stack)) return;
        if (!Factorial.canUse(stack, player)) return;

        int max = MiningEvents.maxRangeOf(stack);
        boolean hasRangeAttack = stack.getItem() instanceof LoliPickaxeItem
                || LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) > 0
                || Factorial.level(stack) > 0;

        if (player.isSecondaryUseActive()) {
            if (!hasRangeAttack) return;
            AreaAttackEvents.areaAttack(player, stack);
            event.setCanceled(true);
            return;
        }

        if (max <= 0) return;
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        boolean has = tag != null && tag.contains(MiningEvents.TAG_RANGE);
        int cur = MiningEvents.rangeOf(stack);
        int next = !has ? 1 : (cur >= max ? 0 : cur + 1);
        setRange(player, event.getHand(), stack, next);
        int side = 1 + 2 * next;
        player.displayClientMessage(Component.translatable("smallLoliPickaxe.loliPickaxe.range", side, side, side), true);
        level.playSound(null, player.blockPosition(),
                com.anotherstar.lolipickaxe.sound.ModSounds.LOLISUCCESS.get(),
                SoundSource.PLAYERS, 0.8F, 1.0F);
        event.setCanceled(true);
    }

    private static void setRange(Player player, InteractionHand hand, ItemStack stack, int range) {
        ItemStack out = stack.copy();
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(out);
        tag.putInt(MiningEvents.TAG_RANGE, Math.max(0, range));
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(out, tag);
        player.setItemInHand(hand, out);
    }
}
