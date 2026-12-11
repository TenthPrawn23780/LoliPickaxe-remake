package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.api.LoliRegistry;
import com.anotherstar.lolipickaxe.api.LoliRegistryHolder;
import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipeType;
import net.minecraft.item.crafting.SmeltingRecipe;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/**
 * 主总线：自动熔炼、伤害储存结算、实体索引恢复与生物灵魂掉落。
 *
 * <p>1.16.5 差异：
 * 1) 配方接口是 RecipeManager.getRecipeFor(RecipeType, IInventory, World)；
 * 2) 实体加入世界事件叫 EntityJoinWorldEvent，取世界用 getWorld()；
 * 3) Service 端 tick 的服务器对象在 event.server 字段上。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class CommonEvents {

    private CommonEvents() {
    }

    /** 按熔炉配方熔炼一次；失败返回 EMPTY。 */
    public static ItemStack smelt(World level, ItemStack input) {
        if (level == null || level.isClientSide || input.isEmpty()) return ItemStack.EMPTY;
        Inventory inventory = new Inventory(1);
        inventory.setItem(0, input.copy());
        Optional<SmeltingRecipe> recipe = level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, inventory, level);
        if (!recipe.isPresent()) return ItemStack.EMPTY;
        ItemStack out = recipe.get().getResultItem().copy();
        if (out.isEmpty()) return ItemStack.EMPTY;
        out.setCount(input.getCount());
        return out;
    }

    public static boolean hasAutoFurnace(ItemStack pickaxe) {
        return EventSettings.getBoolean("autoFurnaceEnabled", true)
                && LoliPickaxeLevels.get(pickaxe, UpgradeType.AUTO_FURNACE) > 0;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        LoliCombat.tickKillQueue();
        DamageStore.tick(server);
        for (ServerWorld level : server.getAllLevels()) {
            // 1.16.5 移植里还没有 SafeEffectTntBlock，TNT 引信清理留待 block 包接入后补。
            // 低频清理已卸载实体的伤害储存索引，避免长期运行后无限增长。
            if (level.getGameTime() % 200 == 0) {
                DamageStore.discardOffline(level);
            }
        }
    }

    /** 实体重新加载时恢复 NBT 伤害储存索引。 */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinWorldEvent event) {
        if (event.getWorld() == null || event.getWorld().isClientSide) return;
        if (event.getEntity() instanceof LivingEntity) {
            DamageStore.register((LivingEntity) event.getEntity());
        }
    }

    /** 服务器启动时扫描已加载实体，恢复上次存档里的伤害储存索引。 */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        // 1.20.1 在模组构造期调用；1.16.5 的入口类还是最小 stub，改在服务端启动完成时执行，
        // 只做一次反射扫描，不影响事件层其余逻辑。
        AttributeEvents.unlockAttributeCaps();
        MinecraftServer server = event.getServer();
        if (server == null) return;
        for (ServerWorld level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof LivingEntity) {
                    DamageStore.register((LivingEntity) entity);
                }
            }
        }
    }

    /** 生物死亡概率掉落生物灵魂（原版 LoliDropEvent）。 */
    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntityLiving();
        if (entity == null || entity.level.isClientSide) return;
        if (entity instanceof PlayerEntity) return;
        if (entity instanceof LoliEntity) return;
        double probability = EventSettings.getDouble("entitySoulDropProbability", 0.05D);
        if (probability <= 0.0D) return;
        if (entity.getRandom().nextDouble() >= probability) return;
        Item soul = LoliRegistryHolder.itemOrNull(new java.util.function.Function<LoliRegistry, Item>() {
            @Override
            public Item apply(LoliRegistry registry) {
                return registry.entitySoulAddon();
            }
        });
        // 注册表尚未注入时不能凭空造物品；跳过而不是 NPE。
        if (soul == null) return;
        event.getDrops().add(new ItemEntity(entity.level, entity.getX(), entity.getY(), entity.getZ(),
                new ItemStack(soul)));
    }
}
