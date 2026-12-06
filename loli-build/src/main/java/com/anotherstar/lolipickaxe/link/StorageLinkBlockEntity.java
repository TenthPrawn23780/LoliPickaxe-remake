package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** 链接方块数据：所有者 + 萝莉链接 ID + 六面端口模式。 */
public class StorageLinkBlockEntity extends BlockEntity {

    public static final int FACE_NONE = 0;
    public static final int FACE_INPUT = 1;
    public static final int FACE_OUTPUT = 2;

    public static final int TYPE_ITEM = 0;
    public static final int TYPE_LIQUID = 1;
    public static final int TYPE_GAS = 2;
    public static final int TYPE_ENERGY = 3;
    public static final int TYPE_HEAT = 4;

    /** 每 tick 基础传输量。 */
    public static final int BASE_ITEM = 3;
    public static final int BASE_FLUID = 50;
    public static final int BASE_GAS = 50;
    public static final int BASE_ENERGY = 50;
    public static final int BASE_HEAT = 50;

    /**
     * 配置里「每 tick 基础传输量」的上限保护。
     * 负数 / 0 兜底成 1；手改成天文数字时按这个上限截断，避免单个链接方块每 tick 搬运过多导致卡服。
     */
    public static final int MAX_BASE_RATE = 1_000_000;

    /** 读取配置里的基础速率：负数 / 0 兜底成 1（与原行为一致），再套上限保护。 */
    public static int baseRate(int configured) {
        return Math.min(Math.max(1, configured), MAX_BASE_RATE);
    }

    /** 只有所有者（未绑定时任何人都可以）能改配置 / 解绑；OP 例外，方便清理遗留方块。 */
    public boolean canConfigure(net.minecraft.world.entity.player.Player player) {
        if (player == null) return false;
        if (owner == null || owner.equals(player.getUUID())) return true;
        return player instanceof ServerPlayer sp && sp.hasPermissions(2);
    }

    private UUID owner;
    private UUID linkId;
    private String ownerName = "";
    private String loliName = "";
    private final LinkSideConfig[] sides = new LinkSideConfig[6];

