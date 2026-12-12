package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import com.anotherstar.lolipickaxe.link.StorageLinkScreen;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;

/** 客户端注册：容器界面、实体模型与渲染器、物品属性。 */
public final class ClientEvents {

    private ClientEvents() {}

    public static void register() {
        MenuScreens.register(ModMenus.LOLI_PICKAXE.get(), LoliPickaxeScreen::new);
        MenuScreens.register(ModMenus.ULTIMATE_STORAGE.get(), UltimateStorageScreen::new);
        MenuScreens.register(ModMenus.STORAGE_LINK.get(), StorageLinkScreen::new);
        MenuScreens.register(ModMenus.LOLI_BLACKLIST.get(), LoliBlacklistScreen::new);
        MenuScreens.register(ModMenus.PASSWORD_WORKBENCH.get(), PasswordWorkbenchScreen::new);

        EntityRendererRegistry.register(ModEntities.LOLI.get(), LoliRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(LoliModel.LAYER, LoliModel::createBodyLayer);

        // 与原版 differentEnd 一致：生物灵魂满档使用 _end 模型。
        ItemProperties.register(ModItems.ENTITY_SOUL_ADDON.get(),
                ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, "end"),
                (stack, level, entity, seed) -> AddonItem.tier(stack) >= UpgradeType.ENTITY_SOUL.maxLevel ? 1.0F : 0.0F);
    }
}
