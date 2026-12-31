package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import java.util.List;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.registries.ForgeRegistries;

public final class SetPotionsPacket {
    private java.util.List<String> effects = new java.util.ArrayList<>();
    private java.util.List<Integer> levels = new java.util.ArrayList<>();
    public SetPotionsPacket() {}
    public SetPotionsPacket(java.util.List<String> effects, java.util.List<Integer> levels) {
        this.effects = effects; this.levels = levels;
    }
    public SetPotionsPacket(PacketBuffer buf) {
        int n = Math.max(0, Math.min(buf.readVarInt(), 64));
        for (int i = 0; i < n; i++) {
            effects.add(buf.readString(128));
            levels.add(buf.readVarInt());
        }
    }
    public void encode(PacketBuffer buf) {
        int n = Math.min(Math.min(effects.size(), levels.size()), 64);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeString(effects.get(i), 128);
            buf.writeVarInt(levels.get(i));
        }
    }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            net.minecraft.nbt.ListNBT list = new net.minecraft.nbt.ListNBT();
            int n = Math.min(Math.min(effects.size(), levels.size()), 64);
            for (int i = 0; i < n; i++) {
                net.minecraft.util.ResourceLocation effectId =
                        com.anotherstar.lolipickaxe.LoliPickaxe.tryResourceLocation(effects.get(i));
                net.minecraft.potion.Effect effect = effectId == null ? null
                        : net.minecraftforge.registries.ForgeRegistries.POTIONS.getValue(effectId);
                if (effect == null) continue;
                int amp = Math.max(0, Math.min(levels.get(i), 10));
                net.minecraft.nbt.CompoundNBT tag = new net.minecraft.nbt.CompoundNBT();
                tag.putString("id", effects.get(i));
                tag.putInt("lvl", amp);
                list.add(tag);
            }
            stack.getOrCreateTag().put("LoliPotion", list);
            player.inventory.markDirty();
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.potions_updated"), true);
        });
    }
}
