package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.registry.Reg;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * 菜单类型注册（Fabric 1.21）。
 * 1.21 起 Fabric 移除了 ScreenHandlerRegistry，直接用原版 MenuType + Registry.register。
 */
public class ModMenus {

    public static final Reg<MenuType<LoliPickaxeMenu>> LOLI_PICKAXE = menu("loli_pickaxe",
            (id, inv) -> new LoliPickaxeMenu(id, inv));
    public static final Reg<MenuType<LoliBlacklistMenu>> LOLI_BLACKLIST = menu("loli_blacklist",
            (id, inv) -> new LoliBlacklistMenu(id, inv));
    public static final Reg<MenuType<PasswordWorkbenchMenu>> PASSWORD_WORKBENCH = menu("password_workbench",
            (id, inv) -> new PasswordWorkbenchMenu(id, inv));
    public static final Reg<MenuType<UltimateStorageMenu>> ULTIMATE_STORAGE = menu("ultimate_storage",
            (id, inv) -> new UltimateStorageMenu(id, inv));

    /** 链接方块菜单：额外数据用 BlockPos。 */
    public static final Reg<MenuType<com.anotherstar.lolipickaxe.link.StorageLinkMenu>> STORAGE_LINK =
            Reg.of(BuiltInRegistries.MENU, "storage_link",
                    new MenuType<>((id, inv, buf) ->
                            new com.anotherstar.lolipickaxe.link.StorageLinkMenu(id, inv, buf.readBlockPos())));

    private static <T extends AbstractContainerMenu> Reg<MenuType<T>> menu(
            String name, MenuType.MenuSupplier<T> factory) {
        return Reg.of(BuiltInRegistries.MENU, name, new MenuType<>(factory));
    }

    public static void bootstrap() {}

    private ModMenus() {}

    /** 玩家背包（3×9）+ 快捷栏（9）共用布局；topY 为背包首行 y，快捷栏在其下 58 像素。 */
    public static void addPlayerSlots(java.util.function.Consumer<net.minecraft.world.inventory.Slot> adder, Inventory inventory, int topY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                adder.accept(new net.minecraft.world.inventory.Slot(inventory, col + row * 9 + 9, 8 + col * 18, topY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            adder.accept(new net.minecraft.world.inventory.Slot(inventory, col, 8 + col * 18, topY + 58));
        }
    }
}
