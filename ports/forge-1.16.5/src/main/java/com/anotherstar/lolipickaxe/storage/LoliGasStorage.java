package com.anotherstar.lolipickaxe.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

import java.math.BigInteger;

/**
 * 储物室的气体存储：只保存「气体注册名 + 数量」，**不引用任何 Mekanism 类型**。
 * <p>
 * 通用机械是 compileOnly 依赖，未安装时 JVM 解析到 {@code GasStack} / {@code Gas} 会抛
 * {@code NoClassDefFoundError}；因此这里保持纯数据实现，GasStack 与注册表查询全部放在
 * {@code compat/MekanismGas} 内部完成（那里本来就有 isLoaded 守卫 + Throwable 兜底）。
 * <p>
 * NBT 结构沿用旧存档：{@code LoliGases: [{Gas: "mekanism:hydrogen", Amount: "123"}]}，字段名不变。
 */
public final class LoliGasStorage {

    public static final String TAG_GASES = "LoliGases";
    public static final BigInteger MAX = BigInteger.TEN.pow(1000);

    /** 一条气体记录（纯数据，不含任何模组类型）。由 Java 16 记录类型降级为等价 final 类。 */
    public static final class Entry {
        private final String gasId;
        private final BigInteger amount;

        public Entry(String gasId, BigInteger amount) {
            // 原记录类型紧凑构造器的归一化逻辑，一行不改地搬进构造器。
            if (gasId == null) gasId = "";
            if (amount == null) amount = BigInteger.ZERO;
            this.gasId = gasId;
            this.amount = amount;
        }

        public String gasId() { return gasId; }
        public BigInteger amount() { return amount; }

        public boolean isEmpty() {
            return gasId.isEmpty() || amount.signum() <= 0;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Entry)) return false;
            Entry other = (Entry) o;
            return java.util.Objects.equals(gasId, other.gasId)
                    && java.util.Objects.equals(amount, other.amount);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(gasId, amount);
        }

        @Override
        public String toString() {
            return "Entry[gasId=" + gasId + ", amount=" + amount + "]";
        }
    }

    private LoliGasStorage() {}

    /** 存入指定注册名的气体；@return 实际存入量（可能因满仓少于请求值）。 */
    public static long insert(ItemStack pickaxe, String gasId, long amount) {
        if (pickaxe == null || gasId == null || gasId.isEmpty() || amount <= 0L) return 0L;
        CompoundTag tag = pickaxe.getOrCreateTag();
        ListTag list = tag.getList(TAG_GASES, 10);
        CompoundTag entry = null;
        for (int i = 0; i < list.size(); i++) {
            if (gasId.equals(list.getCompound(i).getString("Gas"))) {
                entry = list.getCompound(i);
                break;
            }
        }
        if (entry == null) {
            entry = new CompoundTag();
            entry.putString("Gas", gasId);
            list.add(entry);
        }
        BigInteger current = read(entry);
        BigInteger space = MAX.subtract(current);
        if (space.signum() <= 0) return 0L;
        BigInteger move = BigInteger.valueOf(amount).min(space);
        entry.putString("Amount", current.add(move).toString());
        tag.put(TAG_GASES, list);
        return move.longValue();
    }

    /** 取出指定注册名的气体；@return 实际取出量。 */
    public static long extract(ItemStack pickaxe, String gasId, long max) {
        if (pickaxe == null || gasId == null || gasId.isEmpty() || max <= 0L) return 0L;
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return 0L;
        ListTag list = tag.getList(TAG_GASES, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!gasId.equals(entry.getString("Gas"))) continue;
            BigInteger current = read(entry);
            BigInteger take = current.min(BigInteger.valueOf(max));
            if (take.signum() <= 0) return 0L;
            BigInteger left = current.subtract(take);
            if (left.signum() <= 0) {
                // 抽空就删条目，避免 0 数量条目长期占用特殊格。
                list.remove(i);
            } else {
                entry.putString("Amount", left.toString());
            }
            tag.put(TAG_GASES, list);
            return take.longValue();
        }
        return 0L;
    }

    /** 取出任意一种气体，最多 max；返回空条目表示没有可取的。 */
    public static Entry extractAny(ItemStack pickaxe, long max) {
        if (pickaxe == null || max <= 0L) return new Entry("", BigInteger.ZERO);
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return new Entry("", BigInteger.ZERO);
        ListTag list = tag.getList(TAG_GASES, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            BigInteger current = read(entry);
            if (current.signum() <= 0) continue;
            String gasId = entry.getString("Gas");
            if (gasId.isEmpty()) continue;
            BigInteger take = current.min(BigInteger.valueOf(max));
            if (take.signum() <= 0) continue;
            BigInteger left = current.subtract(take);
            if (left.signum() <= 0) {
                list.remove(i);
            } else {
                entry.putString("Amount", left.toString());
            }
            tag.put(TAG_GASES, list);
            return new Entry(gasId, take);
        }
        return new Entry("", BigInteger.ZERO);
    }

    /** 把指定气体移到列表最前，链接方块输出时优先取它。 */
    public static void prioritize(ItemStack pickaxe, String gasId) {
        if (pickaxe == null || gasId == null || gasId.isEmpty()) return;
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return;
        ListTag list = tag.getList(TAG_GASES, 10);
        CompoundTag found = null;
        for (int i = 0; i < list.size(); i++) {
            if (gasId.equals(list.getCompound(i).getString("Gas"))) {
                found = list.getCompound(i).copy();
                list.remove(i);
                break;
            }
        }
        if (found == null) return;
        ListTag reordered = new ListTag();
        reordered.add(found);
        for (int i = 0; i < list.size(); i++) reordered.add(list.getCompound(i));
        tag.put(TAG_GASES, reordered);
    }

    /** 读取全部气体条目（纯数据），用于储物室界面显示。 */
    public static java.util.List<Entry> listEntries(ItemStack pickaxe) {
        java.util.List<Entry> out = new java.util.ArrayList<>();
        if (pickaxe == null) return out;
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return out;
        ListTag list = tag.getList(TAG_GASES, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String gasId = entry.getString("Gas");
            if (gasId.isEmpty()) continue;
            BigInteger amount = read(entry);
            if (amount.signum() <= 0) continue;
            out.add(new Entry(gasId, amount));
        }
        return out;
    }

    /** 所有气体总量，供界面/统计使用。 */
    public static BigInteger totalAmount(ItemStack pickaxe) {
        BigInteger total = BigInteger.ZERO;
        for (Entry entry : listEntries(pickaxe)) total = total.add(entry.amount());
        return total;
    }

    private static BigInteger read(CompoundTag entry) {
        try {
            return new BigInteger(entry.getString("Amount")).max(BigInteger.ZERO).min(MAX);
        } catch (Exception e) {
            return BigInteger.ZERO;
        }
    }
}
