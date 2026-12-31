package com.anotherstar.lolipickaxe.storage;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * 终极专属储藏室：一页 81 格，只存放普通/氪金萝莉。
 * 数据写在游戏目录（不是存档目录）下，因此跨存档；单机可用，服务器上仍可打开（各玩家各自一份）。
 */
public final class UltimateStorage {

    public static final int SLOTS = 81;

    /** 缓存每个玩家储物室里是否存在「氪金萝莉 / 满级普通萝莉」，写入时更新，读取时命中缓存避免反复读盘。 */
    private static final java.util.Map<UUID, Boolean> ULTIMATE_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<UUID, Boolean> PROTECTED_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    /** 储物室里是否有「阶乘 ≥3 或氪金萝莉」：这些持有者不会被实体萝莉攻击。 */
    private static final java.util.Map<UUID, Boolean> ATTACK_EXEMPT_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    private UltimateStorage() {}

    /** 储物室中是否有氪金萝莉：持有者可免疫实体萝莉攻击与其他负面行为（即使武器已收纳）。 */
    public static boolean hasUltimateLoli(UUID id) {
        return cached(id, ULTIMATE_CACHE, true);
    }

    /** 储物室中是否有氪金萝莉或「勇气之霎」满级普通萝莉。 */
    public static boolean hasProtectedLoli(UUID id) {
        return cached(id, PROTECTED_CACHE, false);
    }

    /** 储物室里是否有能豁免实体萝莉攻击的萝莉（阶乘 ≥3 或氪金萝莉）。 */
    public static boolean hasAttackExemptLoli(UUID id) {
        if (id == null) return false;
        Boolean value = ATTACK_EXEMPT_CACHE.get(id);
        if (value != null) return value;
        SimpleContainer container = new SimpleContainer(SLOTS);
        load(id, container);
        boolean has = scanAttackExempt(container, id);
        ATTACK_EXEMPT_CACHE.put(id, has);
        return has;
    }

