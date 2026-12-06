package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.api.ItemDataHolder;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.event.MiningEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.world.InteractionHand;

@EventBusSubscriber(modid = Constants.MODID)
public final class RangeConfigEvents {

    private RangeConfigEvents() {}

    @SubscribeEvent(receiveCanceled = true)
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (level.isClientSide()) return;
        if (!SmallLoliPickaxeItem.hasAnyUpgrade(stack)) {
            // 没有任何升级：不提供范围/右键功能，等同于空手。
            return;
        }
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(stack, player)) {
            // 非制作者不享受萝莉特效，但仍允许普通攻击，避免整个交互被吞掉。
            return;
        }

        int max = MiningEvents.maxRangeOf(stack);
        boolean hasRangeAttack = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                || LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) > 0
                || com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0;

        if (player.isSecondaryUseActive()) {
            if (!hasRangeAttack) return;
            AreaAttackEvents.areaAttack(player, stack);
            event.setResult(net.neoforged.bus.api.Event.Result.DENY);
            return;
        }

        // 没有范围挖掘升级/阶乘增幅时不能调整范围。
        if (max <= 0) return;
        CompoundTag tag = ItemDataHolder.get().tag(stack);
        boolean has = tag != null && tag.contains(MiningEvents.TAG_RANGE);
        int cur = MiningEvents.rangeOf(stack);
        int next = !has ? 1 : (cur >= max ? 0 : cur + 1);
        setRange(player, event.getHand(), stack, next);
        int side = 1 + 2 * next;
        player.displayClientMessage(Component.translatable("smallLoliPickaxe.loliPickaxe.range", side, side, side), true);
        level.playSound(null, player.blockPosition(), com.anotherstar.lolipickaxe.sound.ModSounds.LOLISUCCESS.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.0F);
        event.setResult(net.neoforged.bus.api.Event.Result.DENY);
    }

    private static void setRange(Player player, InteractionHand hand, ItemStack stack, int range) {
        ItemStack out = stack.copy();
        // 1.21.1：getOrCreateTag() -> ItemDataHolder 读-改-写。
        CompoundTag tag = ItemDataHolder.get().editableTag(out);
        tag.putInt(MiningEvents.TAG_RANGE, Math.max(0, range));
        ItemDataHolder.get().setTag(out, tag);
        player.setItemInHand(hand, out);
    }
}
