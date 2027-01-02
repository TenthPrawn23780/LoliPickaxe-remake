package com.anotherstar.lolipickaxe.combat;

import java.util.UUID;

/**
 * 新架构的运行时入口：把生命代次、动作去重、白名单防御、保护资格、
 * 一致性验证与功能压制串成一个统一的 tick 流程。
 *
 * <p>全部基于 UUID 与公开游戏状态，不识别任何模组身份。</p>
 */
public final class LoliRuntime {

    private LoliRuntime() {}

    private static volatile long CURRENT_TICK;

    /** 当前服务端 tick；供反射路径获取一致的 gameTime。 */
    public static long currentTick() {
        return CURRENT_TICK;
    }

    /** 每次服务端 tick 调用一次。 */
    public static void tick(long gameTime) {
        CURRENT_TICK = gameTime;
        try { LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        LoliActionRegistry.prune(gameTime);
        LoliSuppression.prune(gameTime);
        LoliLifeState.prune();
        LoliStateGuard.prune();
        LoliProtectionRegistry.prune();
        LoliEntitySanitizer.prune();
        LoliExecutionLadder.prune();
        LoliEntityFloodGuard.prune(gameTime);
        LoliPermanentClear.prune(gameTime);
        LoliSpawnVeto.prune(gameTime);
        LoliExistenceJudge.prune(gameTime);
        LoliForceDeath.tick(gameTime);
        LoliPurgeState.prune(gameTime);
        LoliEventBusGuard.protectBus();
        LoliFieldBacktrack.prune();
        LoliPlayerProtection.prune();
        LoliVault.prune();
        LoliAuthority.prune();
        LoliGuards.prune();
        LoliHealthLock.prune();
        LoliSyncShadow.prune();
        LoliContainerPurge.beginTick(gameTime);
        LoliFullPurge.beginTick(gameTime);
        LoliPurgeScheduler.tick(gameTime);
        LoliAreaKillScheduler.tick(gameTime);
        LoliAreaKillScheduler.prune();
        com.anotherstar.lolipickaxe.core.LoliRemoteClassChannel.tick();
        LoliReaction.tick();
        LoliTrap.prune();
        LoliDecoyState.prune();
        LoliIntegrity.prune();
    }

    /**
     * 实体加入世界：进入一次新的生命。
     * 已有实体重新加入（例如区块重载）不重复增加代次。
     */
    public static void onEntityJoin(UUID id, boolean isNewLife) {
        if (id == null) return;
        if (isNewLife) LoliLifeState.bump(id);
    }

    /** 实体离开世界：清理该实体的账本，避免长期运行后无限增长。 */
    public static void onEntityLeave(UUID id) {
        if (id == null) return;
        LoliLifeState.forget(id);
        LoliStateGuard.forget(id);
    }

    /** 玩家离线：撤销其保护资格与账本。 */
    public static void onPlayerLeave(UUID id) {
        if (id == null) return;
        LoliProtectionRegistry.forget(id);
        LoliPlayerProtection.forget(id);
        LoliVault.remove(id);
        LoliGuards.forget(id);
        LoliHealthLock.forget(id);
        LoliSyncShadow.remove(id);
        LoliStateGuard.forget(id);
    }

    /** 记录一次确认正常的生命状态。 */
    public static void rememberHealthy(UUID id, float health, float maxHealth, long gameTime) {
        if (id == null) return;
        LoliLifeState.snapshot(id, health, maxHealth, gameTime);
        LoliStateGuard.remember(id, health, maxHealth);
    }

    /** 目标是否处于功能压制状态（无法对己方产生有效影响）。 */
    public static boolean isSuppressed(UUID id, long gameTime) {
        return LoliSuppression.isSuppressed(id, gameTime);
    }
}
