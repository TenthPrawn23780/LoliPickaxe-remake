package com.anotherstar.lolipickaxe.combat;

import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 字节码自保护：记录本模组关键类的原始字节码；
 * 若后续转换/重转换传入的字节被外部改过，就返回原始字节把它恢复。
 *
 * <p>依据的是「类字节码完整性」这一通用条件，不识别任何模组身份。</p>
 */
public final class LoliSelfProtect {

    private LoliSelfProtect() {}

    private static final Map<String, byte[]> ORIGINAL = new ConcurrentHashMap<String, byte[]>();
    private static final Map<String, String> HASH = new ConcurrentHashMap<String, String>();
    private static final int MAX_ENTRIES = 4096;

    private static boolean protectedName(String name) {
        if (name == null) return false;
        return name.startsWith("com/anotherstar/lolipickaxe/");
    }

    /**
     * 在转换链最前面调用：返回非 null 表示应使用返回的字节（恢复原版），返回 null 表示未修改。
     */
    public static byte[] guard(String name, byte[] current) {
        if (name == null || current == null || !protectedName(name)) return null;
        try {
            String hash = sha256(current);
            byte[] stored = ORIGINAL.get(name);
            if (stored == null) {
                if (ORIGINAL.size() > MAX_ENTRIES) ORIGINAL.clear();
                ORIGINAL.put(name, current.clone());
                HASH.put(name, hash);
                try { LoliIntegrity.seal(name, current); } catch (Throwable ignored) {}
                return null;
            }
            String expected = HASH.get(name);
            if (expected != null && expected.equals(hash)) return null;
            // 被改过：恢复原始字节
            try { LoliIntegrity.verify(name, current); } catch (Throwable ignored) {}
            return stored.clone();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 主动校验并恢复（需要调用方自己 retransform）。 */
    public static byte[] original(String name) {
        byte[] b = ORIGINAL.get(name);
        return b == null ? null : b.clone();
    }

    public static void clear() {
        ORIGINAL.clear();
        HASH.clear();
    }

    private static String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }
}
