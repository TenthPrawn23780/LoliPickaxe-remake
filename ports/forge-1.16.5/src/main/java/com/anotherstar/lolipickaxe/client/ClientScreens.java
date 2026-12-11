package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.link.StorageLinkScreen;
import net.minecraft.client.gui.ScreenManager;

/**
 * 客户端界面注册（只在物理客户端加载）。
 * 1.16.5 用 ScreenManager.registerFactory 绑定容器类型与界面类。
 */
public final class ClientScreens {

    private ClientScreens() {}

    public static void register() {
        ScreenManager.registerFactory(
                com.anotherstar.lolipickaxe.menu.ModMenus.STORAGE_LINK.get(),
                StorageLinkScreen::new);
    }
}
