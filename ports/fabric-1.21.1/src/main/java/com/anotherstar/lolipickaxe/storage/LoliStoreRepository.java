package com.anotherstar.lolipickaxe.storage;

import com.anotherstar.lolipickaxe.api.ItemDataHolder;
import com.anotherstar.lolipickaxe.api.PlatformHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 储物室内容的动态文件仓库。
 *
 * <p>物品不再存在萝莉镐的 NBT / 数据组件里，物品上只留一个编号 {@link #TAG_ID}。
 * 真正的页数据、当前页、特殊格布局都在以编号命名的独立文件里：</p>
 *
 * <ul>
 *   <li>主目录：{@code <config>/LoliPickaxe-remake/<编号>.dat}</li>
 *   <li>备份目录：{@code saves/<世界>/LoliPickaxe-remake/<编号>.dat}</li>
 *   <li>读取优先主目录，主目录缺失再读备份；从备份读到时回写主目录。</li>
 *   <li>任何写入都会同时更新两个目录（有世界目录时）。</li>
 * </ul>
 *
 * <p>编号 = 首次加载存储升级的玩家 UUID + 100 位随机串 + 当前时间戳。</p>
 */
public final class LoliStoreRepository {

    /** 物品上只保留这一个编号。 */
    public static final String TAG_ID = "LoliStoreId";

    private static final String DIR_NAME = "LoliPickaxe-remake";
    private static final int RANDOM_LEN = 100;
    private static final char[] ALPHABET =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String UNKNOWN_OWNER = "00000000000000000000000000000000";

    /** 编号 -> 内存中的页数据（与磁盘保持同步）。 */
    private static final Map<String, CompoundTag> CACHE = new ConcurrentHashMap<>();
    /** 编号 -> 上次真正写盘的时间，用于节流。 */
    private static final Map<String, Long> LAST_WRITE = new ConcurrentHashMap<>();
    /** 因节流而尚未写盘的编号。 */
    private static final java.util.Set<String> DIRTY = ConcurrentHashMap.newKeySet();
    /** 同一编号的最小写盘间隔。 */
    private static final long MIN_INTERVAL_MS = 500L;
    /** 单线程写盘队列：所有磁盘 I/O 都离开主线程。 */
    private static final java.util.concurrent.ExecutorService IO =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "LoliStore-IO");
                t.setDaemon(true);
                return t;
            });

    private LoliStoreRepository() {}

    /* ---------------- 编号 ---------------- */

    /** 取编号；没有就按「玩家 UUID + 100 位随机 + 时间」生成并写回物品。 */
    public static String ensureId(ItemStack stack, UUID owner) {
        if (stack == null || stack.isEmpty()) return null;
        CompoundTag tag = ItemDataHolder.get().tag(stack);
        String existing = tag == null ? null : tag.getString(TAG_ID);
        if (existing != null && !existing.isEmpty()) {
            // 之前可能在没有玩家信息时生成过（UUID 段全是 0）。
            // 现在拿到真实玩家、且该编号还没落盘，就按玩家 UUID 重新生成。
            if (owner != null && existing.startsWith(UNKNOWN_OWNER) && !exists(existing)) {
                String rebound = newId(owner);
                CompoundTag edit = ItemDataHolder.get().editableTag(stack);
                edit.putString(TAG_ID, rebound);
                ItemDataHolder.get().setTag(stack, edit);
                return rebound;
            }
            return existing;
        }

        String id = newId(owner);
        CompoundTag edit = ItemDataHolder.get().editableTag(stack);
        edit.putString(TAG_ID, id);
        ItemDataHolder.get().setTag(stack, edit);
        return id;
    }

    public static String idOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CompoundTag tag = ItemDataHolder.get().tag(stack);
        String id = tag == null ? null : tag.getString(TAG_ID);
        return id == null || id.isEmpty() ? null : id;
    }

    private static String newId(UUID owner) {
        StringBuilder sb = new StringBuilder(36 + RANDOM_LEN + 16);
        sb.append(owner == null ? UNKNOWN_OWNER
                : owner.toString().replace("-", ""));
        for (int i = 0; i < RANDOM_LEN; i++) sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        sb.append(System.currentTimeMillis());
        return sb.toString();
    }

    /* ---------------- 读写 ---------------- */

    /**
     * 取该镐子的页数据（内存缓存）。
     *
     * <p>第一次访问时：优先主目录，其次备份目录；两者都没有就返回空标签。
     * 旧版本把页数据直接存在物品上的，这里会一次性搬到文件里并清掉物品上的旧数据。</p>
     */
    public static CompoundTag load(ItemStack stack, UUID owner) {
        String id = ensureId(stack, owner);
        if (id == null) return new CompoundTag();
        CompoundTag cached = CACHE.get(id);
        if (cached != null) return cached;

        CompoundTag data = read(id);
        if (data == null) {
            // 迁移：旧存档把页数据写在物品上。
            CompoundTag itemTag = ItemDataHolder.get().tag(stack);
            data = itemTag == null ? new CompoundTag() : itemTag.copy();
            // 只保留储物室相关的键，其它（等级/制作者/黑名单）仍留在物品上。
            CompoundTag migrated = new CompoundTag();
            for (String key : new String[] {PagedPickaxeStorage.TAG_PAGES, "LoliSpecialLayout"}) {
                if (data.contains(key)) migrated.put(key, data.get(key).copy());
            }
            data = migrated;
            if (!data.isEmpty()) write(id, data);
            stripLegacyKeys(stack);
        }
        CACHE.put(id, data);
        return data;
    }

    /**
     * 把该镐子对应的页数据写盘（主目录 + 备份目录）。
     *
     * <p><b>带节流</b>：储物室操作可能被高频调用（例如链接方块每 tick 取一次物品、
     * 挖掘时连续自动收纳）。每次都压缩写两个文件会直接把服务器线程堵死，
     * 表现为「画面正常但游戏逻辑卡住、连退出都卡在退出界面」。
     * 因此同一编号在 {@link #MIN_INTERVAL_MS} 内只真正写一次，其余只标脏，
     * 由下一次 flush 或 {@link #flushDirty()} 补写。</p>
     */
    public static void flush(ItemStack stack) {
        String id = idOf(stack);
        if (id == null) return;
        flushId(id);
        flushDirty();
    }

    private static void flushId(String id) {
        CompoundTag data = CACHE.get(id);
        if (data == null) return;
        long now = System.currentTimeMillis();
        Long last = LAST_WRITE.get(id);
        if (last != null && now - last < MIN_INTERVAL_MS) {
            DIRTY.add(id);
            return;
        }
        LAST_WRITE.put(id, now);
        DIRTY.remove(id);
        write(id, data);
    }

    /** 补写因节流而暂存的脏数据（服务端 tick / 关界面 / 世界保存时调用）。 */
    public static void flushDirty() {
        if (DIRTY.isEmpty()) return;
        for (String id : new java.util.ArrayList<>(DIRTY)) {
            CompoundTag data = CACHE.get(id);
            if (data == null) { DIRTY.remove(id); continue; }
            long now = System.currentTimeMillis();
            Long last = LAST_WRITE.get(id);
            // 仍在节流窗口内的不写，避免刚标脏就被立刻写掉、节流失效。
            if (last != null && now - last < MIN_INTERVAL_MS) continue;
            DIRTY.remove(id);
            LAST_WRITE.put(id, now);
            write(id, data);
        }
    }

    /** 写全部缓存（世界保存 / 服务端关闭时调用）。 */
    public static void flushAll() {
        for (Map.Entry<String, CompoundTag> e : CACHE.entrySet()) write(e.getKey(), e.getValue());
    }

    /** 该编号是否有任何已落盘数据（用于删除镐子时清理）。 */
    public static boolean exists(String id) {
        if (id == null || id.isEmpty()) return false;
        Path main = mainPath(id);
        if (main != null && Files.isRegularFile(main)) return true;
        Path backup = backupPath(id);
        return backup != null && Files.isRegularFile(backup);
    }

    /* ---------------- 内部 ---------------- */

    private static Path mainPath(String id) {
        try {
            return PlatformHolder.get().configDir().resolve(DIR_NAME).resolve(id + ".dat");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Path backupPath(String id) {
        try {
            Path world = PlatformHolder.get().worldDir();
            if (world == null) return null;
            return world.resolve(DIR_NAME).resolve(id + ".dat");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static CompoundTag read(String id) {
        Path main = mainPath(id);
        if (main != null && Files.isRegularFile(main)) {
            CompoundTag tag = readFile(main);
            if (tag != null) return tag;
        }
        Path backup = backupPath(id);
        if (backup != null && Files.isRegularFile(backup)) {
            CompoundTag tag = readFile(backup);
            // 从备份读到就回填主目录，保证下次直接命中主目录。
            if (tag != null && main != null) writeFile(main, tag);
            return tag;
        }
        return null;
    }

    /**
     * 异步写盘。
     *
     * <p><b>绝不能在主线程做压缩写文件</b>：储物室 NBT 里每个数量都是最长 1000 位的
     * BigInteger 字符串，页多时整份数据很大，压缩 + 写两个文件足以让服务器线程停顿数百毫秒，
     * 表现为「取出物品后立刻卡住、画面正常但逻辑卡死、退出卡在退出界面」。
     * 这里先拷贝一份快照，交给单线程后台执行，主线程只做一次内存拷贝。</p>
     */
    private static void write(String id, CompoundTag data) {
        if (data == null) return;
        final CompoundTag snapshot = data.copy();
        try {
            IO.execute(() -> writeNow(id, snapshot));
        } catch (Throwable ignored) {
            writeNow(id, snapshot);
        }
    }

    /** 真正落盘（只在后台线程或关闭流程里调用）。 */
    private static void writeNow(String id, CompoundTag data) {
        if (data == null) return;
        Path main = mainPath(id);
        if (main != null) writeFile(main, data);
        Path backup = backupPath(id);
        if (backup != null) writeFile(backup, data);
    }

    private static CompoundTag readFile(Path path) {
        try (InputStream in = Files.newInputStream(path)) {
            return NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void writeFile(Path path, CompoundTag data) {
        try {
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(temp)) {
                NbtIo.writeCompressed(data, out);
            }
            Files.move(temp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Throwable ignored) {
            // 写盘失败不影响内存中的储物室，下次操作会重试。
        }
    }

    /** 物品上不再保留页数据，只留编号。 */
    private static void stripLegacyKeys(ItemStack stack) {
        CompoundTag itemTag = ItemDataHolder.get().tag(stack);
        if (itemTag == null) return;
        if (!itemTag.contains(PagedPickaxeStorage.TAG_PAGES)
                && !itemTag.contains("LoliSpecialLayout")) return;
        CompoundTag edit = ItemDataHolder.get().editableTag(stack);
        edit.remove(PagedPickaxeStorage.TAG_PAGES);
        edit.remove("LoliSpecialLayout");
        ItemDataHolder.get().setTag(stack, edit);
    }
}
