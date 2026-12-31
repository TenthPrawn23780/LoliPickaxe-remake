package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 目标实体 NBT 伤害储存。
 *
 * <p>每个目标实体拥有 LoliDamageStores[]，每条记录一个攻击者：
 * UUID、Name、Normal、True、Execute。每 tick 对每条储存结算最多 1e305，按 20 次攻击结算，
 * 普通伤害与真实伤害分开，攻击者离线也继续。</p>
 */
public final class DamageStore {

    public static final String TAG_STORES = "LoliDamageStores";
    private static final String TAG_UUID = "AttackerUUID";
    private static final String TAG_NAME = "AttackerName";
    private static final String TAG_NORMAL = "Normal";
    private static final String TAG_TRUE = "True";
    private static final String TAG_EXECUTE = "Execute";

    public static final BigDecimal PER_TICK = BigDecimal.TEN.pow(305);
    /** 每 tick 结算次数：从 100 降到 20，降低服务器/客户端卡顿。 */
    public static final int HITS_PER_TICK = 20;
    /** 超过这个数值才进入 NBT 储存；以下直接结算。 */
    public static final BigDecimal STORE_THRESHOLD = BigDecimal.TEN.pow(305);
    public static final BigDecimal MAX = Factorial.MAX_BIG;

    /** UUID -> 维度索引；NBT 才是数据源，这里只用于快速找到已加载实体。 */
    private static final Map<UUID, ResourceKey<Level>> INDEX = new java.util.concurrent.ConcurrentHashMap<>();
    /** 有未结算真实伤害的实体：避免每次读血都解析上千米的 BigDecimal 字符串。 */
    private static final Map<UUID, Boolean> ACTIVE_TRUE = new java.util.concurrent.ConcurrentHashMap<>();
    /** 立即结算期间禁止再次进入伤害事件，避免事件递归。 */
    private static final ThreadLocal<Boolean> SETTLING = ThreadLocal.withInitial(() -> false);

    private DamageStore() {}

    public static boolean isSettling() {
        return SETTLING.get();
    }

    private static BigDecimal clamp(BigDecimal value) {
        if (value == null || value.signum() <= 0) return BigDecimal.ZERO;
        return value.compareTo(MAX) > 0 ? MAX : value;
    }

    public static void submit(Player attacker, LivingEntity target, BigDecimal normal, BigDecimal truth) {
        submit(attacker, target, normal, truth, false);
    }

    public static void submit(Player attacker, LivingEntity target, BigDecimal normal, BigDecimal truth, boolean execute) {
        if (attacker == null || target == null || target.level().isClientSide() || target.isRemoved()) return;
        if (target instanceof Player player && Protection.isProtectedExact(player)) return;
        BigDecimal n = clamp(normal);
        BigDecimal t = clamp(truth);
        if (n.signum() <= 0 && t.signum() <= 0) return;

        // 1e305 以下直接结算；超过部分才进 NBT，每 tick 最多 1e305，按 20 次攻击结算。
        BigDecimal immediateNormal = n.min(STORE_THRESHOLD);
        BigDecimal immediateTrue = t.min(STORE_THRESHOLD);
        n = n.subtract(immediateNormal);
        t = t.subtract(immediateTrue);
        boolean previous = SETTLING.get();
        SETTLING.set(true);
        try {
            if (immediateNormal.signum() > 0) LoliCombat.dealNormal(target, attacker, immediateNormal);
            if (immediateTrue.signum() > 0) LoliCombat.dealTrue(target, attacker, immediateTrue);
        } finally {
            SETTLING.set(previous);
        }
        if (execute && !target.isRemoved() && (!target.isAlive() || target.getHealth() <= 0.0F)) {
            if (attacker != null) AbsoluteAttack.start(target, attacker);
            else LoliCombat.forceKill(target, target.damageSources().genericKill());
            return;
        }
        if (n.signum() <= 0 && t.signum() <= 0) return;

        CompoundTag data = DamageStoreFiles.read(target.getUUID());
        ListTag stores = data.getList(TAG_STORES, 10);
        CompoundTag entry = null;
        for (int i = 0; i < stores.size(); i++) {
            CompoundTag candidate = stores.getCompound(i);
            if (candidate.hasUUID(TAG_UUID) && attacker.getUUID().equals(candidate.getUUID(TAG_UUID))) {
                entry = candidate;
                break;
            }
        }
        if (entry == null) {
            entry = new CompoundTag();
            entry.putUUID(TAG_UUID, attacker.getUUID());
            entry.putString(TAG_NAME, attacker.getGameProfile().getName());
            // 定义要求：记录开始储存的时间 + 7 位随机串。
            entry.putLong("StartTime", System.currentTimeMillis());
            java.util.Random rnd = new java.util.Random();
            StringBuilder sb = new StringBuilder(7);
            for (int ri = 0; ri < 7; ri++) sb.append(rnd.nextInt(10));
            entry.putString("Random", sb.toString());
            stores.add(entry);
        }
        entry.putString(TAG_NORMAL, clamp(read(entry, TAG_NORMAL).add(n)).toString());
        entry.putString(TAG_TRUE, clamp(read(entry, TAG_TRUE).add(t)).toString());
        entry.putBoolean(TAG_EXECUTE, entry.getBoolean(TAG_EXECUTE) || execute);
        data.put(TAG_STORES, stores);
        DamageStoreFiles.write(target.getUUID(), data);
        INDEX.put(target.getUUID(), target.level().dimension());
        // 注意：必须与「已存在的真实伤害」取并集，否则追加普通伤害会把标记覆盖成 false，
        // 导致真伤结算期间的血量锁失效。
        ACTIVE_TRUE.put(target.getUUID(), hasTrue(stores));
    }

