package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import java.util.UUID;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.util.text.TranslationTextComponent;

public final class SetSmallLoliConfigPacket {
    private String key = "";
    private String value = "";
    public SetSmallLoliConfigPacket() {}
    public SetSmallLoliConfigPacket(String key, String value) { this.key = key; this.value = value; }
    public SetSmallLoliConfigPacket(PacketBuffer buf) { this.key = buf.readString(32); this.value = buf.readString(32); }
    public void encode(PacketBuffer buf) { buf.writeString(key, 32); buf.writeString(value, 32); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (stack.isEmpty()) return;
            // 氪金萝莉只允许修改自己的单件挖掘范围；其余单件配置仍只属于普通萝莉。
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                    && !"diggingRange".equals(key)) return;
            // 「非制作者使用」开关只有制作者能改。
            if ("creatorOnly".equals(key)) {
                java.util.UUID creator = com.anotherstar.lolipickaxe.core.Factorial.creator(stack);
                if (creator != null && !creator.equals(player.getUniqueID())) {
                    player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.not_creator_config"), true);
                    return;
                }
            }
            if (com.anotherstar.lolipickaxe.config.LegacyLoliSettings.set(stack, key, value)) {
                player.inventory.markDirty();
            }
        });
    }
}
