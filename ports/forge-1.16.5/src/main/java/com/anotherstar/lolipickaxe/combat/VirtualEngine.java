package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 虚拟引擎：整个模组“读取层”的唯一状态源。
 *
 * <p>原版与其它模组读实体状态时走的是 {@code getHealth / isAlive / isRemoved /
 * isDeadOrDying / isInvulnerable / isInvulnerableTo}。这些方法在渲染与 tick 中
 * 每帧被调用成百上千次，因此这里只保存**每 tick 刷新一次的布尔快照**，
 * 任何注入点都只做一次哈希查询，绝不在热路径里扫描背包或实体。</p>
 *
 * <p>写入侧（setHealth / hurt / die / remove）与网络包侧（血量包、移除包、
 * 击杀界面包）同样以这份快照为准，保证“读、写、包”三层判定完全一致。</p>
 */
public final class VirtualEngine {

    /** 服务端：当前受绝对防御保护的玩家。 */
    private static final Set<UUID> SERVER_PROTECTED = ConcurrentHashMap.newKeySet();

    /** 客户端：本地玩家。 */
    private static volatile UUID localId;
    private static volatile boolean localProtected;

    private VirtualEngine() {}

    /* ---------------- 服务端快照 ---------------- */

    public static void serverRefresh(PlayerEntity player, boolean value) {
        if (player == null) return;
        UUID id = player.getUniqueID();
        if (value) SERVER_PROTECTED.add(id);
        else SERVER_PROTECTED.remove(id);
    }

    public static void serverForget(UUID id) {
        if (id != null) SERVER_PROTECTED.remove(id);
    }

    /** 只保留仍在线的受保护玩家，避免离线残留。 */
    public static void serverRetain(Set<UUID> online) {
        if (online == null) { SERVER_PROTECTED.clear(); return; }
        SERVER_PROTECTED.retainAll(online);
    }

    public static boolean serverProtected(UUID id) {
        return id != null && SERVER_PROTECTED.contains(id);
    }

    /* ---------------- 客户端快照 ---------------- */

    public static void clientRefresh(PlayerEntity player, boolean value) {
        if (player == null) {
            localId = null;
            localProtected = false;
            return;
        }
        localId = player.getUniqueID();
        localProtected = value;
    }

    public static boolean clientProtected(Object entity) {
        if (!localProtected) return false;
        UUID id = localId;
        if (!(entity instanceof PlayerEntity)) return false;
        PlayerEntity player = (PlayerEntity) entity;
        return id != null && id.equals(player.getUniqueID());
    }

    /* ---------------- 统一读判定 ---------------- */

    /** 服务端读层：萝莉实体恒为真，玩家查快照。 */
    public static boolean readProtected(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (entity instanceof PlayerEntity) { PlayerEntity player = (PlayerEntity) entity; return serverProtected(player.getUniqueID()); }
        return false;
    }

    /** 击杀账本中的目标。 */
    public static boolean condemned(LivingEntity entity) {
        return entity != null && AbsoluteAttack.isCondemned(entity.getUniqueID());
    }

    /** 服务端是否有任何受保护玩家（没有时所有注入点直接放行）。 */
    public static boolean hasServerProtected() {
        return !SERVER_PROTECTED.isEmpty();
    }

    public static boolean hasLocalProtected() {
        return localProtected;
    }
}
