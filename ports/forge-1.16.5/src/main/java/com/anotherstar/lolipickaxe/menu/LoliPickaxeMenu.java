package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.inventory.container.Container;

/**
 * 萝莉镐菜单的 1.16.5 最小 stub。
 *
 * <p>客户端包处理器只做一次 {@code instanceof} 判定并调用这些方法；这里保留完整签名，
 * 方法体为空操作。真正的容器 UI 留待后续接入。</p>
 */
public class LoliPickaxeMenu extends Container {

    public int containerId;

    public LoliPickaxeMenu(int containerId) {
        super(null, containerId);
        this.containerId = containerId;
    }

    /** 1.16.5 的 Container 要求实现该抽象方法：容器仍然有效即可交互。 */
    @Override
    public boolean stillValid(net.minecraft.entity.player.PlayerEntity player) {
        return true;
    }

    public void setFluidCounts(String[] ids, String[] amounts) {}
    public void applySpecialDelta(int[] removed, StorageSpecial[] changed) {}
    public void setSpecials(StorageSpecial[] entries) {}
    public void setVirtualCounts(String[] counts) {}
    public void applyCountDelta(int[] slots, String[] counts) {}
}
