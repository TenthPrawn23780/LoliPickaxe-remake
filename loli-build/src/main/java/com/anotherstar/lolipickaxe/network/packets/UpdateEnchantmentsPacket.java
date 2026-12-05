package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

public final class UpdateEnchantmentsPacket {
    private String enchantment = "";
    private int level;
    public UpdateEnchantmentsPacket() {}
    public UpdateEnchantmentsPacket(String enchantment, int level) { this.enchantment = enchantment; this.level = level; }
    public UpdateEnchantmentsPacket(FriendlyByteBuf buf) { this.enchantment = buf.readUtf(128); this.level = buf.readVarInt(); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(enchantment, 128); buf.writeVarInt(level); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            var ench = net.minecraft.core.registries.BuiltInRegistries.ENCHANTMENT.get(ResourceLocation.tryParse(enchantment));
            if (ench == null) return;
            var map = net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack);
            if (level <= 0) map.remove(ench);
            else map.put(ench, Math.min(level, LoliConfig.enchantmentCap));
            net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(map, stack);
            player.getInventory().setChanged();
        });
    }
}
