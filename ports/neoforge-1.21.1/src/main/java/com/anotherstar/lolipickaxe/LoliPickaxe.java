package com.anotherstar.lolipickaxe;

import com.mojang.logging.LogUtils;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.recipe.ModRecipes;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModBlockEntities;
import com.anotherstar.lolipickaxe.registry.ModCreativeTabs;
import com.anotherstar.lolipickaxe.registry.ModEnchantments;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.ModLoadingContext;
import org.slf4j.Logger;

@Mod(LoliPickaxe.MODID)
public class LoliPickaxe {

    public static final String MODID = com.anotherstar.lolipickaxe.api.Constants.MODID;
    public static final Logger LOGGER = LogUtils.getLogger();

    public LoliPickaxe() {
        // NeoForge 1.21：ModLoadingContext.getModEventBus() 已移除，改从活动容器取事件总线。
        IEventBus bus = net.neoforged.fml.ModLoadingContext.get().getActiveContainer().getEventBus();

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
        ModEnchantments.ENCHANTMENTS.register(bus);
        ModCreativeTabs.TABS.register(bus);
        ModItems.ITEMS.register(bus);
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.BLOCK_ITEMS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModMenus.MENUS.register(bus);

        bus.addListener(this::commonSetup);
        // 注入客户端包处理器（6 个 S→C 包的 UI 同步依赖它；只在物理客户端安装）。
        bus.addListener(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent.class, event -> {
            com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                    com.anotherstar.lolipickaxe.api.forge.ForgeClientPacketHandlers.INSTANCE);
        });
        bus.addListener(ModEntities.Attributes::register);
        // NeoForge 1.21.1：网络包在 mod 总线用 RegisterPayloadHandlersEvent 注册。
        bus.addListener(ModNetwork::register);
        // ProjectE 为可选模组：当前保持 stub，仅在加载时打日志，不影响核心玩法。
        com.anotherstar.lolipickaxe.compat.ProjectEIntegration.init();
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
