package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;

public class ModMenus {

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, LoliPickaxe.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<LoliPickaxeMenu>> LOLI_PICKAXE =
            MENUS.register("loli_pickaxe", () -> IMenuTypeExtension.create((id, inv, buf) -> new LoliPickaxeMenu(id, inv)));

    public static final DeferredHolder<MenuType<?>, MenuType<LoliBlacklistMenu>> LOLI_BLACKLIST =
            MENUS.register("loli_blacklist", () -> IMenuTypeExtension.create((id, inv, buf) -> new LoliBlacklistMenu(id, inv)));

    public static final DeferredHolder<MenuType<?>, MenuType<PasswordWorkbenchMenu>> PASSWORD_WORKBENCH =
            MENUS.register("password_workbench", () -> IMenuTypeExtension.create((id, inv, buf) -> new PasswordWorkbenchMenu(id, inv)));

    public static final DeferredHolder<MenuType<?>, MenuType<StorageLinkMenu>> STORAGE_LINK =
            MENUS.register("storage_link", () -> IMenuTypeExtension.create((id, inv, buf) ->
                    new StorageLinkMenu(id, inv, buf.readBlockPos())));

    public static final DeferredHolder<MenuType<?>, MenuType<UltimateStorageMenu>> ULTIMATE_STORAGE =
            MENUS.register("ultimate_storage", () -> IMenuTypeExtension.create((id, inv, buf) -> new UltimateStorageMenu(id, inv)));

    private ModMenus() {}

    /**
     * 玩家背包（3×9）+ 快捷栏（9）共用布局；topY 为背包首行 y，快捷栏在其下 58 像素。
     * 通过 adder 回调（通常是 {@code this::addSlot}）加入，因为 addSlot 是 protected。
     */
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
