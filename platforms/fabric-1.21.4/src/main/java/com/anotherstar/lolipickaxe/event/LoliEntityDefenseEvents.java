package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.bridge.LivingDeathEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;

/** 实体防护：萝莉实体不被意外清除。 */
public final class LoliEntityDefenseEvents {

    private LoliEntityDefenseEvents() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof LoliEntity loli && loli.isBugged()) {
            LoliEntity.removeInternally(loli);
        }
    }
}
