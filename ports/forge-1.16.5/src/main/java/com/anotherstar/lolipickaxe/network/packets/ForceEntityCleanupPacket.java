package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TranslationTextComponent;

import java.util.List;

/** 手持清理工具时清理卡住的萝莉实体。 */
public final class ForceEntityCleanupPacket {

    private static final int BUGGED = 0;
    private static final int ALL = 1;

    private int target = BUGGED;

    public ForceEntityCleanupPacket() {}

    public ForceEntityCleanupPacket(int target) { this.target = target; }

    public ForceEntityCleanupPacket(PacketBuffer buf) {
        // 伪造的下标会越界，先钳制到合法范围，避免主线程抛异常崩服。
        int ordinal = buf.readVarInt();
        this.target = ordinal == ALL ? ALL : BUGGED;
    }

    public void encode(PacketBuffer buf) { buf.writeVarInt(target); }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.getMainHandItem().getItem()
                    instanceof com.anotherstar.lolipickaxe.item.BugEntityClearItem)) return;
            int removed = 0;
            List<LoliEntity> entities = player.level.getEntitiesOfClass(LoliEntity.class,
                    new AxisAlignedBB(player.blockPosition()).inflate(128.0D),
                    entity -> true);
            for (LoliEntity entity : entities) {
                if (target == ALL || entity.isBugged()) {
                    entity.remove();
                    removed++;
                }
            }
            player.displayClientMessage(
                    new TranslationTextComponent("message.lolipickaxe.cleanup", Integer.valueOf(removed)), true);
        });
    }
}
