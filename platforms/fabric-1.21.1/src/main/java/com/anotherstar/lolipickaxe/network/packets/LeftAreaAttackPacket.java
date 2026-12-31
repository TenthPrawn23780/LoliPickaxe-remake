package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;

public final class LeftAreaAttackPacket implements CustomPacketPayload {

    /** 包 id：LeftAreaAttackPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<LeftAreaAttackPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p30"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, LeftAreaAttackPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), LeftAreaAttackPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static LeftAreaAttackPacket decode(RegistryFriendlyByteBuf buf) { return new LeftAreaAttackPacket(buf); }

    public LeftAreaAttackPacket() {}
    public LeftAreaAttackPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
            if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(stack, player)) return;
            boolean ultimate = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            if (!ultimate && com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                    stack, com.anotherstar.lolipickaxe.item.UpgradeType.QUARTZ) <= 0
                    && com.anotherstar.lolipickaxe.core.Factorial.level(stack) <= 0) return;
            com.anotherstar.lolipickaxe.event.AreaAttackEvents.leftAreaAttack(player, stack);
        });
    }
}
