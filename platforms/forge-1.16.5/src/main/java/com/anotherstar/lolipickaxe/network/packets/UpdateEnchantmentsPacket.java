package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.util.ResourceLocation;
import net.minecraft.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;

public final class UpdateEnchantmentsPacket {
    private String enchantment = "";
    private int level;
    public UpdateEnchantmentsPacket() {}
    public UpdateEnchantmentsPacket(String enchantment, int level) { this.enchantment = enchantment; this.level = level; }
    public UpdateEnchantmentsPacket(PacketBuffer buf) { this.enchantment = buf.readString(128); this.level = buf.readVarInt(); }
    public void encode(PacketBuffer buf) { buf.writeString(enchantment, 128); buf.writeVarInt(level); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getHeldItemMainhand();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            Enchantment ench = net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getValue(com.anotherstar.lolipickaxe.LoliPickaxe.tryResourceLocation(enchantment));
            if (ench == null) return;
            java.util.Map<Enchantment, Integer> map = net.minecraft.enchantment.EnchantmentHelper.getEnchantments(stack);
            if (level <= 0) map.remove(ench);
            else map.put(ench, Math.min(level, LoliConfig.enchantmentCap));
            net.minecraft.enchantment.EnchantmentHelper.setEnchantments(map, stack);
            player.inventory.markDirty();
        });
    }
}
