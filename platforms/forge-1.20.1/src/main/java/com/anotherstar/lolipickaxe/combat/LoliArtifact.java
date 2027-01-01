package com.anotherstar.lolipickaxe.combat;

/**
 * 氪金萝莉（神器）与普通萝莉的强度分离入口。
 *
 * <p>氪金萝莉走独立的、更强的攻击/防御路径；普通萝莉保留基础能力。</p>
 */
public final class LoliArtifact {

    private LoliArtifact() {}

    private static final String ARTIFACT_CLASS = "com.anotherstar.lolipickaxe.item.LoliPickaxeItem";
    private static final String NORMAL_CLASS = "com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem";

    /** 该物品栈是否是氪金萝莉。 */
    public static boolean isArtifact(Object stack) {
        if (stack == null) return false;
        try {
            Object item = stack.getClass().getMethod("getItem").invoke(stack);
            if (item == null) return false;
            Class<?> type = Class.forName(ARTIFACT_CLASS);
            return type.isInstance(item);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 该物品栈是否是普通萝莉（不是氪金萝莉）。 */
    public static boolean isNormal(Object stack) {
        if (stack == null) return false;
        try {
            Object item = stack.getClass().getMethod("getItem").invoke(stack);
            if (item == null) return false;
            Class<?> normal = Class.forName(NORMAL_CLASS);
            Class<?> artifact = Class.forName(ARTIFACT_CLASS);
            return normal.isInstance(item) && !artifact.isInstance(item);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 玩家是否持有氪金萝莉。 */
    public static boolean isArtifactHolder(Object player) {
        return hasItem(player, true);
    }

    /** 玩家是否持有普通萝莉（不含氪金萝莉）。 */
    public static boolean isNormalHolder(Object player) {
        return hasItem(player, false);
    }

    private static boolean hasItem(Object player, boolean artifact) {
        if (player == null) return false;
        try {
            Object inventory = player.getClass().getMethod("getInventory").invoke(player);
            if (inventory == null) return false;
            Object items = inventory.getClass().getMethod("getItems").invoke(inventory);
            if (items instanceof Iterable) {
                for (Object stack : (Iterable<?>) items) {
                    if (stack == null) continue;
                    try {
                        Object empty = stack.getClass().getMethod("isEmpty").invoke(stack);
                        if (Boolean.TRUE.equals(empty)) continue;
                    } catch (Throwable ignored) {
                    }
                    if (artifact ? isArtifact(stack) : isNormal(stack)) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Object main = player.getClass().getMethod("getMainHandItem").invoke(player);
            if (artifact ? isArtifact(main) : isNormal(main)) return true;
            Object off = player.getClass().getMethod("getOffhandItem").invoke(player);
            if (artifact ? isArtifact(off) : isNormal(off)) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * 氪金萝莉的攻击路径：在通用判死基础上叠加神器级处理。
     */
    public static void onArtifactAttack(Object target, Object attacker, long actionId) {
        if (target == null) return;
        try {
            LoliPurgeState.mark(uuid(target));
            invokeOne("com.anotherstar.lolipickaxe.combat.LoliPermanentClear", "mark", target);
            invokeOne("com.anotherstar.lolipickaxe.combat.LoliSpawnVeto", "veto", target);
            invokeOne("com.anotherstar.lolipickaxe.combat.LoliExistenceJudge", "judge", target);
            LoliFullPurge.purge(levelOf(target), target);
            LoliForceDeath.schedule(target, gameTimeOf(target));
            LoliEventBusGuard.unregister(target);
            LoliKlassSwapProxy.swapDead(target);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 氪金萝莉的防御路径：每 tick 维持受保护状态。
     */
    public static void onArtifactDefend(Object player, long gameTime) {
        if (player == null) return;
        try {
            LoliFieldBacktrack.snapshot(player);
            LoliFieldBacktrack.restore(player);
            LoliKlassSwapProxy.swapProtected(player);
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- 反射工具 ---------------- */

    /** 按名字调用「参数为实体类型」的静态单参方法。 */
    private static void invokeOne(String className, String methodName, Object arg) {
        if (arg == null) return;
        try {
            Class<?> c = Class.forName(className);
            for (java.lang.reflect.Method m : c.getMethods()) {
                if (!m.getName().equals(methodName)) continue;
                if (m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isAssignableFrom(arg.getClass())) continue;
                m.setAccessible(true);
                m.invoke(null, arg);
                return;
            }
        } catch (Throwable ignored) {
        }
    }

    private static java.util.UUID uuid(Object entity) {
        try {
            for (String n : new String[]{"getUUID", "getUniqueID"}) {
                try {
                    Object v = entity.getClass().getMethod(n).invoke(entity);
                    if (v instanceof java.util.UUID) return (java.util.UUID) v;
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Object levelOf(Object entity) {
        try {
            for (String n : new String[]{"level", "getLevel", "world"}) {
                try {
                    Object v = entity.getClass().getMethod(n).invoke(entity);
                    if (v != null) return v;
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static long gameTimeOf(Object entity) {
        try {
            Object level = levelOf(entity);
            if (level != null) {
                for (String n : new String[]{"getGameTime", "getTotalWorldTime"}) {
                    try {
                        Object v = level.getClass().getMethod(n).invoke(level);
                        if (v instanceof Number) return ((Number) v).longValue();
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
        return 0L;
    }
}
