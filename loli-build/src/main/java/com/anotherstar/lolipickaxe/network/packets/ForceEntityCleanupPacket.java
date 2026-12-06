package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;
import net.minecraft.world.phys.AABB;

public final class ForceEntityCleanupPacket {

    enum Target { BUGGED, ALL }

    private Target target = Target.BUGGED;

    public ForceEntityCleanupPacket() {}
    public ForceEntityCleanupPacket(Target target) { this.target = target; }
    public ForceEntityCleanupPacket(FriendlyByteBuf buf) {
        // 伪造的下标会让 Target.values()[i] 抛 ArrayIndexOutOfBounds，直接在主线程崩服，这里先兜底。
        int ordinal = buf.readVarInt();
        Target[] values = Target.values();
        this.target = ordinal >= 0 && ordinal < values.length ? values[ordinal] : Target.BUGGED;
    }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(target.ordinal()); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.BugEntityClearItem)) return;
            int removed = 0;
            for (com.anotherstar.lolipickaxe.entity.LoliEntity e :
                    player.level().getEntitiesOfClass(com.anotherstar.lolipickaxe.entity.LoliEntity.class,
                            new AABB(player.blockPosition()).inflate(128))) {
                if (target == Target.ALL || e.isBugged()) { e.discard(); removed++; }
            }
            player.displayClientMessage(Component.translatable("message.lolipickaxe.cleanup", removed), true);
        });
    }
}
