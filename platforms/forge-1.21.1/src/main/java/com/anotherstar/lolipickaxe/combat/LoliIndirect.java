package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 间接句柄：血量/数值以随机旋转句柄存取，外部无法直接猜出真实字段。
 */
public final class LoliIndirect {

    private LoliIndirect() {}

    private static final int SLOT = (int) (Math.random() * 1024) + 64;
    private static final long MASK = 0x5DEECE66DL ^ System.nanoTime();
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final Map<Integer, Float> STORE = new ConcurrentHashMap<Integer, Float>();
    private static final int MAX = 4096;

    public static int put(float value) {
        if (STORE.size() > MAX) STORE.clear();
        int handle = rotate(SEQ.incrementAndGet());
        STORE.put(handle, value);
        return handle;
    }

    public static float take(int handle) {
        Float v = STORE.remove(handle);
        return v == null ? 0.0F : v;
    }

    private static int rotate(int x) {
        return Integer.rotateLeft(x * 0x9E3779B1, SLOT & 31) ^ (int) MASK;
    }
}
