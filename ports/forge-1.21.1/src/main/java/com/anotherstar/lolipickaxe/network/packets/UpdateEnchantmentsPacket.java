package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.resources.ResourceLocation;

public final class UpdateEnchantmentsPacket {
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
            var registry = com.anotherstar.lolipickaxe.api.Registries121.VANILLA
                    .registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            var ench = registry.getHolder(ResourceLocation.tryParse(enchantment)).orElse(null);
            if (ench == null) return;
            var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(stack.getEnchantments());
            if (level <= 0) mutable.removeIf(h -> h.equals(ench));
            else mutable.set(ench, Math.min(level, LoliConfig.enchantmentCap));
            stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, mutable.toImmutable());
            player.getInventory().setChanged();
        });
    }
}
