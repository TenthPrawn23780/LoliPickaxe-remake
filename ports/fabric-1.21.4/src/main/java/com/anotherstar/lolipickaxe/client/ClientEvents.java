package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

/** 客户端注册：容器界面、实体模型与渲染器、物品属性。 */
public final class ClientEvents {

    private ClientEvents() {}

    public static void register() {
        MenuScreens.register(ModMenus.LOLI_PICKAXE.get(), LoliPickaxeScreen::new);
        MenuScreens.register(ModMenus.ULTIMATE_STORAGE.get(), UltimateStorageScreen::new);
        MenuScreens.register(ModMenus.LOLI_BLACKLIST.get(), LoliBlacklistScreen::new);
        MenuScreens.register(ModMenus.PASSWORD_WORKBENCH.get(), PasswordWorkbenchScreen::new);
        MenuScreens.register(ModMenus.STORAGE_LINK.get(),
                com.anotherstar.lolipickaxe.link.StorageLinkScreen::new);

        EntityRendererRegistry.register(ModEntities.LOLI.get(), LoliRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(LoliModel.LAYER, LoliModel::createBodyLayer);
    }
}
