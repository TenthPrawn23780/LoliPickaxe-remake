package com.anotherstar.lolipickaxe;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Forge 1.16.5 主入口。
 *
 * <p>职责：注入平台抽象、挂载注册表、注册实体属性、初始化网络与战斗引擎。</p>
 */
@Mod(LoliPickaxe.MODID)
public class LoliPickaxe {

    /** 模组 id，与 api.Constants.MODID 保持一致。 */
    public static final String MODID = "lolipickaxe";

    /** 共享层日志出口。 */
    public static final Logger LOGGER = LogManager.getLogger(MODID);

    public LoliPickaxe() {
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
                new com.anotherstar.lolipickaxe.api.LoliSnapshotProvider() {
                    @Override
                    public java.util.List<net.minecraft.item.ItemStack> findPickaxes(
                            net.minecraft.entity.player.ServerPlayerEntity player) {
                        return com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxes(player);
                    }
                });
        com.anotherstar.lolipickaxe.api.LinkTransferHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgeLinkTransferBridge.INSTANCE);

        LoliConfig.load();

        // 注册表挂到 mod 总线上，1.16.5 由 DeferredRegister 自己监听 Register 事件。
        ModItems.ITEMS.register(bus);
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.BLOCK_ITEMS.register(bus);
        ModEntities.ENTITIES.register(bus);
        com.anotherstar.lolipickaxe.registry.ModBlockEntities.TILE_ENTITIES.register(bus);
        com.anotherstar.lolipickaxe.menu.ModMenus.MENUS.register(bus);

        bus.addListener(this::commonSetup);
        bus.addListener(this::clientSetup);
        bus.addListener(ModEntities::registerAttributes);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(new Runnable() {
            @Override
            public void run() {
                com.anotherstar.lolipickaxe.network.ModNetwork.register();
                com.anotherstar.lolipickaxe.event.AttributeEvents.unlockAttributeCaps();
            }
        });
        LOGGER.info("[LoliPickaxe] 1.16.5 加载完成，{} 种升级类型", 
                com.anotherstar.lolipickaxe.item.UpgradeType.values().length);
    }

    /** 客户端界面工厂注册；专用服务器上不会加载客户端类。 */
    private void clientSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgeClientPacketHandlers.INSTANCE);
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.anotherstar.lolipickaxe.client.ClientScreens.register());
    }

    /** 服务端就绪后启动战斗引擎的周期任务。 */
    private void loadComplete(FMLLoadCompleteEvent event) {
        LOGGER.info("[LoliPickaxe] 战斗引擎已就绪");
    }
}
