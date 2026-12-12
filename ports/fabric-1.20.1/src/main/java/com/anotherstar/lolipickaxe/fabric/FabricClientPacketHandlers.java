package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Fabric 客户端包处理实现。只在客户端加载，专用服务器不会解析到本类。 */
public final class FabricClientPacketHandlers implements ClientPacketHandlers {

    public static final FabricClientPacketHandlers INSTANCE = new FabricClientPacketHandlers();

    private FabricClientPacketHandlers() {}

    private static LoliPickaxeMenu menu(int containerId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return null;
        AbstractContainerMenu open = minecraft.player.containerMenu;
        if (open instanceof LoliPickaxeMenu loli && loli.containerId == containerId) return loli;
        return null;
    }

    @Override
    public void showEffect(int type, int ticks) {
        com.anotherstar.lolipickaxe.client.ClientEffects.show(type, ticks);
    }

    @Override
    public void setFluidCounts(int containerId, String[] ids, String[] amounts) {
        LoliPickaxeMenu menu = menu(containerId);
        if (menu != null) menu.setFluidCounts(ids, amounts);
    }

    @Override
    public void setSpecialDelta(int containerId, int[] removed,
                                com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        LoliPickaxeMenu menu = menu(containerId);
        if (menu != null) menu.applySpecialDelta(removed, changed);
    }

    @Override
    public void setSpecialEntries(int containerId,
                                  com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        LoliPickaxeMenu menu = menu(containerId);
        if (menu != null) menu.setSpecials(entries);
    }

    @Override
    public void setStorageCounts(int containerId, String[] counts) {
        LoliPickaxeMenu menu = menu(containerId);
        if (menu != null) menu.setVirtualCounts(counts);
    }

    @Override
    public void applyCountDelta(int containerId, int[] slots, String[] counts) {
        LoliPickaxeMenu menu = menu(containerId);
        if (menu != null) menu.applyCountDelta(slots, counts);
    }
}
