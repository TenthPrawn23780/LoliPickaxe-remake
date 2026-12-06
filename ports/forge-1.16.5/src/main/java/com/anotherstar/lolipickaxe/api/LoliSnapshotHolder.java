package com.anotherstar.lolipickaxe.api;

/** 未注入时返回空快照（防御仍生效，只是不补回被 purge 的萝莉）。 */
public final class LoliSnapshotHolder {

    private static volatile LoliSnapshotProvider instance;

    private LoliSnapshotHolder() {}

    public static void install(LoliSnapshotProvider provider) { instance = provider; }

    public static java.util.List<net.minecraft.world.item.ItemStack> findPickaxes(net.minecraft.server.level.ServerPlayer player) {
        LoliSnapshotProvider p = instance;
        // List.of 是 Java 9+ API：改用 Collections.emptyList()，语义一致。
        return p == null ? java.util.Collections.<net.minecraft.world.item.ItemStack>emptyList() : p.findPickaxes(player);
    }
}
