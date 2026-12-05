package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import com.anotherstar.lolipickaxe.core.Factorial;

/** 挖掘拦截与范围破坏（对齐原版 DestroyBedrockEvent：瞬时破坏、自动收纳、黑名单、自动熔炼）。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class MiningEvents {

    public static final String AREA_BREAK = "LoliAreaBreak";
    public static final String TAG_RANGE = "LoliCurrentDiggingRange";
    /** 范围破坏半径上限：按需求放宽到 512（实际扫描另行限次，避免卡死）。 */
    public static final int MAX_SAFE_RANGE = 512;

    private MiningEvents() {}

    /** 挖掘半径：原版默认 1（3×3×3），右键在 0..maxRange 间循环。 */
    public static int rangeOf(ItemStack stack) {
        var tag = stack.getTag();
        if (tag != null && tag.contains(TAG_RANGE)) return Math.max(0, tag.getInt(TAG_RANGE));
        return 1;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        // 没有任何升级的普通萝莉不提供挖矿/范围破坏，等同于空手。
        if (!(stack.getItem() instanceof LoliPickaxeItem) && !SmallLoliPickaxeItem.hasAnyUpgrade(stack)) return;

        event.setCanceled(true);
        BlockPos center = event.getPos();
        breakBlock(level, player, stack, center, level.getBlockState(center));
        breakArea(level, player, stack, center);
    }

    /**
     * 原版无法破坏的方块（基岩等，硬度为 -1）不会触发 BreakEvent。
     * 氪金萝莉直接拦截左键，手动结算。
     */
    @SubscribeEvent(receiveCanceled = true)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ItemStack stack = player.getMainHandItem();
        // 氪金萝莉无条件破坏；普通萝莉在三级挖掘等级后也能直接挖液体。
        if (!(stack.getItem() instanceof LoliPickaxeItem) && !canMineLiquid(stack)) return;
        BlockPos center = event.getPos();
        BlockState state = level.getBlockState(center);
        if (state.isAir()) return;
        // 氪金萝莉：只要开始挖掘就立刻破坏，不看挖掘速度与硬度，也不受其他模组拦截影响。

        event.setCanceled(true);
        breakBlock(level, player, stack, center, state);
        breakArea(level, player, stack, center);
    }

    private static void breakArea(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos center) {
        if (!LoliConfig.areaBreakEnabled) return;
        int range = Math.min(rangeOf(stack), maxRangeOf(stack));
        if (range <= 0) return;
        boolean loli = stack.getItem() instanceof LoliPickaxeItem;

        int broken = 0;
        int scanned = 0;
        int limit = Math.max(1, LoliConfig.areaBreakLimit);
        java.util.List<BlockPos> fluidPositions = new java.util.ArrayList<>();
        java.util.List<FluidState> fluidStates = new java.util.ArrayList<>();
        // 半径可达 512，方体体积过亿；限制扫描次数，避免一次点击把主线程卡死。
        int maxScan = Math.max(200_000, limit * 8);
        for (int dx = -range; dx <= range; dx++) {
            for (int dy = -range; dy <= range; dy++) {
                for (int dz = -range; dz <= range; dz++) {
                    if (++scanned > maxScan) return;
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (state.liquid()) {
                        if (!canMineLiquid(stack)) continue;
                        if (++broken > limit) return;
                        // 先记录，扫描完统一移除，避免一边移除一边流动导致重复计数。
                        fluidPositions.add(pos);
                        fluidStates.add(state.getFluidState());
                        continue;
                    }
                    if (state.getDestroySpeed(level, pos) < 0 && !loli) continue;
                    // 只统计真正要破坏的方块；空气不计入上限，避免大范围时提前退出。
                    if (++broken > limit) return;
                    breakBlock(level, player, stack, pos, state);
                }
            }
        }
        for (int i = 0; i < fluidPositions.size(); i++) {
            BlockPos pos = fluidPositions.get(i);
            FluidState fluidState = fluidStates.get(i);
            boolean source = fluidState.isSource();
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            if (source) {
                LoliFluidStorage.insert(stack, new FluidStack(fluidState.getType(), 1000),
                        java.math.BigInteger.valueOf(1000));
            }
        }
    }

    /** 单格结算：原版顺序为 掉落 → 黑名单 → 自动熔炼 → 自动收纳，收纳失败才掉出。 */
    public static void breakBlock(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos pos, BlockState state) {
        if (state.isAir()) return;
        if (state.liquid()) {
            if (canMineLiquid(stack)) breakFluid(level, pos, state, stack);
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        List<ItemStack> drops = new ArrayList<>(net.minecraft.world.level.block.Block.getDrops(
                state, level, pos, be, player, stack.copy()));
        if (drops.isEmpty() && LoliConfig.loliPickaxeMandatoryDrop) {
            drops.add(new ItemStack(state.getBlock()));
        }
        level.removeBlock(pos, false);
        boolean loli = stack.getItem() instanceof LoliPickaxeItem;
        // 创造模式默认不掉落；氪金萝莉开启强制掉落后仍按规则掉落。
        if (player.isCreative() && !(loli && LoliConfig.loliPickaxeMandatoryDrop)) return;

        com.anotherstar.lolipickaxe.config.LegacyLoliSettings settings =
                com.anotherstar.lolipickaxe.config.LegacyLoliSettings.read(stack);
        boolean smelt = CommonEvents.hasAutoFurnace(stack) && (loli || settings.autoFurnace);
        boolean auto = loli ? LoliConfig.loliPickaxeAutoAccept
                : settings.autoStore && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) > 0;
        List<ItemStack> output = new ArrayList<>();
        for (ItemStack drop : drops) {
            if (drop.isEmpty() || isBlacklisted(stack, drop)) continue;
            ItemStack out = smelt ? CommonEvents.smelt(level, drop) : ItemStack.EMPTY;
            output.add(out.isEmpty() ? drop : out);
        }
        if (output.isEmpty()) return;

        if (auto) {
            List<ItemStack> left = PagedPickaxeStorage.insert(stack, output);
            for (ItemStack rest : left) {
                net.minecraft.world.level.block.Block.popResource(level, pos, rest);
            }
            player.getInventory().setChanged();
        } else {
            for (ItemStack drop : output) {
                net.minecraft.world.level.block.Block.popResource(level, pos, drop);
            }
        }
    }

    private static boolean canMineLiquid(ItemStack stack) {
        return stack.getItem() instanceof LoliPickaxeItem
                || LoliPickaxeLevels.get(stack, UpgradeType.DIAMOND) >= 3;
    }

    /**
     * 三级挖掘等级起：只有完整液体源才计入 1000mB。
     * 流动液体（不完整）直接移除，但不给任何 mB，避免把流动水刷成完整液体。
     */
    private static void breakFluid(ServerLevel level, BlockPos pos, BlockState state, ItemStack stack) {
        FluidState fluidState = state.getFluidState();
        if (fluidState.isEmpty()) return;
        net.minecraft.world.level.material.Fluid fluid = fluidState.getType();
        boolean source = fluidState.isSource();
        // 正常邻居更新：挖掉液体后周围水会按原版流动，不会留下悬空液体。
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        if (!source) return;
        if (!level.getFluidState(pos).isEmpty()) return;
        LoliFluidStorage.insert(stack, new FluidStack(fluid, 1000), java.math.BigInteger.valueOf(1000));
    }

    /** 网络入口：客户端准星对准液体左键时调用。 */
    public static void mineFluidAt(ServerPlayer player, BlockPos pos) {
        if (player == null || pos == null) return;
        ItemStack stack = player.getMainHandItem();
        if (!canMineLiquid(stack)) return;
        if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
        BlockState state = player.serverLevel().getBlockState(pos);
        if (!state.liquid()) return;
        breakFluid(player.serverLevel(), pos, state, stack);
    }

    /** 黑名单：命中方块则不掉落。 */
    public static boolean isBlacklisted(ItemStack pickaxe, BlockState state) {
        return blacklisted(pickaxe,
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }

    /** 黑名单：命中掉落物则忽略。 */
    public static boolean isBlacklisted(ItemStack pickaxe, ItemStack drop) {
        return blacklisted(pickaxe,
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(drop.getItem()).toString());
    }

    private static boolean blacklisted(ItemStack pickaxe, String name) {
        if (!LoliConfig.blacklistEnabled) return false;
        var tag = pickaxe.getTag();
        if (tag == null || !tag.contains(LoliPickaxeLevels.TAG_BLACKLIST)) return false;
        var list = tag.getList(LoliPickaxeLevels.TAG_BLACKLIST, 10);
        for (int i = 0; i < list.size(); i++) {
            if (name.equals(list.getCompound(i).getString("Name"))) return true;
        }
        return false;
    }

    /**
     * 升级/阶乘提供的半径。
     * 配置项 maxRange 按“边长”理解：23 表示 23×23×23，即半径 11。
     * 配置为 1 时半径为 0，也就是 1×1×1，用于在加成之后再做一次限制。
     */
    public static int bonusRangeOf(ItemStack stack) {
        int base;
        if (com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0) {
            double value = (com.anotherstar.lolipickaxe.core.Factorial.digRange(stack) - 1.0D) / 2.0D;
            base = com.anotherstar.lolipickaxe.core.Factorial.toInt(value);
        } else {
            base = LoliValues.maxRange(LoliPickaxeLevels.get(stack, UpgradeType.EMERALD));
        }
        return Math.max(0, Math.min(base, MAX_SAFE_RANGE));
    }

    /** 配置的半径上限：按边长换算，最小 0，最大 11（23×23×23）。 */
    public static int configRangeCap() {
        int side = Math.max(1, LoliConfig.maxRange);
        int radius = (side - 1) / 2;
        return Math.max(0, Math.min(radius, 11));
    }

    /** 最终可用半径：加成后的范围再受配置限制。 */
    public static int maxRangeOf(ItemStack stack) {
        return Math.min(bonusRangeOf(stack), configRangeCap());
    }
}
