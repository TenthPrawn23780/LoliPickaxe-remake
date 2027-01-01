package com.anotherstar.lolipickaxe.combat;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 多副本生命保险库：血量以多副本 + 多数票 + HMAC 校验保存。
 *
 * <p>即使外部改写某个副本或调用 setHealth，也能通过多数票恢复权威值。</p>
 */
public final class LoliVault {

    private LoliVault() {}

    private static final int REPLICAS = 5;
    private static final int QUORUM = 3;
    private static final int MAX_ENTRIES = 4096;

    private static final byte[] SECRET = new byte[32];
    static {
        new java.security.SecureRandom().nextBytes(SECRET);
    }

    private static final class Entry {
        final LoliVaultCore core = new LoliVaultCore();
        final float[] replicas = new float[REPLICAS];
        int seq;
        String mac = "";
        float lastGood;
        long updatedAt;
    }

    private static final Map<UUID, Entry> VAULTS = new ConcurrentHashMap<UUID, Entry>();

    /** 写入权威血量（带 HMAC 与多副本）。 */
    public static void set(UUID id, float health) {
        if (id == null || !Float.isFinite(health) || health < 0.0F) return;
        if (VAULTS.size() > MAX_ENTRIES) VAULTS.clear();
        Entry e = VAULTS.computeIfAbsent(id, k -> new Entry());
        synchronized (e) {
            e.seq++;
            e.lastGood = health;
            e.updatedAt = System.currentTimeMillis();
            for (int i = 0; i < REPLICAS; i++) e.replicas[i] = health;
            e.mac = mac(id, e.seq, health);
            e.core.store(health);
        }
    }

    /** 读取权威血量：多数票 + HMAC；不一致则返回 lastGood。 */
    public static float get(UUID id, float fallback) {
        if (id == null) return fallback;
        Entry e = VAULTS.get(id);
        if (e == null) return fallback;
        synchronized (e) {
            // 多数票
            float best = 0.0F;
            int bestCount = 0;
            for (int i = 0; i < REPLICAS; i++) {
                int count = 0;
                for (int j = 0; j < REPLICAS; j++) {
                    if (Float.compare(e.replicas[i], e.replicas[j]) == 0) count++;
                }
                if (count > bestCount) {
                    bestCount = count;
                    best = e.replicas[i];
                }
            }
            if (bestCount >= QUORUM) {
                String expect = mac(id, e.seq, best);
                if (expect.equals(e.mac)) {
                    float coreV = e.core.resolve(best);
                    if (Math.abs(coreV - best) > 1e-3F) LoliTrap.hit(49);
                    e.lastGood = best;
                    return best;
                }
            }
            // 校验失败：回退 lastGood，并修复副本
            if (Float.isFinite(e.lastGood) && e.lastGood >= 0.0F) {
                for (int i = 0; i < REPLICAS; i++) e.replicas[i] = e.lastGood;
                e.mac = mac(id, e.seq, e.lastGood);
                return e.lastGood;
            }
            return fallback;
        }
    }

    /** 是否存在保险库记录。 */
    public static boolean has(UUID id) {
        return id != null && VAULTS.containsKey(id);
    }

    public static void remove(UUID id) {
        if (id != null) VAULTS.remove(id);
    }

    public static void prune() {
        if (VAULTS.size() > MAX_ENTRIES) VAULTS.clear();
    }

    private static String mac(UUID id, int seq, float value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
            byte[] data = (id.toString() + ':' + seq + ':' + Float.floatToIntBits(value)).getBytes("UTF-8");
            byte[] out = mac.doFinal(data);
            StringBuilder sb = new StringBuilder(out.length * 2);
            for (byte b : out) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }
}
