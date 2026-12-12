package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TranslationTextComponent;

public final class ForceEntityCleanupPacket {

    enum Target { BUGGED, ALL }

    private Target target = Target.BUGGED;

    public ForceEntityCleanupPacket() {}
    public ForceEntityCleanupPacket(Target target) { this.target = target; }
    public ForceEntityCleanupPacket(PacketBuffer buf) {
        // 伪造的下标会让 Target.values()[i] 抛 ArrayIndexOutOfBounds，直接在主线程崩服，这里先兜底。
        int ordinal = buf.readVarInt();
        Target[] values = Target.values();
        this.target = ordinal >= 0 && ordinal < values.length ? values[ordinal] : Target.BUGGED;
    }
    public void encode(PacketBuffer buf) { buf.writeVarInt(target.ordinal()); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.getHeldItemMainhand().getItem() instanceof com.anotherstar.lolipickaxe.item.BugEntityClearItem)) return;
            int removed = 0;
            for (com.anotherstar.lolipickaxe.entity.LoliEntity e :
                    player.world.getEntitiesWithinAABB(com.anotherstar.lolipickaxe.entity.LoliEntity.class,
                            new AxisAlignedBB(player.getPosition()).grow(128))) {
                if (target == Target.ALL || e.isBugged()) { e.remove(); removed++; }
            }
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.cleanup", removed), true);
        });
    }
}
