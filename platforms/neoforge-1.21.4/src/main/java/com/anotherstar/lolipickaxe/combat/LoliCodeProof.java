package com.anotherstar.lolipickaxe.combat;

/**
 * 代码指纹：FNV-1a 64 位哈希，用于类/方法字节码完整性基线。
 */
public final class LoliCodeProof {

    private LoliCodeProof() {}

    public static long hash(byte[] data) {
        if (data == null) return 0L;
        long h = 0xCBF29CE484222325L;
        for (byte b : data) {
            h ^= (b & 0xFFL);
            h *= 0x100000001B3L;
        }
        return h;
    }

    public static String hex(long h) {
        return Long.toHexString(h);
    }
}
