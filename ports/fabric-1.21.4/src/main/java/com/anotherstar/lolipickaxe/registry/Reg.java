package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

/** Fabric 版的注册结果引用：替代 Forge 的 RegistryObject，保留 get() 语义。 */
public final class Reg<T> {

    private final T value;

    public Reg(T value) { this.value = value; }

    public T get() { return value; }

    public boolean isPresent() { return value != null; }

    public static <T, I extends T> Reg<I> of(Registry<T> registry, String name, I value) {
        Registry.register(registry, ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, name), value);
        return new Reg<>(value);
    }
}
