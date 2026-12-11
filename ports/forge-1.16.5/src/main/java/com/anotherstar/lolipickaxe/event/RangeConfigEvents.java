package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 右键调整范围破坏半径。
 * 潜行右键触发范围攻击；普通右键在 0..maxRange 间循环切换。
 *
 * <p>1.16.5 差异：PlayerInteractEvent 取世界用 getWorld()，玩家用 getEntity()，
 * 文本是 TranslationTextComponent，声音是原版 SoundEvents。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class RangeConfigEvents {

    private RangeConfigEvents() {
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        World level = event.getWorld();
        PlayerEntity player = event.getPlayer();
        ItemStack stack = event.getItemStack();
        if (level == null || player == null || stack == null) return;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (level.isClientSide) return;
        if (!SmallLoliPickaxeItem.hasAnyUpgrade(stack)) {
            // 没有任何升级：不提供范围/右键功能，等同于空手。
            return;
        }
        if (!Factorial.canUse(stack, player)) {
            // 非制作者不享受萝莉特效，但仍允许普通攻击，避免整个交互被吞掉。
            return;
        }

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

        // 没有范围挖掘升级/阶乘增幅时不能调整范围。
        if (max <= 0) return;
        CompoundNBT tag = stack.getTag();
        boolean has = tag != null && tag.contains(MiningEvents.TAG_RANGE);
        int current = MiningEvents.rangeOf(stack);
        int next = !has ? 1 : (current >= max ? 0 : current + 1);
        setRange(player, event.getHand(), stack, next);
        int side = 1 + 2 * next;
        player.displayClientMessage(new TranslationTextComponent(
                "smallLoliPickaxe.loliPickaxe.range",
                Integer.valueOf(side), Integer.valueOf(side), Integer.valueOf(side)), true);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundCategory.PLAYERS, 0.8F, 1.0F);
        event.setCanceled(true);
    }

    private static void setRange(PlayerEntity player, Hand hand, ItemStack stack, int range) {
        ItemStack out = stack.copy();
        out.getOrCreateTag().putInt(MiningEvents.TAG_RANGE, Math.max(0, range));
        player.setItemInHand(hand, out);
    }
}
