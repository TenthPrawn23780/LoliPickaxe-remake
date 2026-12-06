package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

public final class ForceEntityCleanupPacket implements CustomPacketPayload {

    /** 包 id：ForceEntityCleanupPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<ForceEntityCleanupPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p23"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, ForceEntityCleanupPacket> STREAM_CODEC =
            StreamCodec.of(ForceEntityCleanupPacket::encode, ForceEntityCleanupPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static ForceEntityCleanupPacket decode(RegistryFriendlyByteBuf buf) { return new ForceEntityCleanupPacket(buf); }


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

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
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
