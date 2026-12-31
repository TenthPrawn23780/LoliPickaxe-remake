package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Fabric 客户端包处理实现（对应源本 {@code api/forge/ForgeClientPacketHandlers}）。
 * 只在客户端入口安装，专用服务器不会解析到本类。
 */
public final class FabricClientPacketHandlers implements ClientPacketHandlers {

    public static final FabricClientPacketHandlers INSTANCE = new FabricClientPacketHandlers();

    private FabricClientPacketHandlers() {}

    private static LoliPickaxeMenu menu(int containerId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        AbstractContainerMenu open = mc.player.containerMenu;
        if (open instanceof LoliPickaxeMenu loli && loli.containerId == containerId) return loli;
        return null;
    }

    @Override public void showEffect(int type, int ticks) {
        com.anotherstar.lolipickaxe.client.ClientEffects.show(type, ticks);
    }

    @Override public void setFluidCounts(int containerId, String[] ids, String[] amounts) {
        LoliPickaxeMenu m = menu(containerId);
        if (m != null) m.setFluidCounts(ids, amounts);
    }

    @Override public void setSpecialDelta(int containerId, int[] removed,
            com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {
        LoliPickaxeMenu m = menu(containerId);
        if (m != null) m.applySpecialDelta(removed, changed);
    }

    @Override public void setSpecialEntries(int containerId,
            com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {
        LoliPickaxeMenu m = menu(containerId);
        if (m != null) m.setSpecials(entries);
    }

    @Override public void setStorageCounts(int containerId, String[] counts) {
        LoliPickaxeMenu m = menu(containerId);
        if (m != null) m.setVirtualCounts(counts);
    }

    @Override public void applyCountDelta(int containerId, int[] slots, String[] counts) {
        LoliPickaxeMenu m = menu(containerId);
        if (m != null) m.applyCountDelta(slots, counts);
    }
}
