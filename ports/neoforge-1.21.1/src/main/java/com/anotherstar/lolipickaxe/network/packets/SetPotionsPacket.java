package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import java.util.List;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.resources.ResourceLocation;

public final class SetPotionsPacket implements CustomPacketPayload {

    /** 包 id：SetPotionsPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<SetPotionsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "set_potions"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SetPotionsPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), SetPotionsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SetPotionsPacket decode(RegistryFriendlyByteBuf buf) { return new SetPotionsPacket(buf); }
    private java.util.List<String> effects = new java.util.ArrayList<>();
    private java.util.List<Integer> levels = new java.util.ArrayList<>();
    public SetPotionsPacket() {}
    public SetPotionsPacket(java.util.List<String> effects, java.util.List<Integer> levels) {
        this.effects = effects; this.levels = levels;
    }
    public SetPotionsPacket(FriendlyByteBuf buf) {
        int n = Math.max(0, Math.min(buf.readVarInt(), 64));
        for (int i = 0; i < n; i++) {
            effects.add(buf.readUtf(128));
            levels.add(buf.readVarInt());
        }
    }
    public void encode(FriendlyByteBuf buf) {
        int n = Math.min(Math.min(effects.size(), levels.size()), 64);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(effects.get(i), 128);
            buf.writeVarInt(levels.get(i));
        }
    }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            int n = Math.min(Math.min(effects.size(), levels.size()), 64);
            for (int i = 0; i < n; i++) {
                var effect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                        .get(ResourceLocation.tryParse(effects.get(i)));
                if (effect == null) continue;
                int amp = Math.max(0, Math.min(levels.get(i), 10));
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.putString("id", effects.get(i));
                tag.putInt("lvl", amp);
                list.add(tag);
            }
            var data = com.anotherstar.lolipickaxe.api.ItemDataHolder.get();
            var tag = data.editableTag(stack);
            tag.put("LoliPotion", list);
            data.setTag(stack, tag);
            player.getInventory().setChanged();
            player.displayClientMessage(Component.translatable("message.lolipickaxe.potions_updated"), true);
        });
    }
}
