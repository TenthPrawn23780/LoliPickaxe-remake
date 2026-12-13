package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.storage.LoliStore;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundNBT;

/**
 * 客户端持有的储物室快照。
 *
 * <p>储物室不走容器，服务端每次操作后用 {@code LoliStorageSyncPacket} 推一份完整数据过来，
 * 这里存下来给界面渲染用。</p>
 */
public final class LoliStorageClient {

    private static int page;
    private static int pageCount = 1;
    private static LoliStore.Page data = new LoliStore.Page();

    private LoliStorageClient() {}

    public static int page() { return page; }

    public static int pageCount() { return pageCount; }

    public static LoliStore.Page data() { return data; }

    /** 服务端推来一份新数据：已有界面就刷新，没有就打开。 */
    public static void accept(int page, int pageCount, CompoundNBT tag) {
        LoliStorageClient.page = page;
        LoliStorageClient.pageCount = Math.max(1, pageCount);
        LoliStorageClient.data = LoliStore.fromTag(tag);

        Minecraft mc = Minecraft.getInstance();
        if (mc.currentScreen instanceof LoliStorageScreen) {
            ((LoliStorageScreen) mc.currentScreen).refresh();
        } else {
            mc.displayGuiScreen(new LoliStorageScreen());
        }
    }
}
