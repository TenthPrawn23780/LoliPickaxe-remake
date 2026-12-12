package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.container.ContainerType;
import net.minecraft.inventory.container.Slot;
import net.minecraftforge.common.extensions.IForgeContainerType;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.network.IContainerFactory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Consumer;

/**
 * 容器类型注册表（1.16.5）。
 *
 * <p>1.16.5 的容器类型在 {@code ForgeRegistries.CONTAINERS}，带额外数据的界面
 * （链接方块需要 BlockPos）用 {@link ContainerType#create(IContainerFactory)}
 * 接收 {@code PacketBuffer}。1.17+ 的 {@code IForgeContainerType} 在这里不存在。</p>
 */
public final class ModMenus {

    public static final DeferredRegister<ContainerType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.CONTAINERS, LoliPickaxe.MODID);

    public static final RegistryObject<ContainerType<LoliPickaxeMenu>> LOLI_PICKAXE =
            MENUS.register("loli_pickaxe", () -> net.minecraftforge.common.extensions.IForgeContainerType.create(
                    (int id, net.minecraft.entity.player.PlayerInventory inv, net.minecraft.network.PacketBuffer buf) -> new LoliPickaxeMenu(id, inv)));

    public static final RegistryObject<ContainerType<LoliBlacklistMenu>> LOLI_BLACKLIST =
            MENUS.register("loli_blacklist", () -> net.minecraftforge.common.extensions.IForgeContainerType.create(
                    (int id, net.minecraft.entity.player.PlayerInventory inv, net.minecraft.network.PacketBuffer buf) -> new LoliBlacklistMenu(id, inv)));

    public static final RegistryObject<ContainerType<PasswordWorkbenchMenu>> PASSWORD_WORKBENCH =
            MENUS.register("password_workbench", () -> net.minecraftforge.common.extensions.IForgeContainerType.create(
                    (int id, net.minecraft.entity.player.PlayerInventory inv, net.minecraft.network.PacketBuffer buf) -> new PasswordWorkbenchMenu(id, inv)));

    public static final RegistryObject<ContainerType<StorageLinkMenu>> STORAGE_LINK =
            MENUS.register("storage_link", () -> net.minecraftforge.common.extensions.IForgeContainerType.create(
                    (IContainerFactory<StorageLinkMenu>) (id, inv, buf) ->
                            new StorageLinkMenu(id, inv, buf.readBlockPos())));

    public static final RegistryObject<ContainerType<UltimateStorageMenu>> ULTIMATE_STORAGE =
            MENUS.register("ultimate_storage", () -> net.minecraftforge.common.extensions.IForgeContainerType.create(
                    (int id, net.minecraft.entity.player.PlayerInventory inv, net.minecraft.network.PacketBuffer buf) -> new UltimateStorageMenu(id, inv)));

    private ModMenus() {}

    /**
     * 玩家背包（3×9）+ 快捷栏（9）共用布局；topY 为背包首行 y，快捷栏在其下 58 像素。
     * 通过 adder 回调（通常是 {@code this::addSlot}）加入，因为 addSlot 是 protected。
     */
    public static void addPlayerSlots(Consumer<Slot> adder, PlayerInventory inventory, int topY) {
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
