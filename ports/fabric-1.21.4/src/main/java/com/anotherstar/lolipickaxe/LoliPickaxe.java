package com.anotherstar.lolipickaxe;

import com.mojang.logging.LogUtils;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.event.CommonEvents;
import com.anotherstar.lolipickaxe.event.LegacyLivingEvents;
import com.anotherstar.lolipickaxe.event.LegacyMiningEvents;
import com.anotherstar.lolipickaxe.event.LegacyWorldEvents;
import com.anotherstar.lolipickaxe.event.LoliAttackEvents;
import com.anotherstar.lolipickaxe.event.LoliCombat;
import com.anotherstar.lolipickaxe.event.LoliDefenseEvents;
import com.anotherstar.lolipickaxe.event.LoliEntityDefenseEvents;
import com.anotherstar.lolipickaxe.event.LoliGameplayEvents;
import com.anotherstar.lolipickaxe.event.LoliGuardEvents;
import com.anotherstar.lolipickaxe.bridge.EventBus;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.recipe.ModRecipes;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModCreativeTabs;
import com.anotherstar.lolipickaxe.registry.ModEnchantments;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import org.slf4j.Logger;

/** Fabric 主入口：注册顺序与 Forge 版保持一致。 */
public class LoliPickaxe implements ModInitializer {

    public static final String MODID = "lolipickaxe";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        LOGGER.warn("[LoliDiag] onInitialize begin");
        // 平台抽象必须最先注入：共享源码（combat/core/network 等）都依赖它们。
        com.anotherstar.lolipickaxe.api.PlatformHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricPlatform.INSTANCE);
        com.anotherstar.lolipickaxe.api.ReflectionHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricReflectionBridge.INSTANCE);
        com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricItemCapabilities.INSTANCE);
        com.anotherstar.lolipickaxe.api.LinkTransferHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricLinkTransferBridge.INSTANCE);
        com.anotherstar.lolipickaxe.api.LoliSnapshotHolder.install(
                player -> com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxes(player));

        LOGGER.warn("[LoliDiag] holders installed");
        LoliConfig.load();
        LOGGER.warn("[LoliDiag] config loaded");

        // 先注册实体类型（物品里的生成蛋会引用它），再注册其它内容。
        ModEntities.bootstrap();
        ModSounds.bootstrap();
        ModItems.bootstrap();
        ModBlocks.bootstrap();
        com.anotherstar.lolipickaxe.registry.ModBlockEntities.bootstrap();
        ModMenus.bootstrap();
        ModRecipes.bootstrap();
        ModEnchantments.bootstrap();
        ModCreativeTabs.bootstrap();
        LOGGER.warn("[LoliDiag] registries bootstrapped");

        com.anotherstar.lolipickaxe.api.LoliRegistryHolder.install(
                com.anotherstar.lolipickaxe.fabric.FabricLoliRegistry.INSTANCE);

        FabricDefaultAttributeRegistry.register(ModEntities.LOLI.get(), com.anotherstar.lolipickaxe.entity.LoliEntity.createAttributes());

        LOGGER.warn("[LoliDiag] about to ModNetwork.register");
        ModNetwork.register();
        LOGGER.warn("[LoliDiag] ModNetwork registered");
        CommonEvents.init();
        com.anotherstar.lolipickaxe.event.AbsoluteAttackTickEvent.register();
        com.anotherstar.lolipickaxe.event.LegacyMiningEvents.init();
        com.anotherstar.lolipickaxe.platform.FabricEvents.init();
        registerHandlers();
        // 事件层统一注册入口（代理落地）：绝对防御 tick、玩家/掉落/状态处理器。
        com.anotherstar.lolipickaxe.event.EventBootstrap.register();

        LOGGER.warn("[LoliDiag] about to unlockAttributeCaps");
        LoliGameplayEvents.unlockAttributeCaps();
        LOGGER.warn("[LoliDiag] attribute caps unlocked");
        com.anotherstar.lolipickaxe.compat.ProjectEIntegration.init();
        LOGGER.warn("[LoliDiag] onInitialize END");
        LOGGER.info("[LoliPickaxe] 已加载 {} 项配置，13 种升级类型", LoliConfig.optionCount());
    }

    /** 登记所有静态事件监听类（等价于 Forge 的 @Mod.EventBusSubscriber 扫描）。 */
    private static void registerHandlers() {
        EventBus.register(CommonEvents.class);
        EventBus.register(LegacyLivingEvents.class);
        EventBus.register(LegacyMiningEvents.class);
        EventBus.register(LoliAttackEvents.class);
        EventBus.register(LoliDefenseEvents.class);
        EventBus.register(LoliEntityDefenseEvents.class);
        EventBus.register(LoliGameplayEvents.class);
        EventBus.register(LoliGuardEvents.class);
        // 主线程 tick 清理队列走 CommonEvents，静态引用一次避免被优化掉。
        LoliCombat.tickKillQueue();
    }
}
