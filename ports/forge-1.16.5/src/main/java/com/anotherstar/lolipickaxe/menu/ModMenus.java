package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.ContainerType;
import net.minecraft.inventory.container.Slot;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;

public class ModMenus {

    public static final DeferredRegister<ContainerType<?>> MENUS =
            DeferredRegister.create(ForgeRegistry.CONTAINER_TYPES, LoliPickaxe.MODID);

    public static final RegistryObject<ContainerType<LoliPickaxeMenu>> LOLI_PICKAXE =
            MENUS.register("loli_pickaxe", () -> IForgeMenuType.create((id, inv, buf) -> new LoliPickaxeMenu(id, inv)));

    public static final RegistryObject<ContainerType<LoliBlacklistMenu>> LOLI_BLACKLIST =
            MENUS.register("loli_blacklist", () -> IForgeMenuType.create((id, inv, buf) -> new LoliBlacklistMenu(id, inv)));

    public static final RegistryObject<ContainerType<PasswordWorkbenchMenu>> PASSWORD_WORKBENCH =
            MENUS.register("password_workbench", () -> IForgeMenuType.create((id, inv, buf) -> new PasswordWorkbenchMenu(id, inv)));

    public static final RegistryObject<ContainerType<StorageLinkMenu>> STORAGE_LINK =
            MENUS.register("storage_link", () -> IForgeMenuType.create((id, inv, buf) ->
                    new StorageLinkMenu(id, inv, buf.readBlockPos())));

    public static final RegistryObject<ContainerType<UltimateStorageMenu>> ULTIMATE_STORAGE =
            MENUS.register("ultimate_storage", () -> IForgeMenuType.create((id, inv, buf) -> new UltimateStorageMenu(id, inv)));

    private ModMenus() {}

    /**
     * 玩家背包（3×9）+ 快捷栏（9）共用布局；topY 为背包首行 y，快捷栏在其下 58 像素。
     * 通过 adder 回调（通常是 {@code this::addSlot}）加入，因为 addSlot 是 protected。
     */
    public static void addPlayerSlots(java.util.function.Consumer<Slot> adder, PlayerInventory inventory, int topY) {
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
