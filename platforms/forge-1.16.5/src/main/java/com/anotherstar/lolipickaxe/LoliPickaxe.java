package com.anotherstar.lolipickaxe;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.recipe.ModRecipes;
import com.anotherstar.lolipickaxe.registry.ModBlockEntities;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModCreativeTabs;
import com.anotherstar.lolipickaxe.registry.ModEnchantments;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Forge 1.16.5 主入口。
 *
 * <p>职责：注入平台抽象、挂载注册表、注册实体属性、初始化网络与战斗引擎。
 * 1.16.5 的注册仍走 {@code DeferredRegister#register(IEventBus)}，
 * 由 Forge 在 {@code RegistryEvent.Register} 阶段自动完成。</p>
 */
@Mod(LoliPickaxe.MODID)
public class LoliPickaxe {

    /** 模组 id，与 api.Constants.MODID 保持一致。 */
    public static final String MODID = com.anotherstar.lolipickaxe.api.Constants.MODID;

    /** 共享层日志出口（1.16.5 没有 mojmap 的 LogUtils）。 */
    public static final Logger LOGGER = LogManager.getLogger(MODID);

    /**
     * 1.16.5 没有 {@code ResourceLocation.tryParse}：解析失败返回 null，
     * 语义与 1.17+ 的 tryParse 一致（不抛异常）。
     */
    public static net.minecraft.util.ResourceLocation tryResourceLocation(String value) {
        if (value == null || value.isEmpty()) return null;
        try {
            return new net.minecraft.util.ResourceLocation(value);
        } catch (RuntimeException e) {
            return null;
        }
    }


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

        ModSounds.SOUNDS.register(bus);
        ModRecipes.SERIALIZERS.register(bus);
        ModEnchantments.ENCHANTMENTS.register(bus);
        ModItems.ITEMS.register(bus);
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.BLOCK_ITEMS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModMenus.MENUS.register(bus);
        // 1.16.5 的创造模式物品栏不是注册表条目，静态初始化即可。
        ModCreativeTabs.init();

        bus.addListener(this::commonSetup);
        bus.addListener(this::clientSetup);
        bus.addListener(ModEntities::registerAttributes);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(new Runnable() {
            @Override
            public void run() {
                ModNetwork.register();
                com.anotherstar.lolipickaxe.event.AttributeEvents.unlockAttributeCaps();
            }
        });
        LOGGER.info("[LoliPickaxe] 已加载 {} 项配置，{} 种升级类型，版本 {}",
                LoliConfig.optionCount(), com.anotherstar.lolipickaxe.item.UpgradeType.values().length,
                net.minecraftforge.fml.ModList.get().getModContainerById(MODID)
                        .map(c -> c.getModInfo().getVersion().toString()).orElse("unknown"));
    }

    /**
     * 客户端界面工厂 + 按键注册。
     *
     * <p>不要包 {@code DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)}：
     * FMLClientSetupEvent 本身只在物理客户端触发，额外的 Dist 判断在某些环境下
     * 会让整段注册被跳过 —— 按键没注册、界面工厂没注册，
     * 表现就是「控制设置里搜不到按键」「界面打开瞬间关闭」。</p>
     */
    private void clientSetup(FMLClientSetupEvent event) {
        com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                com.anotherstar.lolipickaxe.api.forge.ForgeClientPacketHandlers.INSTANCE);
        com.anotherstar.lolipickaxe.client.ClientEvents.registerScreens();
    }
}
