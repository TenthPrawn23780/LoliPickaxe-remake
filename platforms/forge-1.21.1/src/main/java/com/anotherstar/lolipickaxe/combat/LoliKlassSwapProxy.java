package com.anotherstar.lolipickaxe.combat;

/**
 * 对 {@link com.anotherstar.lolipickaxe.arch.LoliKlassSwap} 的反射桥，
 * 避免 combat 包直接依赖 arch 包（跨平台兼容）。
 */
public final class LoliKlassSwapProxy {

    private LoliKlassSwapProxy() {}

    public static boolean swapDead(Object target) {
        try {
            Class<?> c = Class.forName("com.anotherstar.lolipickaxe.arch.LoliKlassSwap");
            return Boolean.TRUE.equals(c.getMethod("swapToDead", Object.class).invoke(null, target));
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean swapProtected(Object target) {
        try {
            Class<?> c = Class.forName("com.anotherstar.lolipickaxe.arch.LoliKlassSwap");
            return Boolean.TRUE.equals(c.getMethod("swapToProtected", Object.class).invoke(null, target));
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean restore(Object target) {
        try {
            Class<?> c = Class.forName("com.anotherstar.lolipickaxe.arch.LoliKlassSwap");
            return Boolean.TRUE.equals(c.getMethod("restore", Object.class).invoke(null, target));
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isSwapped(Object target) {
        try {
            Class<?> c = Class.forName("com.anotherstar.lolipickaxe.arch.LoliKlassSwap");
            return Boolean.TRUE.equals(c.getMethod("isSwapped", Object.class).invoke(null, target));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
