package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.bridge.EventBus;

/**
 * 新事件层的统一注册入口。
 *
 * <p>在 {@code LoliPickaxe.onInitialize()} 里 {@code registerHandlers()} 之后调用
 * {@code EventBootstrap.register()} 即可。所有回调走 {@link EventBus} 分发，
 * 与旧工程的 @SubscribeEvent 语义一致。</p>
 */
public final class EventBootstrap {

    private static boolean registered;

    private EventBootstrap() {}

    public static synchronized void register() {
        if (registered) return;
        registered = true;

        // 每 tick 核心：虚拟引擎刷新 + 绝对防御兜底（防御强度核心，不可漏）。
        AbsoluteDefenseEvents.register();
        // 绝对攻击账本每 tick 结算（与主工程 AbsoluteAttackTickEvent 对应）。
        com.anotherstar.lolipickaxe.bridge.EventBus.register(AbsoluteAttackTickEvent.class);

        // 原有 @SubscribeEvent 处理器（新拆分出来的类）。
        EventBus.register(PassiveBonusEvents.class);
        EventBus.register(PlayerGuardEvents.class);
        EventBus.register(DropGuardEvents.class);
        EventBus.register(CreatorRecallEvents.class);
        EventBus.register(LoliGuardEvents.class);
        EventBus.register(CuriosSlotsEvents.class);
        EventBus.register(InfiniteEnergyEvents.class);
        // RangeConfigEvents 的逻辑由 LoliGameplayEvents.onRightClick 委托，
        // 如需独立使用可打开下面这行（注意与 LoliGameplayEvents 二选一避免重复）：
        // EventBus.register(RangeConfigEvents.class);

        PassiveBonusEvents.register();
    }
}
