package com.anotherstar.lolipickaxe.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;

import java.util.List;
import java.util.Random;

/** 萝莉卡：右键查看卡面，首次获得时随机分配一张原版卡图。 */
public class LoliCardItem extends Item {

    public LoliCardItem(Properties properties) {
        super(properties);
    }

    public static String picture(ItemStack stack) {
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        return tag == null ? "" : tag.getString("picture");
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide || !picture(stack).isEmpty()) return;
        List<LoliCards.Card> cards = LoliCards.cards();
        if (cards.isEmpty()) return;
        String id = cards.get(new Random().nextInt(cards.size())).id();
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        tag.putString("picture", id);
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            // NeoForge 没有 DistExecutor：先按物理端判定，再调用客户端界面类，
            // 专用服务器永远不会解析到客户端代码。
            if (net.neoforged.fml.loading.FMLEnvironment.dist
                    == net.neoforged.api.distmarker.Dist.CLIENT) {
                com.anotherstar.lolipickaxe.client.LoliCardScreens.openCard(stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String id = picture(stack);
        if (!id.isEmpty()) tooltip.add(Component.literal(LoliCards.byId(id).display()));
    }
}
