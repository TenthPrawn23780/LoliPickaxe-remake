package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.registry.ModBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import java.util.UUID;

/** 链接方块数据：所有者 + 萝莉链接 ID + 六面端口模式。 */
public class StorageLinkBlockEntity extends TileEntity implements ITickableTileEntity {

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
    public boolean canConfigure(net.minecraft.entity.player.PlayerEntity player) {
        if (player == null) return false;
        if (owner == null || owner.equals(player.getUniqueID())) return true;
        if (!(player instanceof ServerPlayerEntity)) return false;
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        return serverPlayer.hasPermissionLevel(2);
    }

    private UUID owner;
    private UUID linkId;
    private String ownerName = "";
    private String loliName = "";
    private final LinkSideConfig[] sides = new LinkSideConfig[6];

    /** 1.16.5 的 TileEntityType 工厂要求无参构造；坐标由 World 在放置时写入。 */
    public StorageLinkBlockEntity() {
        super(ModBlockEntities.STORAGE_LINK.get());
        for (int i = 0; i < sides.length; i++) sides[i] = new LinkSideConfig();
    }

    public void bind(UUID owner, UUID linkId, String ownerName, String loliName) {
        this.owner = owner;
        this.linkId = linkId;
        this.ownerName = ownerName == null ? "" : ownerName;
        this.loliName = loliName == null ? "" : loliName;
        markDirty();
        // 立刻把绑定信息同步给客户端，否则打开界面时仍显示“未绑定”。
        sync();
    }

    public void unbind() {
        owner = null;
        linkId = null;
        ownerName = "";
        loliName = "";
        markDirty();
        sync();
    }

    public String ownerName() { return ownerName; }

    public String loliName() { return loliName; }

    public UUID owner() { return owner; }

    public UUID linkId() { return linkId; }

    /** 界面显示用：名称在绑定时写入 NBT，客户端也能读到。 */
    public String boundPlayerName(ServerWorld level) {
        if (!ownerName.isEmpty()) return ownerName;
        if (owner == null) return "";
        ServerPlayerEntity player = level.getServer().getPlayerList().getPlayerByUUID(owner);
        return player != null ? player.getGameProfile().getName() : owner.toString().substring(0, 8);
    }

    public String boundLoliName(ServerWorld level) {
        if (!loliName.isEmpty()) return loliName;
        ItemStack loli = findLoli(level);
        return loli == null ? "" : loli.getDisplayName().getString();
    }

    public boolean isBound() { return owner != null && linkId != null; }

    public byte face(int index) {
        return (byte) (index >= 0 && index < 6 ? sides[index].activeMode() : FACE_NONE);
    }

    public void setFace(int index, int mode) {
        if (index < 0 || index >= 6) return;
        sides[index].setActiveMode(mode);
        markDirty();
        sync();
    }

    public byte type(int index) {
        return (byte) (index >= 0 && index < 6 ? sides[index].activeType() : TYPE_ITEM);
    }

    public void setType(int index, int type) {
        if (index < 0 || index >= 6) return;
        sides[index].setActiveType(type);
        markDirty();
        sync();
    }

    public int mode(int index, int type) {
        return index >= 0 && index < 6 ? sides[index].mode(type) : FACE_NONE;
    }

    public void setMode(int index, int type, int mode) {
        if (index < 0 || index >= 6) return;
        sides[index].setMode(type, mode);
        markDirty();
        sync();
    }

