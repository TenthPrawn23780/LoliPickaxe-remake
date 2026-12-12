package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 氪金萝莉持有者：客户端禁止死亡界面和死亡动画。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientGuardEvents {

    private ClientGuardEvents() {}

    public static boolean isHolder(PlayerEntity player) {
        if (player == null) return false;
        if (player.getHeldItemMainhand().getItem() instanceof LoliPickaxeItem) return true;
        if (player.getHeldItemOffhand().getItem() instanceof LoliPickaxeItem) return true;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            if (player.inventory.getItem(i).getItem() instanceof LoliPickaxeItem) return true;
        }
        for (ItemStack stack : CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof DeathScreen
                && isHolder(Minecraft.getInstance().player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) event.getEntity();
        if (!isHolder(player)) return;
        // 死亡动画由 deathTime 驱动；持有者在客户端也不进入倒地姿态。
        player.deathTime = 0;
    }
}
