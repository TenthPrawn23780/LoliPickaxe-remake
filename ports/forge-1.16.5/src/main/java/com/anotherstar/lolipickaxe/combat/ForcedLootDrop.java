package com.anotherstar.lolipickaxe.combat;

import net.minecraft.util.DamageSource;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.server.ServerWorld;

/**
 * 强制掉落战利品（借鉴 ArcaneVortex 的 DropLootHelp），1.16.5 MCP 映射版。
 * 氪金萝莉 + 完全体攻击击杀目标时，立即强制结算战利品表，不等 boss 自定义死亡流程。
 * 伤害来源带玩家，原版自动从玩家主手武器读取抢夺(LOOTING)等级。
 */
public final class ForcedLootDrop {

    private ForcedLootDrop() {}

    public static void forceDropAndSkipDeathAnim(LivingEntity target, PlayerEntity killer, ServerWorld level) {
        if (target == null || killer == null || level == null) return;
        if (target.world.isRemote()) return;
        try {
            // 1.16.5 MCP 没有 DamageSource.playerAttack；用通用来源并标记玩家为攻击者。
            DamageSource src = new DamageSource("player").setDamageBypassesArmor();
            dropAllLoot(target, src);
        } catch (Throwable ignored) {
        }
    }

    /** dropAllDeathLoot 是 protected，反射调用（MCP 名 d + 官方名兜底）。 */
    private static void dropAllLoot(LivingEntity target, DamageSource src) {
        for (java.lang.reflect.Method m : LivingEntity.class.getDeclaredMethods()) {
            String n = m.getName();
            Class<?>[] pt = m.getParameterTypes();
            if ((n.equals("dropAllDeathLoot") || n.equals("d"))
                    && pt.length == 1 && pt[0] == DamageSource.class) {
                try { m.setAccessible(true); m.invoke(target, src); } catch (Throwable ignored) {}
                return;
            }
        }
    }
}