    private static boolean scanAttackExempt(SimpleContainer container, UUID holder) {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (!usableBy(stack, holder)) continue;
            if (stack.getItem() instanceof LoliPickaxeItem || Factorial.level(stack) >= 3) return true;
        }
        return false;
    }

    private static boolean cached(UUID id, java.util.Map<UUID, Boolean> cache, boolean onlyUltimate) {
        if (id == null) return false;
        Boolean value = cache.get(id);
        if (value != null) return value;
        SimpleContainer container = new SimpleContainer(SLOTS);
        load(id, container);
        boolean has = scan(container, onlyUltimate, id);
        cache.put(id, has);
        return has;
    }

    private static boolean scan(SimpleContainer container, boolean onlyUltimate, UUID holder) {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (!usableBy(stack, holder)) continue;
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
            if (onlyUltimate) continue;
            if (LoliPickaxeLevels.get(stack, UpgradeType.OBSIDIAN) >= UpgradeType.OBSIDIAN.maxLevel) return true;
        }
        return false;
    }

    private static boolean usableBy(ItemStack stack, UUID holder) {
        if (stack.getItem() instanceof LoliPickaxeItem) return true;
        if (Factorial.level(stack) < 4) return true;
        if (!Factorial.creatorOnly(stack)) return true;
        UUID creator = Factorial.creator(stack);
        return creator == null || creator.equals(holder);
    }

    private static Path dir() {
        Path target = com.anotherstar.lolipickaxe.api.PlatformHolder.get().configDir()
                .resolve("LoliPickaxe-remake").resolve("ultimate");
        Path legacy = com.anotherstar.lolipickaxe.api.PlatformHolder.get().gameDir()
                .resolve("lolipickaxe_ultimate");
        if (!Files.exists(target) && Files.isDirectory(legacy)) {
            try {
                Files.createDirectories(target.getParent());
                Files.move(legacy, target);
            } catch (Exception ignored) {
                // 迁移失败时继续用旧目录，避免数据丢失。
                return legacy;
            }
        }
        return target;
    }

    private static Path file(UUID id) {
        return dir().resolve((id == null ? "unknown" : id.toString()) + ".nbt");
    }

    private static Path unlockFile(UUID id) {
        return dir().resolve((id == null ? "unknown" : id.toString()) + ".unlock");
    }

    /** 已解锁玩家缓存：避免每 16 tick 就做一次磁盘 stat。 */
    private static final java.util.Set<UUID> UNLOCKED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 玩家是否曾拥有过四级阶乘萝莉/氪金萝莉；解锁后永久有效，与当前背包无关。 */
    public static boolean isUnlocked(UUID id) {
        if (id == null) return false;
        if (UNLOCKED.contains(id)) return true;
        if (!Files.exists(unlockFile(id))) return false;
        UNLOCKED.add(id);
        return true;
    }

    /** 永久解锁专属储物室；重复调用无副作用。 */
    public static void unlock(UUID id) {
        if (id == null) return;
        try {
            Files.createDirectories(dir());
            Path marker = unlockFile(id);
            if (!Files.exists(marker)) Files.createFile(marker);
            UNLOCKED.add(id);
        } catch (Exception e) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 专属储物室解锁记录写入失败", e);
        }
    }

    /**
     * 把一件萝莉放进专属储物室的第一个空格并立即保存。
     * 只接受萝莉镐；储物室已满时返回 false，由调用方决定兜底方式。
     */
    public static boolean store(UUID id, ItemStack stack) {
        if (id == null || stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
        SimpleContainer container = new SimpleContainer(SLOTS);
        load(id, container);
        for (int i = 0; i < SLOTS; i++) {
            if (container.getItem(i).isEmpty()) {
                container.setItem(i, stack.copy());
                if (!save(id, container)) {
                    // 保存失败时不要谎报成功，让调用方把物品留在世界/背包里，避免“存进储物室就消失”。
                    container.setItem(i, ItemStack.EMPTY);
                    return false;
                }
                unlock(id);
                return true;
            }
        }
        return false;
    }

    public static void load(UUID id, SimpleContainer container) {
        for (int i = 0; i < SLOTS; i++) container.setItem(i, ItemStack.EMPTY);
        Path path = file(id);
        if (!Files.exists(path)) return;
        try (InputStream in = Files.newInputStream(path)) {
            CompoundTag root = NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            ListTag list = root.getList("Items", 10);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                int slot = entry.getByte("Slot") & 255;
                if (slot >= SLOTS) continue;
                ItemStack stack = ItemStack.parseOptional(com.anotherstar.lolipickaxe.api.Registries121.VANILLA, entry);
                if (!stack.isEmpty()) container.setItem(slot, stack);
            }
        } catch (Exception e) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 终极储藏室读取失败", e);
            // 读失败时先留一份备份：之后关闭界面会重新保存，原文件会被覆盖。
            try {
                Path backup = path.resolveSibling(path.getFileName() + ".corrupt");
                if (!Files.exists(backup)) Files.copy(path, backup);
            } catch (Exception ignored) {
                // 备份失败不影响主流程，至少日志里能查到。
            }
        }
    }

    public static boolean save(UUID id, SimpleContainer container) {
        if (id == null) return false;
        try {
            Files.createDirectories(dir());
            CompoundTag root = new CompoundTag();
            ListTag list = new ListTag();
            for (int i = 0; i < SLOTS; i++) {
                ItemStack stack = container.getItem(i);
                if (stack.isEmpty()) continue;
                CompoundTag entry = (CompoundTag) stack.save(com.anotherstar.lolipickaxe.api.Registries121.VANILLA, new CompoundTag());
                entry.putByte("Slot", (byte) i);
                list.add(entry);
            }
            root.put("Items", list);
            Path target = file(id);
            Path temp = target.resolveSibling(target.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(temp)) {
                NbtIo.writeCompressed(root, out);
            }
            // 先写临时文件再原子替换：写到一半崩服不会把原文件截断成空文件（等于清空储物室）。
            try {
                Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException notAtomic) {
                Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            // 写盘成功后才刷新缓存，避免保存失败时缓存与文件不一致。
            ULTIMATE_CACHE.put(id, scan(container, true, id));
            PROTECTED_CACHE.put(id, scan(container, false, id));
            ATTACK_EXEMPT_CACHE.put(id, scanAttackExempt(container, id));
            return true;
        } catch (Exception e) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 终极储藏室保存失败", e);
            return false;
        }
    }
}
