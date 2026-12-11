package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.potion.Effect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.TranslationTextComponent;

import java.util.ArrayList;
import java.util.List;

/** 设置萝莉自带的状态效果列表（NBT LoliPotion）。 */
public final class SetPotionsPacket {

    private List<String> effects = new ArrayList<String>();
    private List<Integer> levels = new ArrayList<Integer>();

    public SetPotionsPacket() {}

    public SetPotionsPacket(List<String> effects, List<Integer> levels) {
        this.effects = effects;
        this.levels = levels;
    }

    public SetPotionsPacket(PacketBuffer buf) {
        int n = Math.max(0, Math.min(buf.readVarInt(), 64));
        for (int i = 0; i < n; i++) {
            effects.add(buf.readUtf(128));
            levels.add(buf.readVarInt());
        }
    }

    public void encode(PacketBuffer buf) {
        int n = Math.min(Math.min(effects.size(), levels.size()), 64);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(effects.get(i), 128);
            buf.writeVarInt(levels.get(i));
        }
    }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (!(stack.getItem() instanceof LoliPickaxeItem)) return;
            ListNBT list = new ListNBT();
            int n = Math.min(Math.min(effects.size(), levels.size()), 64);
            for (int i = 0; i < n; i++) {
                Effect effect = Registry.MOB_EFFECT.get(ResourceLocation.tryParse(effects.get(i)));
                if (effect == null) continue;
                int amplifier = Math.max(0, Math.min(levels.get(i), 10));
                CompoundNBT tag = new CompoundNBT();
                tag.putString("id", effects.get(i));
                tag.putInt("lvl", amplifier);
                list.add(tag);
            }
            stack.getOrCreateTag().put("LoliPotion", list);
            player.inventory.setChanged();
            player.displayClientMessage(
                    new TranslationTextComponent("message.lolipickaxe.potions_updated"), true);
        });
    }
}
