package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.block.BlockState;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import net.minecraft.fluid.FluidState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.minecraft.nbt.CompoundNBT;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.nbt.ListNBT;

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
        CompoundNBT tag = stack.getTag();
        if (tag != null && tag.contains(TAG_RANGE)) return Math.max(0, tag.getInt(TAG_RANGE));
        return 1;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.getWorld();
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        // 没有任何升级的普通萝莉不提供挖矿/范围破坏，等同于空手。
        // 只有氪金萝莉、阶乘集合或铁升级（挖掘速度）才接管原版破坏；
        // 仅装其它升级时挖掘速度仍为 1.0F，必须交回原版，避免“没有挖掘升级却瞬间挖方块”。
        if (!(stack.getItem() instanceof LoliPickaxeItem)
                && com.anotherstar.lolipickaxe.core.Factorial.level(stack) <= 0
                && com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(stack,
                        com.anotherstar.lolipickaxe.item.UpgradeType.IRON) <= 0
                && com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(stack,
                        com.anotherstar.lolipickaxe.item.UpgradeType.EMERALD) <= 0) return;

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
        if (event.getWorld().isRemote) return;
        if (event.getHand() != Hand.MAIN_HAND) return;
        if (!(event.getEntityLiving() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getEntityLiving();
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.getWorld();
        ItemStack stack = player.getHeldItemMainhand();
        // 氪金萝莉无条件破坏；普通萝莉在三级挖掘等级后只处理液体与负硬度方块（基岩）。
        if (!(stack.getItem() instanceof LoliPickaxeItem) && !canMineLiquid(stack)) return;
        BlockPos center = event.getPos();
        BlockState state = level.getBlockState(center);
        if (state.isAir()) return;
        if (!(stack.getItem() instanceof LoliPickaxeItem)
                && !state.getMaterial().isLiquid()
                && state.getBlockHardness(level, center) >= 0) return;
        // 氪金萝莉：只要开始挖掘就立刻破坏，不看挖掘速度与硬度，也不受其他模组拦截影响。

        event.setCanceled(true);
        breakBlock(level, player, stack, center, state);
        breakArea(level, player, stack, center);
    }

    /**
     * 挖掘区域仍以点击方块为中心；但扫描顺序以玩家为中心由近到远。
     * 这样即使达到一次性方块上限，前后左右也是均衡截断，不会只挖到面前一侧。
     */
    private static final class AreaScan {
        final ServerWorld level;
        final ServerPlayerEntity player;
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

        AreaScan(ServerWorld level, ServerPlayerEntity player, ItemStack stack, BreakContext ctx, BlockPos center, int range, int limit, int maxScan) {
            this.level = level;
            this.player = player;
            this.stack = stack;
            this.ctx = ctx;
            this.center = center;
            this.origin = new BlockPos((int) Math.floor(player.getPosX()), (int) Math.floor(player.getPosY()), (int) Math.floor(player.getPosZ()));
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
            BlockPos pos = origin.add(sx, sy, sz);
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
            if (state.getMaterial().isLiquid()) {
                if (!ctx.canMineLiquid) return true;
                if (++broken > limit) {
                    truncated = true;
                    return false;
                }
                fluidPositions.add(pos);
                fluidStates.add(state.getFluidState());
                return true;
            }
            if (state.getBlockHardness(level, pos) < 0 && !ctx.loli) return true;
            if (++broken > limit) {
                truncated = true;
                return false;
            }
            breakBlock(level, player, stack, pos, state, ctx);
            return true;
        }
    }

    private static void breakArea(ServerWorld level, ServerPlayerEntity player, ItemStack stack, BlockPos center) {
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
            level.setBlockState(pos, net.minecraft.block.Blocks.AIR.getDefaultState(), 3);
            if (source) {
                LoliFluidStorage.insert(stack, new FluidStack(fluidState.getFluid(), 1000),
                        java.math.BigInteger.valueOf(1000));
            }
        }
    }

    /**
     * 单格结算：原版顺序为 掉落 → 黑名单 → 自动熔炼 → 自动收纳，收纳失败才掉出。
     * 公开签名保持不变（其它地方可能直接调用），内部按单格上下文结算一次。
     */
    public static void breakBlock(ServerWorld level, ServerPlayerEntity player, ItemStack stack, BlockPos pos, BlockState state) {
        if (state.isAir()) return;
        if (state.getMaterial().isLiquid()) {
            if (canMineLiquid(stack)) breakFluid(level, pos, state, stack);
            return;
        }
        BreakContext ctx = BreakContext.of(stack);
        breakBlock(level, player, stack, pos, state, ctx);
        flushBatch(level, player, stack, ctx);
    }

    /** 带上下文的内部重载：物品状态已在 ctx 里读好，掉落物先攒起来，整轮只写一次储物室。 */
    private static void breakBlock(ServerWorld level, ServerPlayerEntity player, ItemStack stack, BlockPos pos,
                                   BlockState state, BreakContext ctx) {
        if (state.isAir()) return;
        if (state.getMaterial().isLiquid()) {
            if (ctx.canMineLiquid) breakFluid(level, pos, state, stack);
            return;
        }
        List<ItemStack> output = collectOutput(level, player, pos, state, ctx);
        if (output.isEmpty()) return;
        for (ItemStack drop : output) {
            ctx.pendingDrops.add(drop);
            // 记下每个掉落物的来源方块：储物室装不下时按原位置掉出。
            ctx.pendingPositions.add(pos);
        }
    }

    /** 单格掉落结算：掉落 → 黑名单 → 自动熔炼；物品状态全部取自 ctx，不再重复读 NBT。 */
    private static List<ItemStack> collectOutput(ServerWorld level, ServerPlayerEntity player, BlockPos pos,
                                                 BlockState state, BreakContext ctx) {
        TileEntity be = level.getTileEntity(pos);
        List<ItemStack> drops = new ArrayList<>(net.minecraft.block.Block.getDrops(
                state, level, pos, be, player, ctx.tool));
        if (drops.isEmpty() && LoliConfig.loliPickaxeMandatoryDrop) {
            drops.add(new ItemStack(state.getBlock()));
        }
        level.removeBlock(pos, false);
        // 创造模式默认不掉落；氪金萝莉开启强制掉落后仍按规则掉落。
        if (player.isCreative() && !(ctx.loli && LoliConfig.loliPickaxeMandatoryDrop)) return java.util.Collections.<ItemStack>emptyList();

        List<ItemStack> output = new ArrayList<>(drops.size());
        for (ItemStack drop : drops) {
            if (drop.isEmpty() || ctx.isBlacklisted(drop)) continue;
            ItemStack out = ctx.smelt ? CommonEvents.smelt(level, drop) : ItemStack.EMPTY;
            output.add(out.isEmpty() ? drop : out);
        }
        return output;
    }

    /**
     * 结算本轮攒下的掉落物。
     * 自动收纳时整批只调用一次 PagedPickaxeStorage.insert；只有普通萝莉页数有限、真的装不下时，
     * 才回滚到插入前的快照，按方块逐个重放，保证溢出物掉在各自原来的方块位置。
     */
    private static void flushBatch(ServerWorld level, ServerPlayerEntity player, ItemStack stack, BreakContext ctx) {
        List<ItemStack> drops = ctx.pendingDrops;
        List<BlockPos> positions = ctx.pendingPositions;
        if (drops.isEmpty()) return;

        if (!ctx.auto) {
            for (int i = 0; i < drops.size(); i++) {
                net.minecraft.block.Block.spawnAsEntity(level, positions.get(i), drops.get(i));
            }
            return;
        }

        // 首次自动收纳前必须给萝莉补建储物编号；否则数据只进内存缓存，
        // 第一次打开储物室时重新生成编号会读到空文件，之前挖到的物品就消失了。
        CompoundNBT tagBefore = tagCopy(stack);
        com.anotherstar.lolipickaxe.storage.LoliStoreRepository.ensureId(stack, player.getUniqueID());
        // 掉落物按方块顺序添加，首尾坐标相同就说明整批来自同一格（单格破坏的常见情况）。
        boolean multi = !positions.get(0).equals(positions.get(positions.size() - 1));
        CompoundNBT snapshot = null;
        if (multi) {
            CompoundNBT tag = stack.getTag();
            snapshot = tag == null ? null : tag.copy();
        }

        List<ItemStack> left = PagedPickaxeStorage.insert(stack, drops);
        // 储物数据在外部文件里，只有物品 NBT 确实变化（例如刚补建编号）才需要同步物品。
        if (tagDiffers(stack, tagBefore)) player.inventory.markDirty();
        if (left.isEmpty()) return;

        if (!multi) {
            // 单格：与旧逻辑一致，放不下的直接掉在这一格。
            BlockPos pos = positions.get(0);
            for (ItemStack rest : left) {
                net.minecraft.block.Block.spawnAsEntity(level, pos, rest);
            }
            return;
        }

        // 多格且装不下：回滚快照后逐格重放，回到旧的「每格一次收纳」路径，行为完全一致。
        stack.setTag(snapshot);
        int start = 0;
        while (start < drops.size()) {
            BlockPos pos = positions.get(start);
            int end = start + 1;
            while (end < drops.size() && positions.get(end).equals(pos)) end++;
            List<ItemStack> rest = PagedPickaxeStorage.insert(stack, drops.subList(start, end));
            for (ItemStack item : rest) {
                net.minecraft.block.Block.spawnAsEntity(level, pos, item);
            }
            if (tagDiffers(stack, tagBefore)) player.inventory.markDirty();
            start = end;
        }
    }


    private static CompoundNBT tagCopy(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        return tag == null ? null : tag.copy();
    }

    private static boolean tagDiffers(ItemStack stack, CompoundNBT before) {
        return !java.util.Objects.equals(before, tagCopy(stack));
    }

    /**
     * 一轮破坏的物品状态快照：设置、自动熔炼、自动收纳、黑名单、工具栈副本都只准备一次。
     * 旧实现每个方块都要读两遍 NBT、遍历一次黑名单并深拷贝一次工具栈，上万方块时重复上万次。
     */
    private static final class BreakContext {

        /** 是否氪金萝莉：决定强制掉落、创造模式规则与自动收纳。 */
        private final boolean loli;
        /** 自动熔炼：全局开关 + 自动熔炼升级，普通萝莉还要看单件设置。 */
        private final boolean smelt;
        /** 自动收纳：氪金萝莉看全局配置，普通萝莉看单件设置 + 储存室升级。 */
        private final boolean auto;
        /** 黑名单集合；没有黑名单时是空集合，查询零分配。 */
        private final Set<String> blacklist;
        /** 传给 Block.getDrops 的工具栈副本：只读，整轮复用，不再每格深拷贝。 */
        private final ItemStack tool;
        /** 三级挖掘等级起可以处理液体。 */
        private final boolean canMineLiquid;
        /** 本轮攒下的掉落物，以及每个掉落物来自哪个方块。 */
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
            // 单件设置只读一次，自动熔炼 / 自动收纳都从这份结果推导。
            com.anotherstar.lolipickaxe.config.LegacyLoliSettings settings =
                    com.anotherstar.lolipickaxe.config.LegacyLoliSettings.read(stack);
            boolean loli = stack.getItem() instanceof LoliPickaxeItem;
            boolean smelt = CommonEvents.hasAutoFurnace(stack) && (loli || settings.autoFurnace);
            boolean auto = loli ? LoliConfig.loliPickaxeAutoAccept
                    : settings.autoStore && LoliPickaxeLevels.get(stack, UpgradeType.NETHER_STAR) > 0;
            return new BreakContext(loli, smelt, auto, blacklistOf(stack), stack.copy(), canMineLiquid(stack));
        }

        /** 掉落物是否命中黑名单：查一次性建好的集合，不再每掉落物遍历一次 ListNBT。 */
        private boolean isBlacklisted(ItemStack drop) {
            if (blacklist.isEmpty()) return false;
            return blacklist.contains(net.minecraft.util.registry.Registry.ITEM
                    .getKey(drop.getItem()).toString());
        }
    }

    /**
     * 一次性把物品 NBT 里的黑名单展开成 Set；功能关闭或没有黑名单时返回空集合，查询不产生垃圾。
     * 列表里的 Name 既可能是物品名也可能是方块名，这里原样收集，命中规则与旧的线性遍历一致。
     */
    private static Set<String> blacklistOf(ItemStack pickaxe) {
        if (!LoliConfig.blacklistEnabled) return java.util.Collections.<String>emptySet();
        CompoundNBT tag = pickaxe.getTag();
        if (tag == null || !tag.contains(LoliPickaxeLevels.TAG_BLACKLIST)) return java.util.Collections.<String>emptySet();
        ListNBT list = tag.getList(LoliPickaxeLevels.TAG_BLACKLIST, 10);
        if (list.isEmpty()) return java.util.Collections.<String>emptySet();
        Set<String> names = new HashSet<>(Math.max(4, list.size() * 2));
        for (int i = 0; i < list.size(); i++) {
            String name = list.getCompound(i).getString("Name");
            if (!name.isEmpty()) names.add(name);
        }
        return names.isEmpty() ? java.util.Collections.<String>emptySet() : names;
    }

    private static boolean canMineLiquid(ItemStack stack) {
        return stack.getItem() instanceof LoliPickaxeItem
                || LoliPickaxeLevels.get(stack, UpgradeType.DIAMOND) >= 3;
    }

    /**
     * 三级挖掘等级起：只有完整液体源才计入 1000mB。
     * 流动液体（不完整）直接移除，但不给任何 mB，避免把流动水刷成完整液体。
     */
    private static void breakFluid(ServerWorld level, BlockPos pos, BlockState state, ItemStack stack) {
        FluidState fluidState = state.getFluidState();
        if (fluidState.isEmpty()) return;
        net.minecraft.fluid.Fluid fluid = fluidState.getFluid();
        boolean source = fluidState.isSource();
        // 正常邻居更新：挖掉液体后周围水会按原版流动，不会留下悬空液体。
        level.setBlockState(pos, net.minecraft.block.Blocks.AIR.getDefaultState(), 3);
        if (!source) return;
        if (!level.getFluidState(pos).isEmpty()) return;
        LoliFluidStorage.insert(stack, new FluidStack(fluid, 1000), java.math.BigInteger.valueOf(1000));
    }

    /** 网络入口：客户端准星对准液体左键时调用。 */
    public static void mineFluidAt(ServerPlayerEntity player, BlockPos pos) {
        if (player == null || pos == null) return;
        ItemStack stack = player.getHeldItemMainhand();
        if (!canMineLiquid(stack)) return;
        if (player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
        BlockState state = player.getServerWorld().getBlockState(pos);
        if (!state.getMaterial().isLiquid()) return;
        breakFluid(player.getServerWorld(), pos, state, stack);
        // 与点击方块一致：液体被挖掉后同样触发一次范围挖掘。
        breakArea(player.getServerWorld(), player, stack, pos);
    }

    /** 黑名单：命中方块则不掉落。 */
    public static boolean isBlacklisted(ItemStack pickaxe, BlockState state) {
        return blacklisted(pickaxe,
                net.minecraft.util.registry.Registry.BLOCK.getKey(state.getBlock()).toString());
    }

    /** 黑名单：命中掉落物则忽略。 */
    public static boolean isBlacklisted(ItemStack pickaxe, ItemStack drop) {
        return blacklisted(pickaxe,
                net.minecraft.util.registry.Registry.ITEM.getKey(drop.getItem()).toString());
    }

    private static boolean blacklisted(ItemStack pickaxe, String name) {
        if (!LoliConfig.blacklistEnabled) return false;
        CompoundNBT tag = pickaxe.getTag();
        if (tag == null || !tag.contains(LoliPickaxeLevels.TAG_BLACKLIST)) return false;
        ListNBT list = tag.getList(LoliPickaxeLevels.TAG_BLACKLIST, 10);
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
        return Math.max(0, base);
    }

    /** 配置的半径上限：按边长换算，最小 0，最大 11（23×23×23）。 */
    public static int configRangeCap() {
        int side = Math.max(1, LoliConfig.maxRange);
        int radius = (side - 1) / 2;
        return Math.max(0, Math.min(radius, 11));
    }

    /** 最终可用半径：加成后的范围再受配置限制。 */
    public static int maxRangeOf(ItemStack stack) {
        // 氪金萝莉无上限；普通萝莉的上限就是阶乘/绿宝石加成后的范围。
        if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return Integer.MAX_VALUE;
        return bonusRangeOf(stack);
    }
}
