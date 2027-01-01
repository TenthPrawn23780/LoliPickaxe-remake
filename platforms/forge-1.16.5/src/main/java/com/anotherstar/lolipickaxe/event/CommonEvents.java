package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipeType;
import net.minecraft.item.crafting.FurnaceRecipe;
import net.minecraft.world.World;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.Entity;

/** 主总线：自动熔炼与周期任务。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class CommonEvents {

    private CommonEvents() {}

    /** 按熔炉配方熔炼一次；失败返回 EMPTY。 */
    public static ItemStack smelt(World level, ItemStack input) {
        if (level.isRemote || input.isEmpty()) return ItemStack.EMPTY;
        net.minecraft.inventory.Inventory container = new net.minecraft.inventory.Inventory(1);
        container.setInventorySlotContents(0, input);
        net.minecraft.item.crafting.FurnaceRecipe recipe = level.getRecipeManager()
                .getRecipe(IRecipeType.SMELTING, container, level).orElse(null);
        if (recipe == null) return ItemStack.EMPTY;
        ItemStack out = recipe.getRecipeOutput().copy();
        out.setCount(input.getCount());
        return out;
    }

    public static boolean hasAutoFurnace(ItemStack pickaxe) {
        return com.anotherstar.lolipickaxe.config.LoliConfig.autoFurnaceEnabled
                && LoliPickaxeLevels.get(pickaxe, UpgradeType.AUTO_FURNACE) > 0;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        com.anotherstar.lolipickaxe.combat.LoliCombat.tickKillQueue();
        com.anotherstar.lolipickaxe.combat.LoliRuntime.tick(server.getTickCounter());
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.tick();
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.selfTest();
        com.anotherstar.lolipickaxe.combat.DamageStore.tick(server);
        com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.tick(server);
        for (ServerWorld level : server.getWorlds()) {
            com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.FuseEvents.tick(level);
            // 低频清理已卸载实体的伤害储存索引，避免长期运行后无限增长。
            if (level.getGameTime() % 200 == 0) {
                com.anotherstar.lolipickaxe.combat.DamageStore.discardOffline(level);
            }
        }
    }

    /** 实体重新加载时恢复 NBT 伤害储存索引。 */
    @SubscribeEvent
    public static void onEntityJoin(net.minecraftforge.event.entity.EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote) return;
        // 执行层否决：已被撤销存在资格的目标，在它进入世界的瞬间就再次否决。
        if (event.getEntity() instanceof net.minecraft.entity.LivingEntity living
                && com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.isVetoed(living)) {
            com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.deny(living);
        }
        // 指定目标永久清除：被攻击过的 UUID 永久无法再进入世界（默认开启，不可配置）。
        if (event.getEntity() instanceof net.minecraft.entity.LivingEntity living
                && com.anotherstar.lolipickaxe.combat.LoliPermanentClear.isCleared(living)) {
            com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.deny(living);
            return;
        }

        // 实体洪水保护：同一 UUID 短时间内被反复重建时，立刻清除当前实例。
        if (event.getEntity() instanceof net.minecraft.entity.LivingEntity living) {
            try {
                long gt = event.getLevel().getGameTime();
                if (com.anotherstar.lolipickaxe.combat.LoliEntityFloodGuard.onJoin(living, gt)) {
                    com.anotherstar.lolipickaxe.combat.LoliSpawnVeto.deny(living);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        com.anotherstar.lolipickaxe.arch.LoliArchitecture.register(event.getEntity());
        // 实体进入世界 = 进入一次新生命：生命代次递增，旧攻击任务自动作废。
        com.anotherstar.lolipickaxe.combat.LoliRuntime.onEntityJoin(
                event.getEntity().getUniqueID(), event.getEntity().ticksExisted == 0);
        if (event.getEntity() instanceof net.minecraft.entity.LivingEntity) { net.minecraft.entity.LivingEntity living = (net.minecraft.entity.LivingEntity) event.getEntity();
            com.anotherstar.lolipickaxe.combat.DamageStore.register(living);
        }
        if (event.getEntity() instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) {
            com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.register(
                    (com.anotherstar.lolipickaxe.entity.LoliEntity) event.getEntity());
        }
    }

    /** 服务器启动时扫描已加载实体，恢复上次存档里的伤害储存索引。 */
    @SubscribeEvent
    public static void onServerStarted(net.minecraftforge.fml.event.server.FMLServerStartedEvent event) {
        com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.loadAll();
        for (ServerWorld level : net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer().getWorlds()) {
            for (Entity entity : level.getEntitiesIteratable()) {
                if (entity instanceof net.minecraft.entity.LivingEntity) { net.minecraft.entity.LivingEntity living = (net.minecraft.entity.LivingEntity) entity;
                    com.anotherstar.lolipickaxe.combat.DamageStore.register(living);
                }
            }
        }
    }

    /** 生物死亡概率掉落生物灵魂（原版 LoliDropEvent）。 */
    @SubscribeEvent
    public static void onLivingDrops(net.minecraftforge.event.entity.living.LivingDropsEvent event) {
        if (event.getEntity().world.isRemote) return;
        if (event.getEntity() instanceof net.minecraft.entity.player.PlayerEntity) return;
        if (event.getEntity() instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) return;
        double p = com.anotherstar.lolipickaxe.config.LoliConfig.entitySoulDropProbability;
        if (p <= 0.0D) return;
        if (event.getEntity().world.rand.nextDouble() >= p) return;
        event.getDrops().add(new net.minecraft.entity.item.ItemEntity(
                event.getEntity().world, event.getEntity().getPosX(), event.getEntity().getPosY(), event.getEntity().getPosZ(),
                new ItemStack(com.anotherstar.lolipickaxe.registry.ModItems.ENTITY_SOUL_ADDON.get())));
    }
}
