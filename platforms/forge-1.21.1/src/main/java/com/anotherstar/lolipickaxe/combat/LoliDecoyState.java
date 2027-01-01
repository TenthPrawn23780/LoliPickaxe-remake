package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 诱饵状态：记录一份与真实血量偏移的诱饵值，用于检测篡改。
 */
public final class LoliDecoyState {

    private LoliDecoyState() {}

    private static final float OFFSET = 1234.567F;
    private static final Map<UUID, Float> DECOY = new ConcurrentHashMap<UUID, Float>();
    private static final int MAX = 4096;

    public static void publish(UUID id, float real) {
        if (id == null || !Float.isFinite(real)) return;
        if (DECOY.size() > MAX) DECOY.clear();
        DECOY.put(id, real + OFFSET);
    }

    public static boolean verify(UUID id, float real) {
        if (id == null) return true;
        Float d = DECOY.get(id);
        if (d == null) return true;
        return Math.abs((d - OFFSET) - real) < 1e-3F;
    }

    public static void remove(UUID id) {
        if (id != null) DECOY.remove(id);
    }

    public static void prune() {
        if (DECOY.size() > MAX) DECOY.clear();
    }
}
