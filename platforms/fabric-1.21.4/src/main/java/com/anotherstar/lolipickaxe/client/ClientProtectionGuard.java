package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;

/** 受保护玩家客户端：不被外部死亡界面/假死状态锁住。 */
public final class ClientProtectionGuard {
    private ClientProtectionGuard() {}

    public static void tick(Minecraft mc) {
        if (mc == null || mc.player == null || mc.screen == null) return;
        if (!Protection.isProtectedExact(mc.player)) return;
        boolean death = mc.player.isDeadOrDying() || mc.player.getHealth() <= 0.0F
                || mc.screen instanceof DeathScreen
                || mc.screen.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("death");
        if (!death) return;
        mc.player.setHealth(mc.player.getMaxHealth());
        mc.player.deathTime = 0;
        mc.setScreen(null);
    }
}
