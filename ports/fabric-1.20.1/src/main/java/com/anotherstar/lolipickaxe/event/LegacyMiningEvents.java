package com.anotherstar.lolipickaxe.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 兼容层：旧工程里其它文件仍引用 LegacyMiningEvents 的静态 API，
 * 真实实现已搬到 {@link MiningEvents}（与主工程同名同行为）。
 */
public final class LegacyMiningEvents {

    public static final String AREA_BREAK = MiningEvents.AREA_BREAK;
    public static final String TAG_RANGE = MiningEvents.TAG_RANGE;
    public static final int MAX_SAFE_RANGE = MiningEvents.MAX_SAFE_RANGE;

    private LegacyMiningEvents() {}

    public static int rangeOf(ItemStack stack) { return MiningEvents.rangeOf(stack); }

    public static int maxRangeOf(ItemStack stack) { return MiningEvents.maxRangeOf(stack); }

    public static int configRangeCap() { return MiningEvents.configRangeCap(); }

    public static int bonusRangeOf(ItemStack stack) { return MiningEvents.bonusRangeOf(stack); }

    public static boolean isBlacklisted(ItemStack pickaxe, ItemStack drop) {
        return MiningEvents.isBlacklisted(pickaxe, drop);
    }

    public static boolean isBlacklisted(ItemStack pickaxe, BlockState state) {
        return MiningEvents.isBlacklisted(pickaxe, state);
    }

    public static void mineFluidAt(ServerPlayer player, BlockPos pos) {
        MiningEvents.mineFluidAt(player, pos);
    }

    /** 注册 Fabric 破坏方块回调：手持萝莉镐时取消原版破坏，改走萝莉镐结算。 */
    public static void init() {
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register(
                (world, player, pos, state, blockEntity) -> {
                    if (!(player instanceof ServerPlayer serverPlayer)) return true;
                    if (!(world instanceof ServerLevel level)) return true;
                    ItemStack stack = serverPlayer.getMainHandItem();
                    if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return true;
                    // 白板普通萝莉不提供任何加成，等同于空手：交回原版破坏，不能拦截。
                    if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                            && !com.anotherstar.lolipickaxe.event.HeldLoliEvents.hasAnyUpgrade(stack)) return true;
                    MiningEvents.onBreak(level, serverPlayer, pos, state);
                    return false;
                });
    }

    /** Forge LeftClickBlock 的桥接处理器。 */
    @com.anotherstar.lolipickaxe.bridge.SubscribeEvent(receiveCanceled = true)
    public static void onLeftClickBlock(com.anotherstar.lolipickaxe.bridge.PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && !com.anotherstar.lolipickaxe.event.MiningEvents.canMineLiquidPublic(stack)) return;
        BlockPos center = event.getPos();
        BlockState state = level.getBlockState(center);
        if (state.isAir()) return;
        event.setCanceled(true);
        MiningEvents.onLeftClick(level, player, center);
    }
}
