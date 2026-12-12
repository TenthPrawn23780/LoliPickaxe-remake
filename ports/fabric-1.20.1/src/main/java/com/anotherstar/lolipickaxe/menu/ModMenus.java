package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import com.anotherstar.lolipickaxe.registry.Reg;
import net.fabricmc.fabric.api.screenhandler.v1.ScreenHandlerRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;

public class ModMenus {

    public static final Reg<MenuType<LoliPickaxeMenu>> LOLI_PICKAXE = menu("loli_pickaxe", LoliPickaxeMenu::new);
    public static final Reg<MenuType<LoliBlacklistMenu>> LOLI_BLACKLIST = menu("loli_blacklist", LoliBlacklistMenu::new);
    public static final Reg<MenuType<PasswordWorkbenchMenu>> PASSWORD_WORKBENCH =
            menu("password_workbench", PasswordWorkbenchMenu::new);
    public static final Reg<MenuType<UltimateStorageMenu>> ULTIMATE_STORAGE =
            menu("ultimate_storage", UltimateStorageMenu::new);
    /** 储物室链接方块：开屏包携带方块坐标，客户端工厂据此重建菜单。 */
    public static final Reg<MenuType<StorageLinkMenu>> STORAGE_LINK =
            extendedMenu("storage_link",
                    (id, inventory, buf) -> new StorageLinkMenu(id, inventory, buf.readBlockPos()));


    @SuppressWarnings("deprecation")
    private static <T extends AbstractContainerMenu> Reg<MenuType<T>> menu(
            String name, ScreenHandlerRegistry.SimpleClientHandlerFactory<T> factory) {
        MenuType<T> type = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation(LoliPickaxe.MODID, name), factory);
        return new Reg<>(type);
    }

    @SuppressWarnings("deprecation")
    private static <T extends AbstractContainerMenu> Reg<MenuType<T>> extendedMenu(
            String name, ScreenHandlerRegistry.ExtendedClientHandlerFactory<T> factory) {
        MenuType<T> type = ScreenHandlerRegistry.registerExtended(
                new ResourceLocation(LoliPickaxe.MODID, name), factory);
        return new Reg<>(type);
    }

    public static void bootstrap() {}

    private ModMenus() {}

    /** 玩家背包（3×9）+ 快捷栏（9）共用布局；topY 为背包首行 y，快捷栏在其下 58 像素。 */
    public static void addPlayerSlots(java.util.function.Consumer<Slot> adder, Inventory inventory, int topY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                adder.accept(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, topY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            adder.accept(new Slot(inventory, col, 8 + col * 18, topY + 58));
        }
    }
}
