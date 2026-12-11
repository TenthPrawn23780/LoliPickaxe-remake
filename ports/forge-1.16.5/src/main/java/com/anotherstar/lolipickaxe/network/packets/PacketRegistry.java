package com.anotherstar.lolipickaxe.network.packets;

import net.minecraftforge.fml.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;

/**
 * 网络包登记表。
 *
 * <p>每个包自己实现 {@link Entry}，在这里按 {@code ports/PACKET-IDS.md} 的固定顺序加入。
 * 这样 id 与实现解耦：新增包只需在建表处追加一行，不会打乱已有 id。</p>
 */
public final class PacketRegistry {

    /** 单个网络包需要提供 id 与注册动作。 */
    public interface Entry {
        int id();
        void register(SimpleChannel channel);
    }

    private static final List<Entry> ENTRIES = new ArrayList<Entry>();

    private PacketRegistry() {}

    /** 按 id 升序注册，保证协议两侧顺序一致。 */
    public static void registerAll(SimpleChannel channel) {
        List<Entry> sorted = new ArrayList<Entry>(ENTRIES);
        java.util.Collections.sort(sorted, new java.util.Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) { return Integer.compare(a.id(), b.id()); }
        });
        for (Entry entry : sorted) entry.register(channel);
    }

    public static int count() { return ENTRIES.size(); }

    public static void add(Entry entry) {
        if (entry != null) ENTRIES.add(entry);
    }
}
