package com.anotherstar.lolipickaxe.api;

/**
 * 客户端收包后的界面更新动作。
 *
 * <p>这些动作必须运行在主线程且只在客户端执行。Forge 用
 * {@code DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)}，Fabric/NeoForge
 * 用各自的 EnvType / 客户端入口。把动作集中到这里，包类只做
 * 「判断方向 → 调本接口 → setHandled」，不再引用任何 loader API。</p>
 *
 * <p>专用服务器上本类的方法永远不会被调用；为避免类加载期触碰
 * {@code net.minecraft.client.Minecraft}，所有客户端类型引用都放在
 * {@code api/forge/ForgeClientPacketHandlers} 里。</p>
 */
public interface ClientPacketHandlers {

    void showEffect(int type, int ticks);

    void setFluidCounts(int containerId, String[] ids, String[] amounts);

    void setSpecialDelta(int containerId, int[] removed,
                         com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed);

    void setSpecialEntries(int containerId,
                           com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries);

    void setStorageCounts(int containerId, String[] counts);

    void applyCountDelta(int containerId, int[] slots, String[] counts);
}
