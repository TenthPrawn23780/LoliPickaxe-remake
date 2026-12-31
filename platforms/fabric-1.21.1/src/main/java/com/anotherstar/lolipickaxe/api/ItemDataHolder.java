package com.anotherstar.lolipickaxe.api;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** 物品数据实现的注入点；1.21.1 默认用 DataComponents.CUSTOM_DATA 承载原 CompoundTag。 */
public final class ItemDataHolder {

    private static volatile ItemData instance;

    private ItemDataHolder() {}

    public static void install(ItemData impl) {
        if (impl != null) instance = impl;
    }

    public static ItemData get() {
        ItemData current = instance;
        if (current != null) return current;
        synchronized (ItemDataHolder.class) {
            if (instance == null) instance = new NbtItemData();
            return instance;
        }
    }

    /**
     * 1.21.1 默认实现：DataComponents.CUSTOM_DATA 内部仍是 CompoundTag，
     * 所以 1.20.1 存档里的 NBT 结构（等级、伤害储存、储物页等）可以原样复用。
     * editableTag() 返回副本，调用方修改后必须显式 setTag() 写回。
     */
    /**
     * 1.21.x 实现：DataComponents.CUSTOM_DATA。
     *
     * <p><b>必须返回「活标签」。</b>1.20.1 的 {@code getTag()/getOrCreateTag()} 返回物品上真实的
     * CompoundTag，业务代码大量使用 {@code editableTag(stack).putString(...)}、
     * {@code tag.getCompound(K).putInt(...)} 这类就地修改。
     * 1.21 的 {@code CustomData} 是不可变包装，{@code of(tag)} 内部还会再 {@code copy()} 一次，
     * 若直接返回 {@code copyTag()}，所有就地修改都会写进临时副本并静默丢失
     * （页码 CurPage、制作者 LoliCreator、黑名单、卡册图片 id、特殊格布局等全都存不下来）。</p>
     *
     * <p>因此这里返回 {@link LiveTag}：任何写入都会立刻 {@code stack.set(...)} 写回物品；
     * {@code getCompound} 也返回同样会写回的嵌套视图，与 1.20.1 语义一致。</p>
     */
    private static final class NbtItemData implements ItemData {
        @Override public CompoundTag tag(ItemStack stack) {
            if (stack == null) return null;
            var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            return data == null ? null : new LiveTag(stack, data.copyTag());
        }
        @Override public CompoundTag editableTag(ItemStack stack) {
            if (stack == null) return new CompoundTag();
            var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            return new LiveTag(stack, data == null ? new CompoundTag() : data.copyTag());
        }
        @Override public void setTag(ItemStack stack, CompoundTag tag) {
            if (stack == null) return;
            if (tag == null || tag.isEmpty()) {
                stack.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            } else {
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(tag));
            }
        }
        @Override public boolean hasTag(ItemStack stack) {
            return stack != null && stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        }
    }

    /**
     * 写回物品的 CompoundTag 视图。
     *
     * <p>{@code putInt/putString/...} 在原版里直接写内部 Map、不走 {@code put(String, Tag)}，
     * 所以这些方法必须逐个覆盖，否则修改不会触发写回。</p>
     */
    private static final class LiveTag extends CompoundTag {

        private final ItemStack stack;
        /** 非空表示这是某个父标签的子视图，写回时交给父级。 */
        private final LiveTag parent;
        private final String parentKey;

        LiveTag(ItemStack stack, CompoundTag base) {
            this(stack, null, null, base);
        }

        private LiveTag(ItemStack stack, LiveTag parent, String parentKey, CompoundTag base) {
            this.stack = stack;
            this.parent = parent;
            this.parentKey = parentKey;
            for (String key : base.getAllKeys()) super.put(key, base.get(key).copy());
        }

        private void flush() {
            if (parent != null) parent.put(parentKey, this);
            else stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(this));
        }

        @Override public Tag put(String key, Tag value) {
            Tag old = super.put(key, value); flush(); return old;
        }
        @Override public void putByte(String key, byte value) { super.putByte(key, value); flush(); }
        @Override public void putShort(String key, short value) { super.putShort(key, value); flush(); }
        @Override public void putInt(String key, int value) { super.putInt(key, value); flush(); }
        @Override public void putLong(String key, long value) { super.putLong(key, value); flush(); }
        @Override public void putFloat(String key, float value) { super.putFloat(key, value); flush(); }
        @Override public void putDouble(String key, double value) { super.putDouble(key, value); flush(); }
        @Override public void putString(String key, String value) { super.putString(key, value); flush(); }
        @Override public void putBoolean(String key, boolean value) { super.putBoolean(key, value); flush(); }
        @Override public void putUUID(String key, java.util.UUID value) { super.putUUID(key, value); flush(); }
        @Override public void putByteArray(String key, byte[] value) { super.putByteArray(key, value); flush(); }
        @Override public void putIntArray(String key, int[] value) { super.putIntArray(key, value); flush(); }
        @Override public void putLongArray(String key, long[] value) { super.putLongArray(key, value); flush(); }
        @Override public void remove(String key) { super.remove(key); flush(); }

        @Override public CompoundTag getCompound(String key) {
            return new LiveTag(stack, this, key, super.getCompound(key));
        }
    }

}
