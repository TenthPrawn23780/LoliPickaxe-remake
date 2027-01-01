package com.anotherstar.lolipickaxe.combat;

/**
 * 统一防御流水线：把字段回溯、周期自愈、Guard 对象、生命锁与快照
 * 收敛成单一入口，供服务端 keepAlive 与客户端每帧调用。
 */
public final class LoliDefensePipeline {

    private LoliDefensePipeline() {}

    /** 服务端每 tick 防御流水线。 */
    public static void tick(Object entity) {
        if (entity == null) return;
        try { LoliFieldBacktrack.restore(entity); } catch (Throwable ignored) {}
        try { LoliProtectionScrubber.enforceTick(entity); } catch (Throwable ignored) {}
        try { LoliGuards.guardAttribute(entity); } catch (Throwable ignored) {}
        try { LoliHealthLock.checkAndFix(entity); } catch (Throwable ignored) {}
        try { LoliFieldBacktrack.snapshot(entity); } catch (Throwable ignored) {}
    }

    /** 客户端每帧防御流水线。 */
    public static void frame(Object entity) {
        if (entity == null) return;
        try { LoliProtectionScrubber.enforceFrame(entity); } catch (Throwable ignored) {}
    }
}
