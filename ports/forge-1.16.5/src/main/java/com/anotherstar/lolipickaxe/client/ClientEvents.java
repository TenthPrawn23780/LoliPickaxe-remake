package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkScreen;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import net.minecraft.client.gui.ScreenManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 客户端注册（1.16.5）。
 *
 * <p>1.16.5 没有 {@code EntityRenderersEvent.RegisterLayerDefinitions}，也没有
 * {@code EntityRenderers.register}：实体渲染器在 {@code FMLClientSetupEvent} 里用
 * {@code RenderingRegistry.registerEntityRenderingHandler} 注册；容器界面用
 * {@code ScreenManager.registerFactory}。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientEvents {

    private ClientEvents() {}

    /**
     * 供模组入口的客户端分支调用（与事件订阅等价，保留一个显式入口）。
     *
     * <p>顺序很重要：**先注册按键与按键处理器**，再做界面/渲染器注册。
     * 否则前面任意一步抛异常（例如某个 RegistryObject 还没就绪）会把后面的
     * 按键注册一起跳过，表现就是「所有快捷键都没反应、打不开任何界面」。</p>
     */
    public static void registerScreens() {
        // ① 按键 + 按键处理器最先注册，且不依赖其它步骤是否成功。
        ClientKeybinds.register();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ClientKeybinds.Handler::onClientTick);

        // ② 界面工厂逐个注册，单个失败不影响其它界面。
        registerScreen("loli_pickaxe", () -> ScreenManager.registerFactory(
                ModMenus.LOLI_PICKAXE.get(), LoliPickaxeScreen::new));
        registerScreen("ultimate_storage", () -> ScreenManager.registerFactory(
                ModMenus.ULTIMATE_STORAGE.get(), UltimateStorageScreen::new));
        registerScreen("storage_link", () -> ScreenManager.registerFactory(
                ModMenus.STORAGE_LINK.get(), StorageLinkScreen::new));
        registerScreen("loli_blacklist", () -> ScreenManager.registerFactory(
                ModMenus.LOLI_BLACKLIST.get(), LoliBlacklistScreen::new));
        registerScreen("password_workbench", () -> ScreenManager.registerFactory(
                ModMenus.PASSWORD_WORKBENCH.get(), PasswordWorkbenchScreen::new));

        // ③ 实体渲染器。
        registerScreen("loli_renderer", () -> RenderingRegistry.registerEntityRenderingHandler(
                ModEntities.LOLI.get(), LoliRenderer::new));
        // 与原版 differentEnd 一致：生物灵魂满档使用 _end 模型。
        // 1.16.5 没有 ItemProperties：_end 模型变体不注册（仅外观差异）。
    }

    /** 单步注册兜底：失败只记录，不中断后续注册。 */
    private static void registerScreen(String what, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            LoliPickaxe.LOGGER.error("[LoliPickaxe] 客户端注册失败: {}", what, t);
        }
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(new Runnable() {
            @Override
            public void run() {
                registerScreens();
            }
        });
    }
}
