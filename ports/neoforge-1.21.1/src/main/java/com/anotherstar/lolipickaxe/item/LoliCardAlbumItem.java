package com.anotherstar.lolipickaxe.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;

import java.util.List;

/** 萝莉卡册：右键打开整组卡图浏览。 */
public class LoliCardAlbumItem extends Item {

    public LoliCardAlbumItem(Properties properties) {
        super(properties);
    }

    public static String group(ItemStack stack) {
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag != null && !tag.getString("PictureGroup").isEmpty()) return tag.getString("PictureGroup");
        List<String> groups = LoliCards.groups();
        return groups.isEmpty() ? "" : groups.get(0);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            // NeoForge 没有 DistExecutor：先按物理端判定，再调用客户端界面类，
            // 专用服务器永远不会解析到客户端代码。
            if (net.neoforged.fml.loading.FMLEnvironment.dist
                    == net.neoforged.api.distmarker.Dist.CLIENT) {
                com.anotherstar.lolipickaxe.client.LoliCardScreens.openAlbum(stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String group = group(stack);
        if (!group.isEmpty()) tooltip.add(Component.literal(group));
    }
}
