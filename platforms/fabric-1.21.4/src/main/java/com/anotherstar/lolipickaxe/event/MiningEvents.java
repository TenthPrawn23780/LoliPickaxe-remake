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

    /**
     * 挖掘区域仍以点击方块为中心；但扫描顺序以玩家为中心由近到远。
     * 这样即使达到一次性方块上限，前后左右也是均衡截断，不会只挖到面前一侧。
     */
    private static final class AreaScan {
        final ServerLevel level;
        final ServerPlayer player;
        final ItemStack stack;
        final BreakContext ctx;
        final BlockPos center;
        final BlockPos origin;
        final int range;
        final int limit;
        final int maxScan;
        int broken;
        int scanned;
        boolean truncated;
        final java.util.List<BlockPos> fluidPositions = new java.util.ArrayList<>();
        final java.util.List<FluidState> fluidStates = new java.util.ArrayList<>();

        AreaScan(ServerLevel level, ServerPlayer player, ItemStack stack, BreakContext ctx, BlockPos center, int range, int limit, int maxScan) {
            this.level = level;
            this.player = player;
            this.stack = stack;
            this.ctx = ctx;
            this.center = center;
            this.origin = new BlockPos((int) Math.floor(player.getX()), (int) Math.floor(player.getY()), (int) Math.floor(player.getZ()));
            this.range = range;
            this.limit = limit;
            this.maxScan = maxScan;
        }

        void run() {
            int maxD = range + Math.max(Math.abs(origin.getX() - center.getX()),
                    Math.max(Math.abs(origin.getY() - center.getY()), Math.abs(origin.getZ() - center.getZ())));
            if (!visit(0, 0, 0)) return;
            for (int d = 1; d <= maxD; d++) {
                for (int x = -d; x <= d; x++) {
                    for (int y = -d; y <= d; y++) {
                        if (!visit(x, y, -d) || !visit(x, y, d)) return;
                    }
                }
                for (int x = -d; x <= d; x++) {
                    for (int z = -d + 1; z <= d - 1; z++) {
                        if (!visit(x, -d, z) || !visit(x, d, z)) return;
                    }
                }
                for (int y = -d + 1; y <= d - 1; y++) {
                    for (int z = -d + 1; z <= d - 1; z++) {
                        if (!visit(-d, y, z) || !visit(d, y, z)) return;
                    }
                }
            }
        }

        private boolean visit(int sx, int sy, int sz) {
            BlockPos pos = origin.offset(sx, sy, sz);
            if (Math.abs(pos.getX() - center.getX()) > range
                    || Math.abs(pos.getY() - center.getY()) > range
                    || Math.abs(pos.getZ() - center.getZ()) > range) return true;
            if (pos.equals(center)) return true;
            if (++scanned > maxScan) {
                truncated = true;
                return false;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) return true;
            if (state.liquid()) {
                if (!ctx.canMineLiquid) return true;
                if (++broken > limit) {
                    truncated = true;
                    return false;
                }
                fluidPositions.add(pos);
                fluidStates.add(state.getFluidState());
                return true;
            }
            if (state.getDestroySpeed(level, pos) < 0 && !ctx.loli) return true;
            if (++broken > limit) {
                truncated = true;
                return false;
            }
            breakBlock(level, player, stack, pos, state, ctx);
            return true;
        }
    }

    private static void breakArea(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos center) {
        if (!LoliConfig.areaBreakEnabled) return;
        int range = Math.min(rangeOf(stack), maxRangeOf(stack));
        if (range <= 0) return;
        // 整轮范围挖掘只读一次物品状态：单件设置、自动熔炼、自动收纳、黑名单都在这里定型。
        BreakContext ctx = BreakContext.of(stack);
        int limit = Math.max(1, LoliConfig.areaBreakLimit);
        int maxScan = Math.max(200_000, limit * 8);
        AreaScan scan = new AreaScan(level, player, stack, ctx, center, range, limit, maxScan);
        scan.run();
        int broken = scan.broken;
        int scanned = scan.scanned;
        boolean truncated = scan.truncated;
        java.util.List<BlockPos> fluidPositions = scan.fluidPositions;
        java.util.List<FluidState> fluidStates = scan.fluidStates;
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

        // 首次自动收纳前必须给萝莉补建储物编号；否则数据只进内存缓存，
        // 第一次打开储物室时重新生成编号会读到空文件，之前挖到的物品就消失了。
        CompoundTag tagBefore = tagCopy(stack);
        com.anotherstar.lolipickaxe.storage.LoliStoreRepository.ensureId(stack, player.getUUID());
        boolean multi = !positions.get(0).equals(positions.get(positions.size() - 1));
        CompoundTag snapshot = null;
        if (multi) {
            CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
            snapshot = tag == null ? null : tag.copy();
        }

        List<ItemStack> left = PagedPickaxeStorage.insert(stack, drops);
        // 储物数据在外部文件里，只有物品 NBT 确实变化（例如刚补建编号）才需要同步物品。
        if (tagDiffers(stack, tagBefore)) player.getInventory().setChanged();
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
            if (tagDiffers(stack, tagBefore)) player.getInventory().setChanged();
            start = end;
        }
    }


    private static CompoundTag tagCopy(ItemStack stack) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        return tag == null ? null : tag.copy();
    }

    private static boolean tagDiffers(ItemStack stack, CompoundTag before) {
        return !java.util.Objects.equals(before, tagCopy(stack));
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
        // 与点击方块一致：液体被挖掉后同样触发一次范围挖掘。
        breakArea(player.serverLevel(), player, stack, pos);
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