    public StorageLinkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STORAGE_LINK.get(), pos, state);
        for (int i = 0; i < sides.length; i++) sides[i] = new LinkSideConfig();
    }

    public void bind(UUID owner, UUID linkId, String ownerName, String loliName) {
        this.owner = owner;
        this.linkId = linkId;
        this.ownerName = ownerName == null ? "" : ownerName;
        this.loliName = loliName == null ? "" : loliName;
        setChanged();
        // 立刻把绑定信息同步给客户端，否则打开界面时仍显示“未绑定”。
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void unbind() {
        owner = null;
        linkId = null;
        ownerName = "";
        loliName = "";
        setChanged();
        sync();
    }

    public String ownerName() { return ownerName; }

    public String loliName() { return loliName; }

    public UUID owner() { return owner; }

    public UUID linkId() { return linkId; }

    /** 界面显示用：名称在绑定时写入 NBT，客户端也能读到。 */
    public String boundPlayerName(ServerLevel level) {
        if (!ownerName.isEmpty()) return ownerName;
        if (owner == null) return "";
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        return player != null ? player.getGameProfile().getName() : owner.toString().substring(0, 8);
    }

    public String boundLoliName(ServerLevel level) {
        if (!loliName.isEmpty()) return loliName;
        ItemStack loli = findLoli(level);
        return loli == null ? "" : loli.getHoverName().getString();
    }

    public boolean isBound() { return owner != null && linkId != null; }

    public byte face(int index) {
        return index >= 0 && index < 6 ? (byte) sides[index].activeMode() : FACE_NONE;
    }

    public void setFace(int index, int mode) {
        if (index < 0 || index >= 6) return;
        sides[index].setActiveMode(mode);
        setChanged();
        sync();
    }

    public byte type(int index) {
        return index >= 0 && index < 6 ? (byte) sides[index].activeType() : TYPE_ITEM;
    }

    public void setType(int index, int type) {
        if (index < 0 || index >= 6) return;
        sides[index].setActiveType(type);
        setChanged();
        sync();
    }

    public int mode(int index, int type) {
        return index >= 0 && index < 6 ? sides[index].mode(type) : FACE_NONE;
    }

    public void setMode(int index, int type, int mode) {
        if (index < 0 || index >= 6) return;
        sides[index].setMode(type, mode);
        setChanged();
        sync();
    }

    private void sync() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean isActive(ServerLevel level) {
        return findLoli(level) != null;
    }

    @Nullable
    public ItemStack findLoli(ServerLevel level) {
        if (owner == null || linkId == null) return null;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (player == null) return null;
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            CompoundTag tag = stack.getTag();
            if (tag != null && tag.hasUUID(StorageLinkBlock.TAG_LINK_ID)
                    && linkId.equals(tag.getUUID(StorageLinkBlock.TAG_LINK_ID))) {
                return stack;
            }
        }
        return null;
    }

    /**
     * 传输速度：基础值 * 攻速等级^3，再按阶乘等级 m 独立计算 m 次「平方后减半」。
     * 例：攻速 n、阶乘 m，rate = ((base * n^3)^2 / 2) 重复 m 次；结果封顶 Integer.MAX_VALUE。
     */
    public static int rate(ItemStack loli, int base) {
        // base 已经是 baseRate(...) 的结果，这里再兜一次底，任何调用方都不会传进 0 / 负数 / 天文数字。
        int baseValue = Math.max(1, Math.min(base, MAX_BASE_RATE));
        int n = com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(loli,
                com.anotherstar.lolipickaxe.item.UpgradeType.REDSTONE);
        int exponent = Math.max(1, com.anotherstar.lolipickaxe.config.LoliConfig.linkAttackSpeedExponent);
        double speed = n <= 0 ? 1.0D : Math.pow(n, exponent);
        double value = baseValue * speed;
        int m = com.anotherstar.lolipickaxe.core.Factorial.level(loli);
        double divisor = Math.max(1, com.anotherstar.lolipickaxe.config.LoliConfig.linkFactorialDivisor);
        for (int i = 0; i < m; i++) {
            value = value * value / divisor;
            if (!Double.isFinite(value) || value >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        }
        return Math.max(1, (int) Math.min(value, Integer.MAX_VALUE));
    }

    /** 按资源类型取「每 tick 传输量」：只读对应那一项配置。 */
    private static int rateFor(int type, ItemStack loli) {
        return switch (type) {
            case TYPE_ITEM -> rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkItemPerTick));
            case TYPE_LIQUID -> rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkFluidPerTick));
            case TYPE_GAS -> rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkGasPerTick));
            case TYPE_ENERGY -> rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkEnergyPerTick));
            case TYPE_HEAT -> rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkHeatPerTick));
            default -> 1;
        };
    }

    public static void tick(ServerLevel level, BlockPos pos, BlockState state, StorageLinkBlockEntity link) {
        ItemStack loli = link.findLoli(level);
        if (loli == null) return;
        // 每种类型只在真的配了端口时算一次速率：没配的类型不再每 tick 读 NBT / 做幂运算。
        int[] rates = new int[LinkSideConfig.TYPE_COUNT];
        for (int i = 0; i < 6; i++) {
            int type = link.sides[i].activeType();
            int mode = link.sides[i].mode(type);
            if (mode == FACE_NONE) continue;
            if (type < 0 || type >= rates.length) continue;
            if (rates[type] == 0) rates[type] = rateFor(type, loli);
            int typeRate = rates[type];
            Direction direction = Direction.values()[i];
            var neighbor = level.getBlockEntity(pos.relative(direction));
            if (neighbor == null) continue;
            if (type == TYPE_ENERGY) {
                if (mode != FACE_OUTPUT) continue;
                neighbor.getCapability(ForgeCapabilities.ENERGY, direction.getOpposite()).ifPresent(energy ->
                        energy.receiveEnergy(typeRate, false));
            } else if (type == TYPE_ITEM) {
                if (mode == FACE_INPUT) pullItem(level, pos, neighbor, direction, loli, typeRate);
                else pushItem(level, pos, neighbor, direction, loli, typeRate);
            } else if (type == TYPE_LIQUID) {
                if (mode == FACE_INPUT) pullFluid(level, pos, neighbor, direction, loli, typeRate);
                else pushFluid(level, pos, neighbor, direction, loli, typeRate);
            } else if (type == TYPE_GAS && gasAvailable) {
                if (mode == FACE_INPUT) pullGas(neighbor, direction, loli, typeRate);
                else pushGas(neighbor, direction, loli, typeRate);
            } else if (type == TYPE_HEAT && gasAvailable) {
                if (mode == FACE_INPUT) pullHeat(neighbor, direction, loli, typeRate);
                else pushHeat(neighbor, direction, loli, typeRate);
            }
        }
    }

    /** 只有安装通用机械时才启用气体端口，避免类加载失败。 */
    private static final boolean gasAvailable =
            com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("mekanism");

    private static void pullGas(net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismGas.pull(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pushGas(net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismGas.push(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pullHeat(net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismHeat.pull(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pushHeat(net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismHeat.push(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pullItem(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        neighbor.getCapability(ForgeCapabilities.ITEM_HANDLER, direction.getOpposite()).ifPresent(handler -> {
            ItemStack stack = extractItems(handler, count);
            if (stack.isEmpty()) return;
            var left = PagedPickaxeStorage.insert(loli, java.util.List.of(stack));
            for (ItemStack rest : left) net.minecraft.world.level.block.Block.popResource(level, pos, rest);
        });
    }

    private static void pushItem(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        neighbor.getCapability(ForgeCapabilities.ITEM_HANDLER, direction.getOpposite()).ifPresent(handler -> {
            ItemStack stack = PagedPickaxeStorage.extractAny(loli, count);
            if (stack.isEmpty()) return;
            ItemStack rest = insertItem(handler, stack);
            if (!rest.isEmpty()) {
                var left = PagedPickaxeStorage.insert(loli, java.util.List.of(rest));
                for (ItemStack overflow : left) net.minecraft.world.level.block.Block.popResource(level, pos, overflow);
            }
        });
    }

    private static ItemStack extractItems(IItemHandler handler, int count) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack simulated = handler.extractItem(slot, count, true);
            if (!simulated.isEmpty()) return handler.extractItem(slot, simulated.getCount(), false);
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack insertItem(IItemHandler handler, ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int slot = 0; slot < handler.getSlots() && !rest.isEmpty(); slot++) {
            rest = handler.insertItem(slot, rest, false);
        }
        return rest;
    }

    private static void pullFluid(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                  Direction direction, ItemStack loli, int count) {
        neighbor.getCapability(ForgeCapabilities.FLUID_HANDLER, direction.getOpposite()).ifPresent(handler -> {
            FluidStack simulated = handler.drain(count, IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty()) return;
            java.math.BigInteger moved = LoliFluidStorage.insert(loli, simulated, java.math.BigInteger.valueOf(simulated.getAmount()));
            if (moved.signum() <= 0) return;
            // 必须按「同一种液体」抽取：drain(int) 在多罐容器里可能抽到别的液体，导致以 A 换 B。
            FluidStack drained = handler.drain(new FluidStack(simulated.getFluid(), moved.intValue()),
                    IFluidHandler.FluidAction.EXECUTE);
            int actual = drained == null ? 0 : drained.getAmount();
            int shortfall = moved.intValue() - actual;
            if (shortfall > 0) {
                // 实际没抽到那么多：把差额从储物室退回，避免凭空生成液体。
                LoliFluidStorage.extract(loli, simulated.getFluid(), java.math.BigInteger.valueOf(shortfall));
            }
        });
    }

    private static void pushFluid(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity neighbor,
                                  Direction direction, ItemStack loli, int count) {
        neighbor.getCapability(ForgeCapabilities.FLUID_HANDLER, direction.getOpposite()).ifPresent(handler -> {
            FluidStack stored = LoliFluidStorage.extractAny(loli, count);
            if (stored.isEmpty()) return;
            int accepted = handler.fill(stored, IFluidHandler.FluidAction.SIMULATE);
            int filled = 0;
            if (accepted > 0) {
                FluidStack one = stored.copy();
                one.setAmount(Math.min(accepted, stored.getAmount()));
                filled = handler.fill(one, IFluidHandler.FluidAction.EXECUTE);
            }
            // 未接收的部分（含实际 fill 少于模拟值的情况）补回储物室，避免丢失。
            int back = stored.getAmount() - Math.max(0, Math.min(filled, stored.getAmount()));
            if (back > 0) {
                FluidStack rest = stored.copy();
                rest.setAmount(back);
                LoliFluidStorage.insert(loli, rest, java.math.BigInteger.valueOf(back));
            }
        });
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        if (linkId != null) tag.putUUID("LinkId", linkId);
        tag.putString("OwnerName", ownerName);
        tag.putString("LoliName", loliName);
        net.minecraft.nbt.ListTag sideList = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 6; i++) {
            CompoundTag side = new CompoundTag();
            side.putInt("Side", i);
            sides[i].write(side);
            sideList.add(side);
        }
        tag.put("Sides", sideList);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        linkId = tag.hasUUID("LinkId") ? tag.getUUID("LinkId") : null;
        ownerName = tag.getString("OwnerName");
        loliName = tag.getString("LoliName");
        net.minecraft.nbt.ListTag sideList = tag.getList("Sides", 10);
        if (!sideList.isEmpty()) {
            for (int i = 0; i < sideList.size(); i++) {
                CompoundTag side = sideList.getCompound(i);
                int index = side.getInt("Side");
                if (index >= 0 && index < 6) sides[index].read(side);
            }
        } else {
            // 旧存档兼容：Faces/Types 数组映射到 activeType 的模式。
            byte[] loaded = tag.getByteArray("Faces");
            byte[] loadedTypes = tag.getByteArray("Types");
            for (int i = 0; i < 6; i++) {
                int type = i < loadedTypes.length ? loadedTypes[i] : TYPE_ITEM;
                sides[i].setActiveType(type);
                sides[i].setActiveMode(i < loaded.length ? loaded[i] : FACE_NONE);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
