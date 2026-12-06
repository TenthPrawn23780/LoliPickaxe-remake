package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.resources.ResourceLocation;

public final class UpdateEnchantmentsPacket implements CustomPacketPayload {

    /** 包 id：UpdateEnchantmentsPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<UpdateEnchantmentsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p21"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateEnchantmentsPacket> STREAM_CODEC =
            StreamCodec.of(UpdateEnchantmentsPacket::encode, UpdateEnchantmentsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static UpdateEnchantmentsPacket decode(RegistryFriendlyByteBuf buf) { return new UpdateEnchantmentsPacket(buf); }

    private String enchantment = "";
    private int level;
    public UpdateEnchantmentsPacket() {}
    public UpdateEnchantmentsPacket(String enchantment, int level) { this.enchantment = enchantment; this.level = level; }
    public UpdateEnchantmentsPacket(FriendlyByteBuf buf) { this.enchantment = buf.readUtf(128); this.level = buf.readVarInt(); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(enchantment, 128); buf.writeVarInt(level); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            // 1.21.1：附魔在 ItemStack 上以 DataComponents.ENCHANTMENTS 存储，键为 Holder<Enchantment>。
            var ench = net.minecraft.core.registries.BuiltInRegistries.ENCHANTMENT
                    .getHolder(ResourceLocation.tryParse(enchantment)).orElse(null);
            if (ench == null) return;
            var map = new java.util.LinkedHashMap<>(
                    net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack));
            if (level <= 0) map.remove(ench);
            else map.put(ench, Math.min(level, LoliConfig.enchantmentCap));
            stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                    net.minecraft.world.item.component.ItemEnchantments.of(map));
            player.getInventory().setChanged();
        });
    }
}
