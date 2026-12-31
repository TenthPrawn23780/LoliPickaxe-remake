package com.anotherstar.lolipickaxe.entity;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.api.PlatformHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 实体萝莉的配置文件存储。
 *
 * <p>每个实体萝莉在 {@code config/LoliPickaxe-remake/loli_entities/<UUID>.dat} 有一份记录：
 * 所在维度、位置、状态与完整 NBT。配置文件在 {@code config/} 下，所以实体萝莉可以跨存档存在。</p>
 *
 * <ul>
 *   <li>有配置但实体不见 → 在记录的位置重新创建。</li>
 *   <li>实体存在但没配置 → 删除该实体（由 {@link #register} 在生成时先建配置，避免生物蛋生成被误删）。</li>
 *   <li>请出 = 建配置；萝莉退散 = 删配置。</li>
 * </ul>
 */
public final class LoliEntityRegistry {

    private static final String DIR = "loli_entities";
    private static final Map<UUID, CompoundTag> CACHE = new ConcurrentHashMap<>();
    private static final java.util.Set<UUID> DIRTY = ConcurrentHashMap.newKeySet();

    private LoliEntityRegistry() {}

    private static Path dir() {
        try {
            return PlatformHolder.get().configDir().resolve("LoliPickaxe-remake").resolve(DIR);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Path file(UUID id) {
        Path d = dir();
        return d == null ? null : d.resolve(id + ".dat");
    }

    /** 生成时立刻写配置（必须在实体加入世界之前/同时完成）。 */
    public static void register(LoliEntity entity) {
        if (entity == null || entity.level() == null || entity.level().isClientSide()) return;
        UUID id = entity.getUUID();
        CompoundTag data = CACHE.get(id);
        if (data == null) {
            data = new CompoundTag();
            CACHE.put(id, data);
        }
        snapshot(entity, data);
        DIRTY.add(id);
    }

    /** 请出/召唤：确保配置存在。 */
    public static void ensure(LoliEntity entity) {
        register(entity);
    }

    /** 萝莉退散：删除配置。 */
    public static void unregister(UUID id) {
        if (id == null) return;
        CACHE.remove(id);
        DIRTY.remove(id);
        Path p = file(id);
        if (p != null) {
            try { Files.deleteIfExists(p); } catch (Throwable ignored) {}
        }
    }

    /** 清除所有配置（萝莉退散）。 */
    public static void clearAll() {
        for (UUID id : new java.util.ArrayList<>(CACHE.keySet())) unregister(id);
        Path d = dir();
        if (d != null && Files.isDirectory(d)) {
            try (java.util.stream.Stream<Path> s = Files.list(d)) {
                s.forEach(p -> { try { Files.deleteIfExists(p); } catch (Throwable ignored) {} });
            } catch (Throwable ignored) {}
        }
    }

    /** 实体加载时调用：更新记录的位置/状态。 */
    public static void touch(LoliEntity entity) {
        if (entity == null || entity.level() == null || entity.level().isClientSide()) return;
        CompoundTag data = CACHE.get(entity.getUUID());
        if (data == null) {
            // 旧存档里已有实体但没有配置：补建，避免误删。
            register(entity);
            return;
        }
        snapshot(entity, data);
        DIRTY.add(entity.getUUID());
    }

    private static void snapshot(LoliEntity entity, CompoundTag data) {
        data.putUUID("UUID", entity.getUUID());
        data.putString("Dimension", entity.level().dimension().location().toString());
        data.putDouble("X", entity.getX());
        data.putDouble("Y", entity.getY());
        data.putDouble("Z", entity.getZ());
        CompoundTag saved = new CompoundTag();
        entity.saveWithoutId(saved);
        data.put("State", saved);
    }    /** 每 20 tick 调用：写盘、按配置重建丢失的实体、删除没有配置的多余实体。 */
    public static void tick(MinecraftServer server) {
        if (server == null) return;
        // 每 tick 检查实体是否被外部按类清理并立即补回；写盘仍保持 20 tick 一次。
        if (server.getTickCount() % 20 == 0) flush();
        // 1) 有配置但实体不在（且所在区块已加载）→ 在记录位置重建。
        for (UUID id : new java.util.ArrayList<>(CACHE.keySet())) {
            CompoundTag data = CACHE.get(id);
            if (data == null) continue;
            String dim = data.getString("Dimension");
            ServerLevel level = null;
            for (ServerLevel l : server.getAllLevels()) {
                if (l.dimension().location().toString().equals(dim)) { level = l; break; }
            }
            if (level == null) continue;
            Entity existing = level.getEntity(id);
            if (existing != null) continue;
            net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(
                    (int) Math.floor(data.getDouble("X")),
                    (int) Math.floor(data.getDouble("Y")),
                    (int) Math.floor(data.getDouble("Z")));
            // 区块没加载时实体只是“还在存档里”，不能当成丢失而重复生成。
            if (!level.isLoaded(pos)) continue;
            spawnFrom(level, data);
        }
        // 2) 有实体却没有配置 → 删除该实体萝莉（请出/退散删配置后即走这条）。
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getEntities().getAll()) {
                if (!(entity instanceof LoliEntity)) continue;
                if (!CACHE.containsKey(entity.getUUID())) LoliEntity.removeInternally((LoliEntity) entity);
            }
        }
    }

    private static void spawnFrom(ServerLevel level, CompoundTag data) {
        try {
            CompoundTag state = data.getCompound("State");
            LoliEntity entity = com.anotherstar.lolipickaxe.registry.ModEntities.LOLI.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (entity == null) return;
            entity.load(state);
            entity.setUUID(data.getUUID("UUID"));
            entity.moveTo(data.getDouble("X"), data.getDouble("Y"), data.getDouble("Z"), entity.getYRot(), entity.getXRot());
            level.addFreshEntity(entity);
        } catch (Throwable ignored) {}
    }

    public static void flush() {
        for (UUID id : new java.util.ArrayList<>(DIRTY)) {
            CompoundTag data = CACHE.get(id);
            DIRTY.remove(id);
            if (data == null) continue;
            Path p = file(id);
            if (p == null) continue;
            try {
                Files.createDirectories(p.getParent());
                Path temp = p.resolveSibling(p.getFileName() + ".tmp");
                try (OutputStream out = Files.newOutputStream(temp)) { NbtIo.writeCompressed(data, out); }
                Files.move(temp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Throwable ignored) {}
        }
    }

    /** 启动时把配置文件读进缓存。 */
    public static void loadAll() {
        CACHE.clear();
        Path d = dir();
        if (d == null || !Files.isDirectory(d)) return;
        try (java.util.stream.Stream<Path> s = Files.list(d)) {
            s.filter(p -> p.getFileName().toString().endsWith(".dat")).forEach(p -> {
                try (InputStream in = Files.newInputStream(p)) {
                    CompoundTag tag = NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                    if (tag != null && tag.hasUUID("UUID")) CACHE.put(tag.getUUID("UUID"), tag);
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
    }
}
