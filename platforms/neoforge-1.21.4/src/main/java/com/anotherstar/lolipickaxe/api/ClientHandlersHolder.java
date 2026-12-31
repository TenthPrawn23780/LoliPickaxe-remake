package com.anotherstar.lolipickaxe.api;

/** 客户端包处理实现的注入点；服务端或未注入时所有方法都是空操作。 */
public final class ClientHandlersHolder {

    private static volatile ClientPacketHandlers instance;

    private ClientHandlersHolder() {}

    public static void install(ClientPacketHandlers handlers) {
        instance = handlers;
    }

    public static ClientPacketHandlers get() {
        ClientPacketHandlers current = instance;
        return current != null ? current : NOOP;
    }

    /** 未注入时安全空操作。 */
    public static final ClientPacketHandlers NOOP = new ClientPacketHandlers() {
        @Override public void showEffect(int type, int ticks) {}
        @Override public void setFluidCounts(int containerId, String[] ids, String[] amounts) {}
        @Override public void setSpecialDelta(int containerId, int[] removed,
                com.anotherstar.lolipickaxe.storage.StorageSpecial[] changed) {}
        @Override public void setSpecialEntries(int containerId,
                com.anotherstar.lolipickaxe.storage.StorageSpecial[] entries) {}
        @Override public void setStorageCounts(int containerId, String[] counts) {}
        @Override public void applyCountDelta(int containerId, int[] slots, String[] counts) {}
    };
}
