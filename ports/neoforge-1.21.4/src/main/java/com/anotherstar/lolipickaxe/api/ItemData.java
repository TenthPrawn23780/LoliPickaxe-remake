package com.anotherstar.lolipickaxe.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * 物品数据访问抽象：统一 1.20.1 的 NBT 与 1.21.x 的 DataComponents。
 *
 * <p>1.20.1 直接读写 {@code com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack)}；1.21 起 NBT 被 DataComponents 取代，
 * 但 {@code CUSTOM_DATA} 组件内部仍然是一个 CompoundTag，所以数据结构完全兼容。
 * 把所有 NBT 入口收敛到本接口后，1.21 只需换一份实现，业务代码与存档格式都不用改。</p>
 */
public interface ItemData {

    /** 取标签；不存在返回 null（与 1.20.1 getTag() 语义一致）。 */
    CompoundTag tag(ItemStack stack);

    /** 取或创建标签（与 1.20.1 getOrCreateTag() 语义一致）。 */
    CompoundTag editableTag(ItemStack stack);

    /** 写回标签（与 1.20.1 setTag() 语义一致）。 */
    void setTag(ItemStack stack, CompoundTag tag);

    /** 是否存在标签（与 1.20.1 hasTag() 语义一致）。 */
    boolean hasTag(ItemStack stack);

    /**
     * 读-改-写一步完成：等价 1.20.1 的 {@code stack.getOrCreateTag().put(...)}，
     * 但保证 1.21 的 {@code editableTag()} 副本一定写回（这是最容易丢数据的地方）。
     */
    default void mutate(ItemStack stack, java.util.function.Consumer<net.minecraft.nbt.CompoundTag> action) {
        net.minecraft.nbt.CompoundTag tag = editableTag(stack);
        if (tag == null) return;
        action.accept(tag);
        setTag(stack, tag);
    }
}
