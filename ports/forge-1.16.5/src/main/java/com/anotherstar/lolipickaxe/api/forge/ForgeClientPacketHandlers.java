package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** 1.20.1 Forge 客户端包处理实现。只在客户端加载，专用服务器不会解析到本类。 */
public final class ForgeClientPacketHandlers implements ClientPacketHandlers {

    public static final ForgeClientPacketHandlers INSTANCE = new ForgeClientPacketHandlers();

    private ForgeClientPacketHandlers() {}

    private static LoliPickaxeMenu menu(int containerId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        AbstractContainerMenu open = mc.player.containerMenu;
        if (open instanceof LoliPickaxeMenu && ((LoliPickaxeMenu) open).containerId == containerId) {
            return (LoliPickaxeMenu) open;
        }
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
