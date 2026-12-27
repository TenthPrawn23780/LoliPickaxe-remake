package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.config.LegacyLoliSettings;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 挖掘拦截与范围破坏（主工程 event/MiningEvents 的 Fabric 对应实现）。
 *
 * <p>整轮范围挖掘只读一次物品状态（BreakContext），掉落物整批只写一次储物室 NBT；
 * 溢出时回滚快照后逐格重放，与单格破坏行为完全一致。</p>
 */
public final class MiningEvents {

    public static final String AREA_BREAK = "LoliAreaBreak";
    public static final String TAG_RANGE = "LoliCurrentDiggingRange";
    public static final int MAX_SAFE_RANGE = 512;

    private MiningEvents() {}

    public static int rangeOf(ItemStack stack) {
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag != null && tag.contains(TAG_RANGE)) return Math.max(0, tag.getInt(TAG_RANGE));
        return 1;
    }

    /** 挖掘半径：按边长换算，最小半径 0，最大 11。 */
    public static int configRangeCap() {
        int side = Math.max(1, LoliConfig.maxRange);
        int radius = (side - 1) / 2;
        return Math.max(0, Math.min(radius, 11));
    }

    public static int bonusRangeOf(ItemStack stack) {
        int base;
        if (Factorial.level(stack) > 0) {
            double value = (Factorial.digRange(stack) - 1.0D) / 2.0D;
            base = Factorial.toInt(value);
        } else {
            base = LoliValues.maxRange(LoliPickaxeLevels.get(stack, UpgradeType.EMERALD));
        }
        return Math.max(0, base);
    }

    public static int maxRangeOf(ItemStack stack) {
        // 氪金萝莉无上限；普通萝莉的上限就是阶乘/绿宝石加成后的范围。
        if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return Integer.MAX_VALUE;
        return bonusRangeOf(stack);
    }

    /** Forge BreakEvent 的 Fabric 对应：由 PlayerBlockBreakEvents.BEFORE 调用。 */
    public static void onBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        // 只有氪金萝莉、阶乘集合或铁升级（挖掘速度）才接管原版破坏；
        // 仅装其它升级时挖掘速度仍为 1.0F，必须交回原版，避免“没有挖掘升级却瞬间挖方块”。
        if (!(stack.getItem() instanceof LoliPickaxeItem)
                && com.anotherstar.lolipickaxe.core.Factorial.level(stack) <= 0
                && com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(stack,
                        com.anotherstar.lolipickaxe.item.UpgradeType.IRON) <= 0
                && com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(stack,
                        com.anotherstar.lolipickaxe.item.UpgradeType.EMERALD) <= 0) return;
        breakBlock(level, player, stack, pos, state);
        breakArea(level, player, stack, pos);
    }

    /** 原版无法破坏的方块（基岩等）：左键直接结算。 */
    public static void onLeftClick(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof LoliPickaxeItem) && !canMineLiquid(stack)) return;
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return;
        // 普通萝莉的三级挖掘等级只处理液体与负硬度方块（基岩）；普通方块交回原版/onBreak 按挖掘速度处理。
        if (!(stack.getItem() instanceof LoliPickaxeItem)
                && !state.liquid()
                && state.getDestroySpeed(level, pos) >= 0) return;
        breakBlock(level, player, stack, pos, state);
        breakArea(level, player, stack, pos);
    }

    private static void breakArea(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos center) {
        if (!LoliConfig.areaBreakEnabled) return;
        int range = Math.min(rangeOf(stack), maxRangeOf(stack));
        if (range <= 0) return;
        BreakContext ctx = BreakContext.of(stack);

        int broken = 0;
        int scanned = 0;
        int limit = Math.max(1, LoliConfig.areaBreakLimit);
        int maxScan = Math.max(200_000, limit * 8);
        boolean truncated = false;
        List<BlockPos> fluidPositions = new ArrayList<>();
        List<FluidState> fluidStates = new ArrayList<>();
        scan:
        for (int dx = -range; dx <= range; dx++) {
            for (int dy = -range; dy <= range; dy++) {
                for (int dz = -range; dz <= range; dz++) {
                    if (++scanned > maxScan) {
                        truncated = true;
                        break scan;
                    }
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (state.liquid()) {
                        if (!ctx.canMineLiquid) continue;
                        if (++broken > limit) {
                            truncated = true;
                            break scan;
                        }
                        fluidPositions.add(pos);
                        fluidStates.add(state.getFluidState());
                        continue;
                    }
                    if (state.getDestroySpeed(level, pos) < 0 && !ctx.loli) continue;
                    if (++broken > limit) {
                        truncated = true;
                        break scan;
                    }
                    breakBlock(level, player, stack, pos, state, ctx);
                }
            }
        }
        flushBatch(level, player, stack, ctx);
        if (truncated) return;
        for (int i = 0; i < fluidPositions.size(); i++) {
            BlockPos pos = fluidPositions.get(i);
            FluidState fluidState = fluidStates.get(i);
            boolean source = fluidState.isSource();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            if (source) {
                insertFluid(stack, fluidState.getType(), 1000);
            }
        }
    }

    public static void breakBlock(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos pos, BlockState state) {
        if (state.isAir()) return;
        if (state.liquid()) {
            if (canMineLiquid(stack)) breakFluid(level, pos, state, stack);
            return;
        }
        BreakContext ctx = BreakContext.of(stack);
        breakBlock(level, player, stack, pos, state, ctx);
        flushBatch(level, player, stack, ctx);
    }

    private static void breakBlock(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos pos,
                                   BlockState state, BreakContext ctx) {
        if (state.isAir()) return;
        if (state.liquid()) {
            if (ctx.canMineLiquid) breakFluid(level, pos, state, stack);
            return;
        }
        List<ItemStack> output = collectOutput(level, player, pos, state, ctx);
        if (output.isEmpty()) return;
        for (ItemStack drop : output) {
            ctx.pendingDrops.add(drop);
            ctx.pendingPositions.add(pos);
        }
    }

    private static List<ItemStack> collectOutput(ServerLevel level, ServerPlayer player, BlockPos pos,
                                                 BlockState state, BreakContext ctx) {
        BlockEntity be = level.getBlockEntity(pos);
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, level, pos, be, player, ctx.tool));
        if (drops.isEmpty() && LoliConfig.loliPickaxeMandatoryDrop) {
            drops.add(new ItemStack(state.getBlock()));
        }
        level.removeBlock(pos, false);
        if (player.isCreative() && !(ctx.loli && LoliConfig.loliPickaxeMandatoryDrop)) return List.of();

        List<ItemStack> output = new ArrayList<>(drops.size());
        for (ItemStack drop : drops) {
            if (drop.isEmpty() || ctx.isBlacklisted(drop)) continue;
            ItemStack out = ctx.smelt ? CommonEvents.smelt(level, drop) : ItemStack.EMPTY;
            output.add(out.isEmpty() ? drop : out);
        }
        return output;
    }

    private static void flushBatch(ServerLevel level, ServerPlayer player, ItemStack stack, BreakContext ctx) {
        List<ItemStack> drops = ctx.pendingDrops;
        List<BlockPos> positions = ctx.pendingPositions;
        if (drops.isEmpty()) return;

        if (!ctx.auto) {
            for (int i = 0; i < drops.size(); i++) {
                Block.popResource(level, positions.get(i), drops.get(i));
            }
            return;
        }

        boolean multi = !positions.get(0).equals(positions.get(positions.size() - 1));
        CompoundTag snapshot = null;
        if (multi) {
            CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
            snapshot = tag == null ? null : tag.copy();
        }

        List<ItemStack> left = PagedPickaxeStorage.insert(stack, drops);
        player.getInventory().setChanged();
        if (left.isEmpty()) return;

        if (!multi) {
            BlockPos pos = positions.get(0);
            for (ItemStack rest : left) {
                Block.popResource(level, pos, rest);
            }
            return;
        }

        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, snapshot);
        int start = 0;
        while (start < drops.size()) {
            BlockPos pos = positions.get(start);
            int end = start + 1;
            while (end < drops.size() && positions.get(end).equals(pos)) end++;
            List<ItemStack> rest = PagedPickaxeStorage.insert(stack, drops.subList(start, end));
            for (ItemStack item : rest) {
                Block.popResource(level, pos, item);
            }
            player.getInventory().setChanged();
            start = end;
        }
    }

    private static final class BreakContext {
        private final boolean loli;
        private final boolean smelt;
        private final boolean auto;
        private final Set<String> blacklist;
        private final ItemStack tool;
        private final boolean canMineLiquid;
        private final List<ItemStack> pendingDrops = new ArrayList<>();
        private final List<BlockPos> pendingPositions = new ArrayList<>();

        private BreakContext(boolean loli, boolean smelt, boolean auto, Set<String> blacklist,
                             ItemStack tool, boolean canMineLiquid) {
            this.loli = loli;
            this.smelt = smelt;
            this.auto = auto;
            this.blacklist = blacklist;
            this.tool = tool;
            this.canMineLiquid = canMineLiquid;
        }

        private static BreakContext of(ItemStack stack) {
            LegacyLoliSettings settings = LegacyLoliSettings.read(stack);
            boolean loli = stack.getItem() instanceof LoliPickaxeItem;
            boolean smelt = CommonEvents.hasAutoFurnace(stack) && (loli || settings.autoFurnace);
            boolean auto = loli ? LoliConfig.loliPickaxeAutoAccept
                    : settings.autoStore && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) > 0;
            return new BreakContext(loli, smelt, auto, blacklistOf(stack), stack.copy(), canMineLiquid(stack));
        }

        private boolean isBlacklisted(ItemStack drop) {
            if (blacklist.isEmpty()) return false;
            return blacklist.contains(BuiltInRegistries.ITEM.getKey(drop.getItem()).toString());
        }
    }

    private static Set<String> blacklistOf(ItemStack pickaxe) {
        if (!LoliConfig.blacklistEnabled) return Set.of();
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null || !tag.contains(LoliPickaxeLevels.TAG_BLACKLIST)) return Set.of();
        var list = tag.getList(LoliPickaxeLevels.TAG_BLACKLIST, 10);
        if (list.isEmpty()) return Set.of();
        Set<String> names = new HashSet<>(Math.max(4, list.size() * 2));
        for (int i = 0; i < list.size(); i++) {
            String name = list.getCompound(i).getString("Name");
            if (!name.isEmpty()) names.add(name);
        }
        return names.isEmpty() ? Set.of() : names;
    }

    public static boolean canMineLiquidPublic(ItemStack stack) {
        return canMineLiquid(stack);
    }

    private static boolean canMineLiquid(ItemStack stack) {
        return stack.getItem() instanceof LoliPickaxeItem
                || LoliPickaxeLevels.get(stack, UpgradeType.DIAMOND) >= 3;
    }

    private static void breakFluid(ServerLevel level, BlockPos pos, BlockState state, ItemStack stack) {
        FluidState fluidState = state.getFluidState();
        if (fluidState.isEmpty()) return;
        Fluid fluid = fluidState.getType();
        boolean source = fluidState.isSource();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        if (!source) return;
        if (!level.getFluidState(pos).isEmpty()) return;
        insertFluid(stack, fluid, 1000);
    }

    /** 液体存储降级：loli-fabric 没有 LoliFluidStorage，用物品 NBT 等价实现（主工程语义）。 */
    private static void insertFluid(ItemStack stack, Fluid fluid, int amount) {
        if (stack == null || stack.isEmpty() || fluid == null) return;
        String id = BuiltInRegistries.FLUID.getKey(fluid).toString();
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        net.minecraft.nbt.ListTag list = tag.getList("LoliFluids", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (id.equals(entry.getString("Fluid"))) {
                try {
                    BigInteger current = new BigInteger(entry.getString("Amount"));
                    entry.putString("Amount", current.add(BigInteger.valueOf(amount)).toString());
                } catch (Exception ignored) {
                    entry.putString("Amount", String.valueOf(amount));
                }
                tag.put("LoliFluids", list);
                com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
                return;
            }
        }
        CompoundTag entry = new CompoundTag();
        entry.putString("Fluid", id);
        entry.putString("Amount", String.valueOf(amount));
        list.add(entry);
        tag.put("LoliFluids", list);
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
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

    public static boolean isBlacklisted(ItemStack pickaxe, BlockState state) {
        return blacklisted(pickaxe, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }

    public static boolean isBlacklisted(ItemStack pickaxe, ItemStack drop) {
        return blacklisted(pickaxe, BuiltInRegistries.ITEM.getKey(drop.getItem()).toString());
    }

    private static boolean blacklisted(ItemStack pickaxe, String name) {
        if (!LoliConfig.blacklistEnabled) return false;
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null || !tag.contains(LoliPickaxeLevels.TAG_BLACKLIST)) return false;
        var list = tag.getList(LoliPickaxeLevels.TAG_BLACKLIST, 10);
        for (int i = 0; i < list.size(); i++) {
            if (name.equals(list.getCompound(i).getString("Name"))) return true;
        }
        return false;
    }
}
