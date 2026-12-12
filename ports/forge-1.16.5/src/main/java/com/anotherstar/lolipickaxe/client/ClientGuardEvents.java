package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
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
        for (ItemStack stack : HeldLoliEvents.findPickaxes(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }

    /**
     * 1.16.5 没有 {@code ScreenEvent.Opening}（1.20 的名字），对应的是
     * {@link net.minecraftforge.client.event.GuiOpenEvent}。必须在界面**打开之前**
     * 把它替换成 null；之前用 InitGuiEvent.Post + displayGuiScreen(null) 是
     * 「先显示再关」，玩家会看到死亡界面闪一下（表现为储物室等界面被关）。
     */
    @SubscribeEvent
    public static void onScreenOpening(net.minecraftforge.client.event.GuiOpenEvent event) {
        if (event.getGui() instanceof DeathScreen
                && isHolder(net.minecraft.client.Minecraft.getInstance().player)) {
            event.setGui(null);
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
