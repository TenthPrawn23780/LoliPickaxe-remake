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
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(LoliPickaxe.MODID)
public class LoliPickaxe {

    public static final String MODID = com.anotherstar.lolipickaxe.api.Constants.MODID;
    public static final Logger LOGGER = LogUtils.getLogger();

    public LoliPickaxe() {
        // 尽早捕获原版事件总线引用，防止外部模组替换后屏蔽本模组事件。
        com.anotherstar.lolipickaxe.combat.LoliEventBusGuard.captureOriginal();
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();

        // 平台抽象必须最先注入：配置路径、模组探测都依赖它。
        com.anotherstar.lolipickaxe.api.PlatformHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgePlatform.INSTANCE);
        com.anotherstar.lolipickaxe.api.LoliRegistryHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgeRegistry.INSTANCE);
        com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgeItemCapabilities.INSTANCE);
        com.anotherstar.lolipickaxe.api.ReflectionHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgeReflectionBridge.INSTANCE);
        com.anotherstar.lolipickaxe.api.LoliSnapshotHolder.install(
                player -> com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxes(player));
        com.anotherstar.lolipickaxe.api.LinkTransferHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgeLinkTransferBridge.INSTANCE);

        LoliConfig.load();

        ModSounds.SOUNDS.register(bus);
        ModRecipes.SERIALIZERS.register(bus);
        ModCreativeTabs.TABS.register(bus);
        ModItems.ITEMS.register(bus);
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.BLOCK_ITEMS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModMenus.MENUS.register(bus);

        bus.addListener(this::commonSetup);
        bus.addListener(ModEntities.Attributes::register);
        // 在 IMC 队列阶段注册 EMC，确保 ProjectE 在 InterModProcessEvent 处理前收到。
        bus.addListener((net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent event) ->
                com.anotherstar.lolipickaxe.compat.ProjectEIntegration.register());
        // EMC 重算后统一清掉所有萝莉条目（含升级 NBT 变体），保证任意升级的普通萝莉 EMC 都是 0。
        com.anotherstar.lolipickaxe.compat.ProjectEIntegration.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.server.ServerStartedEvent event) -> {
                    com.anotherstar.lolipickaxe.api.Registries121.set(event.getServer().registryAccess());
                    com.anotherstar.lolipickaxe.compat.ProjectEIntegration.purge();
                });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.server.ServerStartingEvent event) ->
                        com.anotherstar.lolipickaxe.api.Registries121.set(event.getServer().registryAccess()));
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            if (com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("curios")) {
                com.anotherstar.lolipickaxe.curios.CuriosDirect.registerItems();
            }
            com.anotherstar.lolipickaxe.event.AttributeEvents.unlockAttributeCaps();
        });
        LOGGER.info("[LoliPickaxe] 已加载 {} 项配置，{} 种升级类型",
                LoliConfig.optionCount(), com.anotherstar.lolipickaxe.item.UpgradeType.values().length);
    }
}
