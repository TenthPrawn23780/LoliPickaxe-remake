package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 主总线：自动熔炼与周期任务。 */
@EventBusSubscriber(modid = Constants.MODID)
public final class CommonEvents {

    private CommonEvents() {}

    /** 按熔炉配方熔炼一次；失败返回 EMPTY。 */
    public static ItemStack smelt(Level level, ItemStack input) {
        if (level.isClientSide() || input.isEmpty()) return ItemStack.EMPTY;
        // 1.21.2+：Level 不再直接暴露 getRecipeManager，改从服务端取。
        var recipeManager = level.getServer() != null ? level.getServer().getRecipeManager() : null;
        if (recipeManager == null) return ItemStack.EMPTY;
        var recipe = recipeManager
                .getRecipeFor(RecipeType.SMELTING,
                        new net.minecraft.world.item.crafting.SingleRecipeInput(input), level)
                .map(h -> h.value())
                .orElse(null);
        if (recipe == null) return ItemStack.EMPTY;
        ItemStack out = recipe.assemble(
                new net.minecraft.world.item.crafting.SingleRecipeInput(input), level.registryAccess()).copy();
        out.setCount(input.getCount());
        return out;
    }

    public static boolean hasAutoFurnace(ItemStack pickaxe) {
        return com.anotherstar.lolipickaxe.config.LoliConfig.autoFurnaceEnabled
                && LoliPickaxeLevels.get(pickaxe, UpgradeType.AUTO_FURNACE) > 0;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        // 1.21.1：ServerLifecycleHooks 仍可用；同 tick 的 END 阶段取当前服务器。
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        com.anotherstar.lolipickaxe.combat.LoliCombat.tickKillQueue();
        com.anotherstar.lolipickaxe.combat.LoliRuntime.tick(server.getTickCount());
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.tick();
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.selfTest();
        com.anotherstar.lolipickaxe.combat.DamageStore.tick(server);
        com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.tick(server);
        for (var level : server.getAllLevels()) {
            com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.FuseEvents.tick(level);
            // 低频清理已卸载实体的伤害储存索引，避免长期运行后无限增长。
            if (level.getGameTime() % 200 == 0) {
                com.anotherstar.lolipickaxe.combat.DamageStore.discardOffline(level);
            }
        }
    }

    /** 实体重新加载时恢复 NBT 伤害储存索引。 */
    @SubscribeEvent
    public static void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player)
                && com.anotherstar.lolipickaxe.arch.LoliArchitecture.shouldBlockSpawn(event.getEntity())) {
            event.setCanceled(true);
            return;
        }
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
if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) {
            com.anotherstar.lolipickaxe.combat.DamageStore.register(living);
        }
        // 实体萝莉：登记配置文件（生成时即建，避免生物蛋生成被误删）。
        if (event.getEntity() instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli) {
            com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.register(loli);
        }
    }

    /** 服务器启动时扫描已加载实体，恢复上次存档里的伤害储存索引。 */
    @SubscribeEvent
    public static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        for (var level : event.getServer().getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                    com.anotherstar.lolipickaxe.combat.DamageStore.register(living);
                }
            }
        }
    }

    /** 生物死亡概率掉落生物灵魂（原版 LoliDropEvent）。 */
    @SubscribeEvent
    public static void onLivingDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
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
