package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkScreen;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import net.minecraft.client.gui.ScreenManager;
import net.minecraft.client.renderer.model.ItemModelsProperties;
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

    /** 供模组入口的客户端分支调用（与事件订阅等价，保留一个显式入口）。 */
    public static void registerScreens() {
        ScreenManager.registerFactory(ModMenus.LOLI_PICKAXE.get(), LoliPickaxeScreen::new);
        ScreenManager.registerFactory(ModMenus.ULTIMATE_STORAGE.get(), UltimateStorageScreen::new);
        ScreenManager.registerFactory(ModMenus.STORAGE_LINK.get(), StorageLinkScreen::new);
        ScreenManager.registerFactory(ModMenus.LOLI_BLACKLIST.get(), LoliBlacklistScreen::new);
        ScreenManager.registerFactory(ModMenus.PASSWORD_WORKBENCH.get(), PasswordWorkbenchScreen::new);
        ClientKeybinds.register();
        RenderingRegistry.registerEntityRenderingHandler(ModEntities.LOLI.get(), LoliRenderer::new);
        // 与原版 differentEnd 一致：生物灵魂满档使用 _end 模型。
        ItemProperties.register(
                com.anotherstar.lolipickaxe.registry.ModItems.ENTITY_SOUL_ADDON.get(),
                new ResourceLocation(LoliPickaxe.MODID, "end"),
                (stack, level, entity, seed) ->
                        com.anotherstar.lolipickaxe.item.AddonItem.tier(stack)
                                >= com.anotherstar.lolipickaxe.item.UpgradeType.ENTITY_SOUL.maxLevel ? 1.0F : 0.0F);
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
