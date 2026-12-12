package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.ReflectionBridge;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

/** Forge 实现：用官方映射名查方法。 */
public final class ForgeReflectionBridge implements ReflectionBridge {

    public static final ForgeReflectionBridge INSTANCE = new ForgeReflectionBridge();

    private ForgeReflectionBridge() {}

    @Override
    public java.lang.reflect.Method findMethod(Class<?> owner, String forgeName) {
        try {
            return ObfuscationReflectionHelper.findMethod(owner, forgeName);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
