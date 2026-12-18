package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.api.PlatformHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 溢出伤害的配置文件存储。
 *
 * <p>每条记录包含：开始储存的时间、7 位随机串、攻击者 UUID、被攻击者 UUID、
 * 普通伤害值、真实伤害值。文件放在 {@code config/LoliPickaxe-remake/overflow_damage/<目标UUID>.dat}。</p>
 *
 * <p>读写都走内存缓存；只有真正变化时才写盘（写入在后台线程执行，避免卡主线程）。</p>
 */
public final class DamageStoreFiles {

    private static final String DIR = "overflow_damage";
    private static final Map<UUID, CompoundTag> CACHE = new ConcurrentHashMap<>();
    private static final java.util.Set<UUID> DIRTY = ConcurrentHashMap.newKeySet();
    private static final java.util.concurrent.ExecutorService IO =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "LoliDamage-IO");
                t.setDaemon(true);
                return t;
            });

    private DamageStoreFiles() {}

    public static CompoundTag read(UUID target) {
        if (target == null) return new CompoundTag();
        CompoundTag cached = CACHE.get(target);
        if (cached != null) return cached;
        CompoundTag loaded = readFile(target);
        CACHE.put(target, loaded);
        return loaded;
    }

    public static void write(UUID target, CompoundTag data) {
        if (target == null || data == null) return;
        // 文件内容要求包含被攻击者的 UUID（其余字段在条目里：开始时间、随机串、攻击者 UUID、数值）。
        data.putUUID("TargetUUID", target);
        CACHE.put(target, data);
        DIRTY.add(target);
        flush(target);
    }

    public static void clear(UUID target) {
        if (target == null) return;
        CACHE.remove(target);
        DIRTY.remove(target);
        try {
            IO.execute(() -> {
                Path p = path(target);
                if (p != null) try { Files.deleteIfExists(p); } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
    }

    /** 立刻把该目标的脏数据写盘（后台线程）。 */
    public static void flush(UUID target) {
        if (target == null) return;
        CompoundTag data = CACHE.get(target);
        if (data == null) return;
        DIRTY.remove(target);
        final CompoundTag snapshot = data.copy();
        try {
            IO.execute(() -> writeFile(target, snapshot));
        } catch (Throwable ignored) {
            writeFile(target, snapshot);
        }
    }

    public static void flushAll() {
        for (UUID id : new java.util.ArrayList<>(DIRTY)) flush(id);
    }

    private static Path path(UUID target) {
        try {
            return PlatformHolder.get().configDir()
                    .resolve("LoliPickaxe-remake").resolve(DIR).resolve(target + ".dat");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static CompoundTag readFile(UUID target) {
        Path p = path(target);
        if (p == null || !Files.isRegularFile(p)) return new CompoundTag();
        try (InputStream in = Files.newInputStream(p)) {
            CompoundTag tag = NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            return tag == null ? new CompoundTag() : tag;
        } catch (Throwable ignored) {
            return new CompoundTag();
        }
    }

    private static void writeFile(UUID target, CompoundTag data) {
        Path p = path(target);
        if (p == null) return;
        try {
            Path parent = p.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path temp = p.resolveSibling(p.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(temp)) {
                NbtIo.writeCompressed(data, out);
            }
            Files.move(temp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (Throwable ignored) {}
    }
}
