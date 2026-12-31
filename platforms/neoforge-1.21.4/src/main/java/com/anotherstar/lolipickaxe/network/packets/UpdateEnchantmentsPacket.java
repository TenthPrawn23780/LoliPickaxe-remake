package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.config.LoliConfig;

public final class UpdateEnchantmentsPacket implements CustomPacketPayload {

    /** 包 id：UpdateEnchantmentsPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<UpdateEnchantmentsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "update_enchantments"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateEnchantmentsPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), UpdateEnchantmentsPacket::decode);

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
            // 附魔注册表来自数据包，只能从服务端世界的 registryAccess() 取。
            var registry = player.level().registryAccess()
                    .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            ResourceLocation id = ResourceLocation.tryParse(enchantment);
            if (id == null) return;
            var ench = registry.get(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.ENCHANTMENT, id)).orElse(null);
            if (ench == null) return;
            var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(stack.getEnchantments());
            if (level <= 0) mutable.removeIf(h -> h.equals(ench));
            else mutable.set(ench, Math.min(level, LoliConfig.enchantmentCap));
            stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, mutable.toImmutable());
            player.getInventory().setChanged();
        });
    }
}
