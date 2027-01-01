package com.anotherstar.lolipickaxe.combat;

/**
 * 保险库核心：XOR 校验 + 旋转解码 + lastGood + 审计。
 */
public final class LoliVaultCore {

    private static final long CONST = 0x5DEECE66DL;

    private long a, b, c, d;
    private float lastGood;
    private int seq;
    private int audit;

    public synchronized void store(float value) {
        if (!Float.isFinite(value) || value < 0.0F) return;
        seq++;
        long bits = ((long) Float.floatToIntBits(value)) & 0xFFFFFFFFL;
        int rot = (int) ((seq * 13 + (System.nanoTime() & 63)) & 63);
        long mask = 0x9E3779B97F4A7C15L ^ (seq * 0x100000001B3L);
        a = Long.rotateLeft(bits, rot) ^ mask;
        b = mask;
        c = rot;
        d = a ^ b ^ c ^ CONST;
        lastGood = value;
    }

    public synchronized float resolve(float fallback) {
        if ((a ^ b ^ c ^ CONST) == d) {
            long bits = Long.rotateRight(a ^ b, (int) (c & 63)) & 0xFFFFFFFFL;
            float v = Float.intBitsToFloat((int) bits);
            if (Float.isFinite(v) && v >= 0.0F) {
                lastGood = v;
                return v;
            }
        }
        audit++;
        LoliTrap.hit(49);
        return lastGood > 0.0F ? lastGood : fallback;
    }

    public synchronized float lastGood() {
        return lastGood;
    }

    public synchronized int seq() {
        return seq;
    }

    public synchronized int auditCount() {
        return audit;
    }
}
