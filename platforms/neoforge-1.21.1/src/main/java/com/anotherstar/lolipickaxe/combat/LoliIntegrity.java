package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 完整性：保存类字节码指纹基线，检测到被改动时触发修复池与陷阱。
 */
public final class LoliIntegrity {

    private LoliIntegrity() {}

    private static final Map<String, Long> BASELINE = new ConcurrentHashMap<String, Long>();
    private static final Map<String, byte[]> REPAIR = new ConcurrentHashMap<String, byte[]>();
    private static final int MAX = 4096;
    private static volatile int dirtySinceLastCheck;

    public static void seal(String className, byte[] bytes) {
        if (className == null || bytes == null) return;
        if (BASELINE.size() > MAX) BASELINE.clear();
        BASELINE.put(className, LoliCodeProof.hash(bytes));
        REPAIR.put(className, bytes.clone());
    }

    public static boolean verify(String className, byte[] current) {
        Long expect = BASELINE.get(className);
        if (expect == null) return true;
        long actual = LoliCodeProof.hash(current);
        if (actual != expect.longValue()) {
            dirtySinceLastCheck++;
            LoliTrap.hit(50);
            return false;
        }
        return true;
    }

    public static byte[] repairFor(String className) {
        byte[] b = REPAIR.get(className);
        return b == null ? null : b.clone();
    }

    public static void repair() {
        dirtySinceLastCheck = 0;
    }

    public static boolean dirtySinceLastCheck() {
        return dirtySinceLastCheck > 0;
    }

    public static void prune() {
        if (BASELINE.size() > MAX) BASELINE.clear();
        if (REPAIR.size() > MAX) REPAIR.clear();
    }
}
