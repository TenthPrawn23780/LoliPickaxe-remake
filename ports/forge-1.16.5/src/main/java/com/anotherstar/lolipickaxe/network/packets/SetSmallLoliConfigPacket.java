package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TranslationTextComponent;

import java.util.UUID;

/** 修改单把普通萝莉的独立配置（含专属性开关）。 */
public final class SetSmallLoliConfigPacket {

    private String key = "";
    private String value = "";

    public SetSmallLoliConfigPacket() {}

    public SetSmallLoliConfigPacket(String key, String value) {
        this.key = key == null ? "" : key;
        this.value = value == null ? "" : value;
    }

    public SetSmallLoliConfigPacket(PacketBuffer buf) {
        this.key = buf.readUtf(32);
        this.value = buf.readUtf(32);
    }

    public void encode(PacketBuffer buf) {
        buf.writeUtf(key, 32);
        buf.writeUtf(value, 32);
    }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
            if (stack.getItem() instanceof LoliPickaxeItem) return;
            // 「非制作者使用」开关只有制作者能改。
            if ("creatorOnly".equals(key)) {
                UUID creator = Factorial.creator(stack);
                if (creator != null && !creator.equals(player.getUUID())) {
                    player.displayClientMessage(
                            new TranslationTextComponent("message.lolipickaxe.not_creator_config"), true);
                    return;
                }
            }
            if (PacketHelper.setLegacySetting(stack, key, value)) {
                player.inventory.setChanged();
            }
        });
    }
}
