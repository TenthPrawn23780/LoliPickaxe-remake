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
            // 1.21.1：附魔在 ItemStack 上以 DataComponents.ENCHANTMENTS 存储，键为 Holder<Enchantment>。
            // 1.21.1：附魔是数据驱动注册表，通过 RegistryAccess 查询 Holder。
            // 附魔是数据驱动注册表：从玩家所在世界的 RegistryAccess 读，避免 Missing registry 崩溃。
            var ench = player.level().registryAccess()
                    .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOptional(ResourceLocation.tryParse(enchantment))
                    .map(registry::wrapAsHolder).orElse(null);
            if (ench == null) return;
            // 用 Mutable 做读-改-写，避免直接构造不可变集合。
            var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                    stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                            net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY));
            if (level <= 0) mutable.set(ench, 0);
            else mutable.set(ench, Math.min(level, LoliConfig.enchantmentCap));
            stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, mutable.toImmutable());
            player.getInventory().setChanged();
        });
    }
}
