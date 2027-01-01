package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 一次性授权：对敏感操作发放一次性 HMAC 令牌，消费后立即失效。
 */
public final class LoliAuthority {

    private LoliAuthority() {}

    private static final long TTL_MS = 50L;
    private static final byte[] SECRET = new byte[32];
    static {
        new java.security.SecureRandom().nextBytes(SECRET);
    }

    private static final Map<UUID, Grant> PENDING = new ConcurrentHashMap<UUID, Grant>();

    public static final class Grant {
        public final UUID nonce;
        final int identityHash;
        final long issuedAt;
        final String mac;
        Grant(UUID nonce, int identityHash, long issuedAt, String mac) {
            this.nonce = nonce;
            this.identityHash = identityHash;
            this.issuedAt = issuedAt;
            this.mac = mac;
        }
    }

    public static Grant issue(Object target) {
        if (target == null) return null;
        UUID nonce = UUID.randomUUID();
        int idh = System.identityHashCode(target);
        long now = System.currentTimeMillis();
        String mac = mac(nonce, idh, now);
        Grant g = new Grant(nonce, idh, now, mac);
        if (PENDING.size() > 2048) PENDING.clear();
        PENDING.put(nonce, g);
        return g;
    }

    public static boolean consume(Object target, Grant grant) {
        if (target == null || grant == null) return false;
        if (System.currentTimeMillis() - grant.issuedAt > TTL_MS) {
            PENDING.remove(grant.nonce);
            return false;
        }
        if (grant.identityHash != System.identityHashCode(target)) return false;
        if (!grant.mac.equals(mac(grant.nonce, grant.identityHash, grant.issuedAt))) return false;
        return PENDING.remove(grant.nonce) != null;
    }

    public static void prune() {
        if (PENDING.size() > 2048) PENDING.clear();
    }

    private static String mac(UUID nonce, int idh, long issuedAt) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
            byte[] data = (nonce.toString() + ':' + idh + ':' + issuedAt).getBytes("UTF-8");
            byte[] out = mac.doFinal(data);
            StringBuilder sb = new StringBuilder(out.length * 2);
            for (byte b : out) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }
}
