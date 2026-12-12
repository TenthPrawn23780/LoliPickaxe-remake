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
        // 1.16.5 MCP snapshot 里 ScreenManager 的注册方法没有 MCP 名，
        // 真实 SRG 名是 func_216911_a（MCP patch 确认：func_216911_a(ContainerType, IScreenFactory)）。
        // func_216909_a 是 openScreen，不能用于注册。
        ScreenManager.func_216911_a(ModMenus.LOLI_PICKAXE.get(), LoliPickaxeScreen::new);
        ScreenManager.func_216911_a(ModMenus.ULTIMATE_STORAGE.get(), UltimateStorageScreen::new);
        ScreenManager.func_216911_a(ModMenus.LOLI_BLACKLIST.get(), LoliBlacklistScreen::new);
        ScreenManager.func_216911_a(ModMenus.PASSWORD_WORKBENCH.get(), PasswordWorkbenchScreen::new);
        RenderingRegistry.registerEntityRenderingHandler(ModEntities.LOLI.get(), LoliRenderer::new);
        // 与原版 differentEnd 一致：生物灵魂满档使用 _end 模型。
        // 1.16.5 没有 ItemProperties：_end 模型变体不注册（仅外观差异）。
    }


}
