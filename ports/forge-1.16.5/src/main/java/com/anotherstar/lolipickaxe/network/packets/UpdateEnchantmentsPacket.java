package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.Registry;

import java.util.Map;

/** 修改主手氪金萝莉的单个附魔等级（≤0 表示移除）。 */
public final class UpdateEnchantmentsPacket {

    private String enchantment = "";
    private int level;

    public UpdateEnchantmentsPacket() {}

    public UpdateEnchantmentsPacket(String enchantment, int level) {
        this.enchantment = enchantment == null ? "" : enchantment;
        this.level = level;
    }

    public UpdateEnchantmentsPacket(PacketBuffer buf) {
        this.enchantment = buf.readUtf(128);
        this.level = buf.readVarInt();
    }

    public void encode(PacketBuffer buf) {
        buf.writeUtf(enchantment, 128);
        buf.writeVarInt(level);
    }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof LoliPickaxeItem)) return;
            Enchantment ench = Registry.ENCHANTMENT.get(ResourceLocation.tryParse(enchantment));
            if (ench == null) return;
            Map<Enchantment, Integer> map = EnchantmentHelper.getEnchantments(stack);
            if (level <= 0) {
                map.remove(ench);
            } else {
                int cap = PacketHelper.configInt("enchantmentCap", 255);
                map.put(ench, Integer.valueOf(Math.min(level, Math.max(1, cap))));
            }
            EnchantmentHelper.setEnchantments(map, stack);
            player.inventory.setChanged();
        });
    }
}
