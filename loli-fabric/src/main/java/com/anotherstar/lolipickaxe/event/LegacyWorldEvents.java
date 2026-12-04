package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.server.level.ServerLevel;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;

/** 世界 tick。 */
public final class LegacyWorldEvents {

    private LegacyWorldEvents() {}

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel level)) return;
        if (level.getGameTime() % 20 == 0) {
            com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.FuseEvents.tick(level);
        }
    }
}
