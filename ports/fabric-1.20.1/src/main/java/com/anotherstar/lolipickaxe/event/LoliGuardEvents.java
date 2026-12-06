package com.anotherstar.lolipickaxe.event;

/**
 * 掉落物保护的共享状态容器。
 *
 * <p>所有事件处理已收敛到 {@link DropGuardEvents} 与 {@link PlayerGuardEvents}，
 * 本类仅提供跨处理器共享的弱引用集合（避免重复处理同一事件）。</p>
 */
public final class LoliGuardEvents {

    public static final String OWNER_TAG = "LoliOwner";

    private static final Set<ItemEntity> VOID_GUARDED =
            Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ItemEntity> FIRE_GUARDED =
            Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ItemEntity, ItemStack> KILL_GUARD = new HashMap<>();
    private static final Map<UUID, List<ItemStack>> DEATH_KEEP = new HashMap<>();

    private LoliGuardEvents() {}

    public static Set<ItemEntity> voidGuarded() { return VOID_GUARDED; }
    public static Set<ItemEntity> fireGuarded() { return FIRE_GUARDED; }
    public static Map<ItemEntity, ItemStack> killGuard() { return KILL_GUARD; }
    public static Map<UUID, List<ItemStack>> deathKeep() { return DEATH_KEEP; }
}
