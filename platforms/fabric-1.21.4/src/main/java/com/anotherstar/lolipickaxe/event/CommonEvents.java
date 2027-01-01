package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** 主总线：自动熔炼与周期任务。 */
public final class CommonEvents {

    private CommonEvents() {}

    /** 按熔炉配方熔炼一次；失败返回 EMPTY。 */
    public static ItemStack smelt(Level level, ItemStack input) {
        if (level.isClientSide() || input.isEmpty()) return ItemStack.EMPTY;
        // 1.21：getRecipeFor 需要 RecipeInput；单个物品用 SingleRecipeInput。
        var recipeManager = level.getServer() != null
                ? level.getServer().getRecipeManager() : null;
        if (recipeManager == null) return ItemStack.EMPTY;
        SmeltingRecipe recipe = recipeManager
                .getRecipeFor(RecipeType.SMELTING,
                        new net.minecraft.world.item.crafting.SingleRecipeInput(input), level)
                .map(net.minecraft.world.item.crafting.RecipeHolder::value)
                .orElse(null);
        if (recipe == null) return ItemStack.EMPTY;
        ItemStack out = recipe.assemble(new net.minecraft.world.item.crafting.SingleRecipeInput(input), level.registryAccess()).copy();
        out.setCount(input.getCount());
        return out;
    }

    public static boolean hasAutoFurnace(ItemStack pickaxe) {
        return com.anotherstar.lolipickaxe.config.LoliConfig.autoFurnaceEnabled
                && LoliPickaxeLevels.get(pickaxe, UpgradeType.AUTO_FURNACE) > 0;
    }

    /** 服务端 tick：判死清理队列、伤害储存结算、特效 TNT 引信、低频离线索引清理。 */
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // 判死清理与绝对攻击账本各只调用一次：AbsoluteAttack 已由 AbsoluteAttackTickEvent 注册，
            // 这里重复调用会让每 tick 的击杀结算执行两遍（移植遗漏，造成卡顿）。
            com.anotherstar.lolipickaxe.combat.LoliCombat.tickKillQueue();
        com.anotherstar.lolipickaxe.combat.LoliRuntime.tick(server.getTickCount());
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.tick();
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.selfTest();
            com.anotherstar.lolipickaxe.combat.DamageStore.tick(server);
            com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.tick(server);
            for (var level : server.getAllLevels()) {
                com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.FuseEvents.tick(level);
                if (level.getGameTime() % 200 == 0) {
                    com.anotherstar.lolipickaxe.combat.DamageStore.discardOffline(level);
                }
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.loadAll();
            for (var level : server.getAllLevels()) {
                for (var entity : level.getAllEntities()) {
                    if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                        com.anotherstar.lolipickaxe.combat.DamageStore.register(living);
                    }
                }
            }
        });
    }

    /** 实体重新加载时恢复 NBT 伤害储存索引。 */
    @SubscribeEvent
    public static void onEntityJoin(com.anotherstar.lolipickaxe.bridge.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        // 实体进入世界 = 进入一次新生命：生命代次递增，旧攻击任务自动作废。
                // 执行层否决：已被撤销存在资格的目标，在它进入世界的瞬间就再次否决。
        // 这一层发生在任何「加入世界后」的复活逻辑之前，因此能真正阻止复活。
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living
                && com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.isVetoed(living)) {
            com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.deny(living);
        }
        // 指定目标永久清除：被攻击过的 UUID 永久无法再进入世界（默认开启，不可配置）。
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living
                && com.anotherstar.lolipickaxe.combat.LoliPermanentClear.isCleared(living)) {
            com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.deny(living);
            return;
        }

        // 实体洪水保护：同一 UUID 短时间内被反复重建时，立刻清除当前实例。
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) {
            try {
                long gt = event.getLevel().getGameTime();
                if (com.anotherstar.lolipickaxe.combat.LoliEntityFloodGuard.onJoin(living, gt)) {
                    com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.deny(living);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
com.anotherstar.lolipickaxe.combat.LoliRuntime.onEntityJoin(
                event.getEntity().getUUID(), event.getEntity().tickCount == 0);
        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) {
            com.anotherstar.lolipickaxe.combat.DamageStore.register(living);
        }
        if (event.getEntity() instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli) {
            com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.register(loli);
        }
    }

    /** 生物死亡概率掉落生物灵魂（原版 LoliDropEvent）。 */
    @SubscribeEvent
    public static void onLivingDrops(com.anotherstar.lolipickaxe.bridge.LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player) return;
        if (event.getEntity() instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) return;
        double p = com.anotherstar.lolipickaxe.config.LoliConfig.entitySoulDropProbability;
        if (p <= 0.0D) return;
        if (event.getEntity().getRandom().nextDouble() >= p) return;
        event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(
                event.getEntity().level(), event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ(),
                new ItemStack(com.anotherstar.lolipickaxe.registry.ModItems.ENTITY_SOUL_ADDON.get())));
    }
}
