package com.anotherstar.lolipickaxe.link;

import com.anotherstar.lolipickaxe.api.LinkTransferHolder;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.registry.ModBlockEntities;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 链接方块数据：所有者 + 萝莉链接 ID + 六面端口模式。
 *
 * <p>1.16.5 的方块实体是 {@code TileEntity}，tick 由 {@link ITickableTileEntity} 驱动。
 * 邻居容器的读写统一走 {@link LinkTransferHolder}（Forge 实现用 Capability）。
 * 已接入：物品双向、液体输出、能量输出（无限电池）；气体/热量待对应存储层接入。</p>
 */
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
    public static final int BASE_ENERGY = 50;

    /** 传输间隔：每 5 tick 结算一次，避免每 tick 读写邻居容器造成卡顿。 */
    private static final int TICK_INTERVAL = 5;

    private UUID owner;
    private UUID linkId;
    private String ownerName = "";
    private String loliName = "";
    private final LinkSideConfig[] sides = new LinkSideConfig[6];
    private int tickCounter;

    public StorageLinkBlockEntity() {
        super(ModBlockEntities.STORAGE_LINK.get());
        for (int i = 0; i < sides.length; i++) sides[i] = new LinkSideConfig();
    }

    /* ---------------- 绑定 ---------------- */

    public void bind(UUID owner, UUID linkId, String ownerName, String loliName) {
        this.owner = owner;
        this.linkId = linkId;
        this.ownerName = ownerName == null ? "" : ownerName;
        this.loliName = loliName == null ? "" : loliName;
        sync();
    }

    public void unbind() {
        owner = null;
        linkId = null;
        ownerName = "";
        loliName = "";
        sync();
    }

    public String ownerName() { return ownerName; }

    public String loliName() { return loliName; }

    public UUID owner() { return owner; }

    public UUID linkId() { return linkId; }

    public boolean isBound() { return owner != null && linkId != null; }

    /** 只有所有者（未绑定时任何人都可以）能改配置 / 解绑；OP 例外，方便清理遗留方块。 */
    public boolean canConfigure(net.minecraft.entity.player.PlayerEntity player) {
        if (player == null) return false;
        if (owner == null || owner.equals(player.getUUID())) return true;
        return player instanceof ServerPlayerEntity
                && ((ServerPlayerEntity) player).hasPermissions(2);
    }

    /** 界面显示用：名称在绑定时写入 NBT，客户端也能读到。 */
    public String boundPlayerName(ServerWorld level) {
        if (!ownerName.isEmpty()) return ownerName;
        if (owner == null || level == null || level.getServer() == null) return "";
        ServerPlayerEntity player = level.getServer().getPlayerList().getPlayer(owner);
        return player != null ? player.getGameProfile().getName() : owner.toString().substring(0, 8);
    }

    public String boundLoliName(ServerWorld level) {
        if (!loliName.isEmpty()) return loliName;
        ItemStack loli = findLoli(level);
        return loli == null ? "" : loli.getHoverName().getString();
    }

    public boolean isActive(ServerWorld level) {
        return findLoli(level) != null;
    }

    public ItemStack findLoli(ServerWorld level) {
        if (level == null || owner == null || linkId == null) return null;
        if (level.getServer() == null) return null;
        ServerPlayerEntity player = level.getServer().getPlayerList().getPlayer(owner);
        if (player == null) return null;
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            CompoundNBT tag = stack.getTag();
            if (tag != null && tag.hasUUID(StorageLinkBlock.TAG_LINK_ID)
                    && linkId.equals(tag.getUUID(StorageLinkBlock.TAG_LINK_ID))) {
                return stack;
            }
        }
        return null;
    }

    /* ---------------- 六面配置 ---------------- */

    public int face(int index) {
        return index >= 0 && index < 6 ? sides[index].activeMode() : FACE_NONE;
    }

    public void setFace(int index, int mode) {
        if (index < 0 || index >= 6) return;
        sides[index].setActiveMode(mode);
        sync();
    }

    public int type(int index) {
        return index >= 0 && index < 6 ? sides[index].activeType() : TYPE_ITEM;
    }

    public void setType(int index, int type) {
        if (index < 0 || index >= 6) return;
        sides[index].setActiveType(type);
        sync();
    }

    public int mode(int index, int type) {
        return index >= 0 && index < 6 ? sides[index].mode(type) : FACE_NONE;
    }

    public void setMode(int index, int type, int mode) {
        if (index < 0 || index >= 6) return;
        sides[index].setMode(type, mode);
        sync();
    }

    /* ---------------- 传输 ---------------- */

    /** 传输速度：基础值 × 攻速等级²，再按阶乘等级独立做「平方后减半」，上限 Integer.MAX_VALUE。 */
    public static int rate(ItemStack loli, int base) {
        int baseValue = Math.max(1, Math.min(base, 1_000_000));
        int redstone = LoliPickaxeLevels.get(loli, UpgradeType.REDSTONE);
        double value = baseValue * (redstone <= 0 ? 1.0D : (double) redstone * redstone);
        int factorial = Factorial.level(loli);
        for (int i = 0; i < factorial; i++) {
            value = value * value / 2.0D;
            if (!Double.isFinite(value) || value >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        }
        return Math.max(1, (int) Math.min(value, Integer.MAX_VALUE));
    }

    @Override
    public void tick() {
        if (level == null || level.isClientSide) return;
        if (!(level instanceof ServerWorld)) return;
        if ((++tickCounter % TICK_INTERVAL) != 0) return;
        ServerWorld server = (ServerWorld) level;
        ItemStack loli = findLoli(server);
        if (loli == null || loli.isEmpty()) return;
        transferItems(server, loli);
        transferFluids(server, loli);
        pushEnergy(server);
    }

    private void transferItems(ServerWorld server, ItemStack loli) {
        int itemRate = rate(loli, BASE_ITEM);
        for (Direction direction : Direction.values()) {
            int index = direction.get3DDataValue();
            if (sides[index].activeMode() == FACE_NONE) continue;
            if (sides[index].activeType() != TYPE_ITEM) continue;
            TileEntity neighbor = server.getBlockEntity(worldPosition.offset(direction.getXOffset(), direction.getYOffset(), direction.getZOffset()));
            if (neighbor == null) continue;
            if (sides[index].activeMode() == FACE_OUTPUT) {
                ItemStack out = PagedPickaxeStorage.extractAny(loli, itemRate);
                if (out.isEmpty()) continue;
                ItemStack rest = LinkTransferHolder.get().insertItem(
                        neighbor, direction.getOpposite(), out);
                if (!rest.isEmpty()) {
                    List<ItemStack> leftover = new ArrayList<ItemStack>();
                    leftover.add(rest);
                    PagedPickaxeStorage.insert(loli, leftover);
                }
            } else if (sides[index].activeMode() == FACE_INPUT) {
                ItemStack got = LinkTransferHolder.get().extractItems(
                        neighbor, direction.getOpposite(), itemRate);
                if (got.isEmpty()) continue;
                List<ItemStack> leftover = PagedPickaxeStorage.insert(
                        loli, Collections.singletonList(got));
                for (ItemStack rest : leftover) {
                    LinkTransferHolder.get().insertItem(neighbor, direction.getOpposite(), rest);
                }
            }
        }
        setChanged();
    }

    private void transferFluids(ServerWorld server, ItemStack loli) {
        int fluidRate = rate(loli, BASE_FLUID);
        for (Direction direction : Direction.values()) {
            int index = direction.get3DDataValue();
            if (sides[index].activeMode() != FACE_OUTPUT) continue;
            if (sides[index].activeType() != TYPE_LIQUID) continue;
            TileEntity neighbor = server.getBlockEntity(worldPosition.offset(direction.getXOffset(), direction.getYOffset(), direction.getZOffset()));
            if (neighbor == null) continue;
            FluidStack out = LoliFluidStorage.extractAny(loli, fluidRate);
            if (out.isEmpty()) continue;
            ResourceLocation key = Registry.FLUID.getKey(out.getFluid());
            if (key == null) continue;
            int inserted = LinkTransferHolder.get().insertFluid(
                    neighbor, direction.getOpposite(), key.toString(), out.getAmount());
            int remain = out.getAmount() - inserted;
            if (remain > 0) {
                // 没灌进去的部分放回储物室，绝不凭空消失。
                LoliFluidStorage.insert(loli, new FluidStack(out.getFluid(), remain),
                        BigInteger.valueOf(remain));
            }
        }
        setChanged();
    }

    private void pushEnergy(ServerWorld server) {
        if (!LoliConfig.loliPickaxeInfiniteBattery) return;
        for (Direction direction : Direction.values()) {
            int index = direction.get3DDataValue();
            if (sides[index].activeMode() != FACE_OUTPUT) continue;
            if (sides[index].activeType() != TYPE_ENERGY) continue;
            TileEntity neighbor = server.getBlockEntity(worldPosition.offset(direction.getXOffset(), direction.getYOffset(), direction.getZOffset()));
            if (neighbor == null) continue;
            LinkTransferHolder.get().receiveEnergy(neighbor, direction.getOpposite(), BASE_ENERGY);
        }
    }

    /* ---------------- 同步与序列化 ---------------- */

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void load(BlockState state, CompoundNBT nbt) {
        super.load(state, nbt);
        owner = nbt.hasUUID("Owner") ? nbt.getUUID("Owner") : null;
        linkId = nbt.hasUUID("LinkId") ? nbt.getUUID("LinkId") : null;
        ownerName = nbt.getString("OwnerName");
        loliName = nbt.getString("LoliName");
        ListNBT list = nbt.getList("Sides", 10);
        for (int i = 0; i < 6; i++) {
            LinkSideConfig side = new LinkSideConfig();
            if (i < list.size()) side.read(list.getCompound(i));
            sides[i] = side;
        }
    }

    @Override
    public CompoundNBT save(CompoundNBT nbt) {
        super.save(nbt);
        if (owner != null) nbt.putUUID("Owner", owner);
        if (linkId != null) nbt.putUUID("LinkId", linkId);
        nbt.putString("OwnerName", ownerName);
        nbt.putString("LoliName", loliName);
        ListNBT list = new ListNBT();
        for (LinkSideConfig side : sides) {
            CompoundNBT entry = new CompoundNBT();
            side.write(entry);
            list.add(entry);
        }
        nbt.put("Sides", list);
        return nbt;
    }

    @Override
    public CompoundNBT getUpdateTag() {
        CompoundNBT nbt = new CompoundNBT();
        save(nbt);
        return nbt;
    }

    @Override
    public SUpdateTileEntityPacket getUpdatePacket() {
        return new SUpdateTileEntityPacket(worldPosition, 1, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SUpdateTileEntityPacket packet) {
        load(getBlockState(), packet.getUpdateTag());
    }
}