    private static BigDecimal read(CompoundTag tag, String key) {
        try {
            return tag.contains(key) ? new BigDecimal(tag.getString(key)) : BigDecimal.ZERO;
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    /** 实体加入/区块加载时恢复索引。 */
    public static void register(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide()) return;
        CompoundTag data = DamageStoreFiles.read(entity.getUUID());
        if (data.contains(TAG_STORES) && !data.getList(TAG_STORES, 10).isEmpty()) {
            INDEX.put(entity.getUUID(), entity.level().dimension());
        }
    }

    public static void tick(MinecraftServer server) {
        if (server == null || INDEX.isEmpty()) return;
        Iterator<Map.Entry<UUID, ResourceKey<Level>>> iterator = INDEX.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, ResourceKey<Level>> indexed = iterator.next();
            ServerLevel level = server.getLevel(indexed.getValue());
            Entity entity = level == null ? null : level.getEntity(indexed.getKey());
            if (!(entity instanceof LivingEntity target)) {
                // 找不到实体 → 删除关于它的储存伤害。
                // 玩家死亡导致找不到不算：玩家还在线时保留，等重生后继续结算。
                if (server.getPlayerList().getPlayer(indexed.getKey()) != null) continue;
                DamageStoreFiles.clear(indexed.getKey());
                iterator.remove();
                continue;
            }
            if (target.isRemoved()) {
                DamageStoreFiles.clear(target.getUUID());
                iterator.remove();
                continue;
            }
            if (!target.isAlive()) {
                // 不强制判死/移除，交给原版死亡流程播放动画。
                DamageStoreFiles.clear(target.getUUID());
                iterator.remove();
                continue;
            }
            // 目标已经处于绝对防御：清掉历史储存，避免“先被写入、后拿到萝莉”继续结算。
            if (target instanceof Player protectedPlayer && Protection.isProtectedExact(protectedPlayer)) {
                DamageStoreFiles.clear(target.getUUID());
                iterator.remove();
                continue;
            }
            CompoundTag data = DamageStoreFiles.read(target.getUUID());
            ListTag stores = data.getList(TAG_STORES, 10);
            if (stores.isEmpty()) {
                DamageStoreFiles.clear(target.getUUID());
                iterator.remove();
                continue;
            }

            Player attacker = null;
            boolean changed = false;
            for (int i = stores.size() - 1; i >= 0; i--) {
                CompoundTag entry = stores.getCompound(i);
                UUID attackerId = entry.hasUUID(TAG_UUID) ? entry.getUUID(TAG_UUID) : null;
                // 每条记录单独解析，避免沿用上一条的攻击者导致归因错误。
                attacker = attackerId == null ? null : server.getPlayerList().getPlayer(attackerId);

                BigDecimal normal = read(entry, TAG_NORMAL);
                BigDecimal truth = read(entry, TAG_TRUE);
                BigDecimal normalBudget = normal.min(PER_TICK);
                BigDecimal truthBudget = truth.min(PER_TICK);
                // 每 tick 结算 100 次：每次按剩余次数均分本 tick 的伤害额度，总上限仍为 1e305/类型。
                for (int hit = 0; hit < HITS_PER_TICK && (normalBudget.signum() > 0 || truthBudget.signum() > 0); hit++) {
                    int remainingHits = HITS_PER_TICK - hit;
                    if (normalBudget.signum() > 0) {
                        BigDecimal chunk = hit == HITS_PER_TICK - 1 ? normalBudget
                                : normalBudget.divide(BigDecimal.valueOf(remainingHits), java.math.MathContext.DECIMAL128);
                        if (chunk.signum() <= 0) chunk = normalBudget;
                        target.invulnerableTime = 0;
                        boolean previousSettling = SETTLING.get();
                        SETTLING.set(true);
                        try {
                            LoliCombat.dealNormal(target, attacker, chunk);
                        } finally {
                            SETTLING.set(previousSettling);
                        }
                        normal = normal.subtract(chunk);
                        normalBudget = normalBudget.subtract(chunk);
                        changed = true;
                    }
                    if (!target.isRemoved() && !target.isAlive()) break;
                    if (truthBudget.signum() > 0) {
                        BigDecimal chunk = hit == HITS_PER_TICK - 1 ? truthBudget
                                : truthBudget.divide(BigDecimal.valueOf(remainingHits), java.math.MathContext.DECIMAL128);
                        if (chunk.signum() <= 0) chunk = truthBudget;
                        boolean previousSettling = SETTLING.get();
                        SETTLING.set(true);
                        try {
                            LoliCombat.dealTrue(target, attacker, chunk);
                        } finally {
                            SETTLING.set(previousSettling);
                        }
                        truth = truth.subtract(chunk);
                        truthBudget = truthBudget.subtract(chunk);
                        changed = true;
                    }
                    if (target.isRemoved() || !target.isAlive()) break;
                }
                if (!target.isRemoved() && !target.isAlive()) {
                    stores.remove(i);
                    changed = true;
                    continue;
                }
                entry.putString(TAG_NORMAL, normal.toString());
                entry.putString(TAG_TRUE, truth.toString());
                // 完全体攻击：允许清除/强制移除；普通真伤仍然只走原版 die。
                if (entry.getBoolean(TAG_EXECUTE) && LoliConfig.rootAttack
                        && !target.isRemoved() && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                    // 完全体：进入绝对攻击账本，重复结算直到目标真正死亡。
                    if (attacker != null) AbsoluteAttack.start(target, attacker);
                    else LoliCombat.forceKill(target, target.damageSources().genericKill());
                    stores.remove(i);
                    changed = true;
                    continue;
                }
                if (normal.signum() <= 0 && truth.signum() <= 0) {
                    stores.remove(i);
                    changed = true;
                }
            }
            if (changed) {
                if (stores.isEmpty()) DamageStoreFiles.clear(target.getUUID());
                else { data.put(TAG_STORES, stores); DamageStoreFiles.write(target.getUUID(), data); }
            }
            ACTIVE_TRUE.put(target.getUUID(), hasTrue(stores));
            if (stores.isEmpty() || target.isRemoved()) {
                ACTIVE_TRUE.remove(target.getUUID());
                iterator.remove();
            }
        }
    }

