package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import net.minecraft.client.gui.ScreenManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;

/**
 * 客户端注册（1.16.5）。
 *
 * <p>1.16.5 没有 {@code EntityRenderersEvent.RegisterLayerDefinitions}，也没有
 * {@code EntityRenderers.register}：实体渲染器在 {@code FMLClientSetupEvent} 里用
 * {@code RenderingRegistry.registerEntityRenderingHandler} 注册；容器界面用
 * {@code ScreenManager.registerFactory}。</p>
 */
public final class ClientEvents {

    private ClientEvents() {}

    /**
     * 供模组入口的客户端分支调用（与事件订阅等价，保留一个显式入口）。
     *
     * <p>只允许被调用一次：由 {@code LoliPickaxe#clientSetup} 显式调用。
     * 之前这里同时挂了 {@code @Mod.EventBusSubscriber} 的 onClientSetup，
     * 导致 {@code ScreenManager.registerFactory} 被注册两次，
     * 抛 {@code IllegalStateException: Duplicate registration} —— 结果所有界面都没注册上。</p>
     *
     * <p>顺序很重要：**先注册按键与按键处理器**，再做界面/渲染器注册。
     * 否则前面任意一步抛异常（例如某个 RegistryObject 还没就绪）会把后面的
     * 按键注册一起跳过，表现就是「所有快捷键都没反应、打不开任何界面」。</p>
     */
    public static void registerScreens() {
        // 按键与按键处理器最先注册。
        ClientKeybinds.register();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ClientKeybinds.Handler::onClientTick);

        // 每个界面单独 try/catch：某一个注册失败不能拖垮其它界面。
        // 但失败必须打日志（之前吞掉不报，才一直查不出根因）。
        reg("loli_pickaxe", () -> ScreenManager.registerFactory(
                ModMenus.LOLI_PICKAXE.get(), LoliPickaxeScreen::new));
        reg("ultimate_storage", () -> ScreenManager.registerFactory(
                ModMenus.ULTIMATE_STORAGE.get(), UltimateStorageScreen::new));
        reg("loli_blacklist", () -> ScreenManager.registerFactory(
                ModMenus.LOLI_BLACKLIST.get(), LoliBlacklistScreen::new));
        reg("password_workbench", () -> ScreenManager.registerFactory(
                ModMenus.PASSWORD_WORKBENCH.get(), PasswordWorkbenchScreen::new));
        reg("loli_renderer", () -> RenderingRegistry.registerEntityRenderingHandler(
                ModEntities.LOLI.get(), LoliRenderer::new));
    }

    private static void reg(String what, Runnable action) {
        try {
            action.run();
            LoliPickaxe.LOGGER.info("[LoliPickaxe] 注册成功: {}", what);
        } catch (Throwable t) {
            LoliPickaxe.LOGGER.error("[LoliPickaxe] 注册失败: " + what, t);
        }
    }

}