    private void sync() {
        if (world != null && !world.isRemote) {
            world.notifyBlockUpdate(pos, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean isActive(ServerWorld level) {
        return findLoli(level) != null;
    }

    public ItemStack findLoli(ServerWorld level) {
        if (owner == null || linkId == null) return null;
        ServerPlayerEntity player = level.getServer().getPlayerList().getPlayerByUUID(owner);
        if (player == null) return null;
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            CompoundNBT tag = stack.getTag();
            if (tag != null && tag.hasUniqueId(StorageLinkBlock.TAG_LINK_ID)
                    && linkId.equals(tag.getUniqueId(StorageLinkBlock.TAG_LINK_ID))) {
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
        if (type == TYPE_ITEM) {
            return rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkItemPerTick));
        }
        if (type == TYPE_LIQUID) {
            return rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkFluidPerTick));
        }
        if (type == TYPE_GAS) {
            return rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkGasPerTick));
        }
        if (type == TYPE_ENERGY) {
            return rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkEnergyPerTick));
        }
        if (type == TYPE_HEAT) {
            return rate(loli, baseRate(com.anotherstar.lolipickaxe.config.LoliConfig.linkHeatPerTick));
        }
        return 1;
    }

    @Override
    public void tick() {
        if (!(world instanceof ServerWorld)) return;
        tick((ServerWorld) world, pos, getBlockState(), this);
    }

    public static void tick(ServerWorld level, BlockPos pos, BlockState state, StorageLinkBlockEntity link) {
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
            TileEntity neighbor = level.getTileEntity(pos.offset(direction));
            if (neighbor == null) continue;
            if (type == TYPE_ENERGY) {
                if (mode != FACE_OUTPUT) continue;
                com.anotherstar.lolipickaxe.api.LinkTransferHolder.get()
                        .receiveEnergy(neighbor, direction.getOpposite(), typeRate);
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

    private static void pullGas(TileEntity neighbor,
                                Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismGas.pull(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pushGas(TileEntity neighbor,
                                Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismGas.push(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pullHeat(TileEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismHeat.pull(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pushHeat(TileEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        if (!gasAvailable) return;
        try {
            com.anotherstar.lolipickaxe.compat.MekanismHeat.push(neighbor, direction.getOpposite(), loli, count);
        } catch (Throwable ignored) {
        }
    }

    private static void pullItem(ServerWorld level, BlockPos pos, TileEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        LinkTransferBridge bridge = com.anotherstar.lolipickaxe.api.LinkTransferHolder.get();
        ItemStack stack = bridge.extractItems(neighbor, direction.getOpposite(), count);
        if (stack.isEmpty()) return;
        java.util.List<ItemStack> left = PagedPickaxeStorage.insert(loli, java.util.Arrays.asList(stack));
        for (ItemStack rest : left) net.minecraft.block.Block.spawnAsEntity(level, pos, rest);
    }

    private static void pushItem(ServerWorld level, BlockPos pos, TileEntity neighbor,
                                 Direction direction, ItemStack loli, int count) {
        LinkTransferBridge bridge = com.anotherstar.lolipickaxe.api.LinkTransferHolder.get();
        ItemStack stack = PagedPickaxeStorage.extractAny(loli, count);
        if (stack.isEmpty()) return;
        ItemStack rest = bridge.insertItem(neighbor, direction.getOpposite(), stack);
        if (!rest.isEmpty()) {
            java.util.List<ItemStack> left = PagedPickaxeStorage.insert(loli, java.util.Arrays.asList(rest));
            for (ItemStack overflow : left) net.minecraft.block.Block.spawnAsEntity(level, pos, overflow);
        }
    }

    private static void pullFluid(ServerWorld level, BlockPos pos, TileEntity neighbor,
                                  Direction direction, ItemStack loli, int count) {
        LinkTransferBridge bridge = com.anotherstar.lolipickaxe.api.LinkTransferHolder.get();
        FluidStack stored = LoliFluidStorage.extractAny(loli, count);
        if (stored.isEmpty()) return;
        String id = Registry.FLUID.getKey(stored.getFluid()).toString();
        long moved = bridge.extractFluid(neighbor, direction.getOpposite(), id, stored.getAmount());
        if (moved > 0) {
            LoliFluidStorage.insert(loli, new FluidStack(stored.getFluid(), (int) Math.min(moved, Integer.MAX_VALUE)),
                    java.math.BigInteger.valueOf(moved));
        }
    }

    private static void pushFluid(ServerWorld level, BlockPos pos, TileEntity neighbor,
                                  Direction direction, ItemStack loli, int count) {
        LinkTransferBridge bridge = com.anotherstar.lolipickaxe.api.LinkTransferHolder.get();
        FluidStack stored = LoliFluidStorage.extractAny(loli, count);
        if (stored.isEmpty()) return;
        String id = Registry.FLUID.getKey(stored.getFluid()).toString();
        int accepted = bridge.insertFluid(neighbor, direction.getOpposite(), id, stored.getAmount());
        int back = stored.getAmount() - Math.max(0, Math.min(accepted, stored.getAmount()));
        if (back > 0) {
            LoliFluidStorage.insert(loli, new FluidStack(stored.getFluid(), back),
                    java.math.BigInteger.valueOf(back));
        }
    }

    @Override
    public void read(BlockState state, CompoundNBT tag) {
        super.read(state, tag);
        owner = tag.hasUniqueId("Owner") ? tag.getUniqueId("Owner") : null;
        linkId = tag.hasUniqueId("LinkId") ? tag.getUniqueId("LinkId") : null;
        ownerName = tag.getString("OwnerName");
        loliName = tag.getString("LoliName");
        ListNBT sideList = tag.getList("Sides", 10);
        if (!sideList.isEmpty()) {
            for (int i = 0; i < sideList.size(); i++) {
                CompoundNBT side = sideList.getCompound(i);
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
    public CompoundNBT write(CompoundNBT tag) {
        super.write(tag);
        if (owner != null) tag.putUniqueId("Owner", owner);
        if (linkId != null) tag.putUniqueId("LinkId", linkId);
        tag.putString("OwnerName", ownerName);
        tag.putString("LoliName", loliName);
        ListNBT sideList = new ListNBT();
        for (int i = 0; i < 6; i++) {
            CompoundNBT side = new CompoundNBT();
            side.putInt("Side", i);
            sides[i].write(side);
            sideList.add(side);
        }
        tag.put("Sides", sideList);
        return tag;
    }

    @Override
    public CompoundNBT getUpdateTag() {
        return write(new CompoundNBT());
    }

    @Override
    public SUpdateTileEntityPacket getUpdatePacket() {
        return new SUpdateTileEntityPacket(pos, -1, getUpdateTag());
    }

    @Override
    public void handleUpdateTag(BlockState state, CompoundNBT tag) {
        read(state, tag);
    }
}