    /** 目标是否还有未结算的真实伤害；用于真伤期间锁住外部血量写入。 */
    public static boolean hasActiveTrue(LivingEntity target) {
        if (target == null) return false;
        // 快速路径：未登记过伤害储存的实体不读 NBT，避免影响普通生物/其他模组。
        if (!INDEX.containsKey(target.getUUID())) return false;
        return Boolean.TRUE.equals(ACTIVE_TRUE.get(target.getUUID()));
    }

    private static boolean hasTrue(ListTag stores) {
        for (int i = 0; i < stores.size(); i++) {
            if (read(stores.getCompound(i), TAG_TRUE).signum() > 0) return true;
        }
        return false;
    }

    /** 清理某个维度里已不再加载的伤害储存索引，避免长期运行后无限增长。 */
    public static void discardOffline(net.minecraft.server.level.ServerLevel level) {
        if (level == null || INDEX.isEmpty()) return;
        INDEX.entrySet().removeIf(entry -> {
            if (!entry.getValue().equals(level.dimension())) return false;
            net.minecraft.world.entity.Entity entity = level.getEntity(entry.getKey());
            if (entity != null) return false;
            ACTIVE_TRUE.remove(entry.getKey());
            return true;
        });
    }

    public static void discard(UUID target) {
        INDEX.remove(target);
        ACTIVE_TRUE.remove(target);
    }

    public static boolean isEmpty() {
        return INDEX.isEmpty();
    }
}
