package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 完全体绝对攻击：
 * 不依赖目标是否取消 LivingHurtEvent、是否无敌、是否创造模式，也不针对任何模组。
 * 命中后建立一个短期“击杀账本”，每 tick 重新执行原版 die + 血量归零 + 字段清理，
 * 直到目标确实被移除或账本过期。账本条目很少，不会造成卡顿。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class AbsoluteAttack {

    private static final int MAX_TICKS = 200;
    private record Task(UUID target, ResourceKey<Level> dimension, UUID attacker, int ticks) {}
    private static final Map<UUID, Task> TASKS = new HashMap<>();

    private AbsoluteAttack() {}

    public static void start(LivingEntity target, Player attacker) {
        if (target == null || target.level().isClientSide() || target.isRemoved()) return;
        if (attacker == null || attacker.level().isClientSide()) return;
        TASKS.put(target.getUUID(), new Task(target.getUUID(),
                target.level().dimension(), attacker.getUUID(), MAX_TICKS));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || TASKS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, Task>> it = TASKS.entrySet().iterator();
        while (it.hasNext()) {
            Task task = it.next().getValue();
            ServerLevel level = server.getLevel(task.dimension());
            Entity entity = level == null ? null : level.getEntity(task.target());
            if (!(entity instanceof LivingEntity target) || target.isRemoved()) {
                it.remove();
                continue;
            }
            if (Protection.isProtected(target)) {
                it.remove();
                continue;
            }
            // 创造模式：临时切生存，保证原版 die 流程真的执行。
            if (target instanceof ServerPlayer sp && sp.gameMode.getGameModeForPlayer() == GameType.CREATIVE) {
                sp.setGameMode(GameType.SURVIVAL);
            }
            target.setInvulnerable(false);
            target.setInvisible(false);
            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.setAbsorptionAmount(0.0F);
            Execution.forceKill(target, target.damageSources().genericKill());
            Execution.setHealthRaw(target, 0.0F);
            Execution.forceCustomHealthBig(target, java.math.BigDecimal.ZERO);
            Execution.forceDeathFields(target);
            if (--task.ticks() <= 0) it.remove();
        }
    }
}
