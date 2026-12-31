package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import java.util.UUID;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class SetSmallLoliConfigPacket implements CustomPacketPayload {

    /** 包 id：SetSmallLoliConfigPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<SetSmallLoliConfigPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "set_small_loli_config"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SetSmallLoliConfigPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), SetSmallLoliConfigPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SetSmallLoliConfigPacket decode(RegistryFriendlyByteBuf buf) { return new SetSmallLoliConfigPacket(buf); }
    private String key = "";
    private String value = "";
    public SetSmallLoliConfigPacket() {}
    public SetSmallLoliConfigPacket(String key, String value) { this.key = key; this.value = value; }
    public SetSmallLoliConfigPacket(FriendlyByteBuf buf) { this.key = buf.readUtf(32); this.value = buf.readUtf(32); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(key, 32); buf.writeUtf(value, 32); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (stack.isEmpty()) return;
            // 氪金萝莉只允许修改自己的单件挖掘范围；其余单件配置仍只属于普通萝莉。
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                    && !"diggingRange".equals(key)) return;
            // 「非制作者使用」开关只有制作者能改。
            if ("creatorOnly".equals(key)) {
                java.util.UUID creator = com.anotherstar.lolipickaxe.core.Factorial.creator(stack);
                if (creator != null && !creator.equals(player.getUUID())) {
                    player.displayClientMessage(Component.translatable("message.lolipickaxe.not_creator_config"), true);
                    return;
                }
            }
            if (com.anotherstar.lolipickaxe.config.LegacyLoliSettings.set(stack, key, value)) {
                player.getInventory().setChanged();
            }
        });
    }
}
