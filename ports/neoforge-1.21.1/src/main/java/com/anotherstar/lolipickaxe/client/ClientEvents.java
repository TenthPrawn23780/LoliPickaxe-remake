package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.menu.ModMenus;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import com.anotherstar.lolipickaxe.link.StorageLinkScreen;

@EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientEvents {

    private ClientEvents() {}

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LoliModel.LAYER, LoliModel::createBodyLayer);
    }

    /** NeoForge 21.1：菜单界面必须在 RegisterMenuScreensEvent（mod 总线）里注册。 */
    @SubscribeEvent
    public static void onRegisterScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(ModMenus.LOLI_PICKAXE.get(), LoliPickaxeScreen::new);
        event.register(ModMenus.ULTIMATE_STORAGE.get(), UltimateStorageScreen::new);
        event.register(ModMenus.STORAGE_LINK.get(), StorageLinkScreen::new);
        event.register(ModMenus.LOLI_BLACKLIST.get(), LoliBlacklistScreen::new);
        event.register(ModMenus.PASSWORD_WORKBENCH.get(), PasswordWorkbenchScreen::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // 6 个 S->C 包的界面同步依赖这个注入点；只在物理客户端安装，服务端保持未注入。
            com.anotherstar.lolipickaxe.api.ClientHandlersHolder.install(
                    com.anotherstar.lolipickaxe.api.neoforge.NeoForgeClientPacketHandlers.INSTANCE);
            // NeoForge 21.1：MenuScreens.register 是私有的，改在 RegisterMenuScreensEvent 里注册。
            // 这些注册移到 ModMenus 的 screen 注册事件（见 NeoForgeClientSetup）。
            EntityRenderers.register(ModEntities.LOLI.get(), LoliRenderer::new);
            // 与原版 differentEnd 一致：生物灵魂满档使用 _end 模型。
            net.minecraft.client.renderer.item.ItemProperties.register(
                    com.anotherstar.lolipickaxe.registry.ModItems.ENTITY_SOUL_ADDON.get(),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, "end"),
                    (stack, level, entity, seed) ->
                            com.anotherstar.lolipickaxe.item.AddonItem.tier(stack)
                                    >= com.anotherstar.lolipickaxe.item.UpgradeType.ENTITY_SOUL.maxLevel ? 1.0F : 0.0F);
        });
    }
}
