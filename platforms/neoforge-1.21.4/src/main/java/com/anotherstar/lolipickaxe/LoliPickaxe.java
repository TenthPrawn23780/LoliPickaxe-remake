package com.anotherstar.lolipickaxe;

import com.mojang.logging.LogUtils;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.recipe.ModRecipes;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModBlockEntities;
import com.anotherstar.lolipickaxe.registry.ModCreativeTabs;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * NeoForge 1.21.1 入口。
 *
 * <p>NeoForge 21.x 移除了 {@code FMLJavaModLoadingContext}，mod 事件总线通过构造器注入；
 * 网络包在 {@code RegisterPayloadHandlersEvent} 里注册，能力在
 * {@code RegisterCapabilitiesEvent} 里注册，主总线（游戏事件）是 {@code NeoForge.EVENT_BUS}。</p>
 */
@Mod(LoliPickaxe.MODID)
public class LoliPickaxe {

    public static final String MODID = com.anotherstar.lolipickaxe.api.Constants.MODID;
    public static final Logger LOGGER = LogUtils.getLogger();

    public LoliPickaxe(IEventBus modEventBus) {
        // 平台抽象必须最先注入：配置路径、模组探测都依赖它。
        com.anotherstar.lolipickaxe.api.PlatformHolder.install(
                com.anotherstar.lolipickaxe.api.neoforge.NeoForgePlatform.INSTANCE);
        com.anotherstar.lolipickaxe.api.LoliRegistryHolder.install(
                com.anotherstar.lolipickaxe.api.neoforge.NeoForgeRegistry.INSTANCE);
        com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.install(
                com.anotherstar.lolipickaxe.api.neoforge.NeoForgeItemCapabilities.INSTANCE);
        com.anotherstar.lolipickaxe.api.ReflectionHolder.install(
                com.anotherstar.lolipickaxe.api.neoforge.NeoForgeReflectionBridge.INSTANCE);
        com.anotherstar.lolipickaxe.api.LoliSnapshotHolder.install(
                player -> com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxes(player));
        com.anotherstar.lolipickaxe.api.LinkTransferHolder.install(
                com.anotherstar.lolipickaxe.api.neoforge.NeoForgeLinkTransferBridge.INSTANCE);

        LoliConfig.load();

        ModSounds.SOUNDS.register(modEventBus);
        ModRecipes.SERIALIZERS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlocks.BLOCK_ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(ModEntities.Attributes::register);
        // 网络：NeoForge 用 RegisterPayloadHandlersEvent + PayloadRegistrar 注册 33 个包。
        modEventBus.addListener(ModNetwork::register);
        // 能力：萝莉物品的无限能量在 RegisterCapabilitiesEvent 里挂到物品上。
        modEventBus.addListener(com.anotherstar.lolipickaxe.compat.InfiniteEnergy::registerCapabilities);
        // 在 IMC 队列阶段注册 EMC，确保 ProjectE 在 InterModProcessEvent 处理前收到。
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.InterModEnqueueEvent event) ->
                com.anotherstar.lolipickaxe.compat.ProjectEIntegration.register());
        // EMC 重算后统一清掉所有萝莉条目（含升级 NBT 变体），保证任意升级的普通萝莉 EMC 都是 0。
        com.anotherstar.lolipickaxe.compat.ProjectEIntegration.init();
        NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.server.ServerStartedEvent event) -> {
                    com.anotherstar.lolipickaxe.api.Registries121.set(event.getServer().registryAccess());
                    com.anotherstar.lolipickaxe.compat.ProjectEIntegration.purge();
                });
        NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.server.ServerStartingEvent event) ->
                        com.anotherstar.lolipickaxe.api.Registries121.set(event.getServer().registryAccess()));
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("curios")) {
                com.anotherstar.lolipickaxe.curios.CuriosDirect.registerItems();
            }
            com.anotherstar.lolipickaxe.event.AttributeEvents.unlockAttributeCaps();
        });
        LOGGER.info("[LoliPickaxe] 已加载 {} 项配置，{} 种升级类型",
                LoliConfig.optionCount(), com.anotherstar.lolipickaxe.item.UpgradeType.values().length);
    }
}
