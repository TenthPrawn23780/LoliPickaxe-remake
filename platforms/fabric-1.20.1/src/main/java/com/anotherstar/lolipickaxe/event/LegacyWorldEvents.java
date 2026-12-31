package com.anotherstar.lolipickaxe.event;

/**
 * 世界 tick 兼容空壳：特效 TNT 引信 tick 已统一收敛到
 * {@link CommonEvents#init()} 的 END_SERVER_TICK，每 tick 执行一次，
 * 与 Forge 主工程行为一致；保留本类只为兼容旧入口的 EventBus.register 调用。
 */
public final class LegacyWorldEvents {

    private LegacyWorldEvents() {}
}
