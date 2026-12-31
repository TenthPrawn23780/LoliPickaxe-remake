package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 实体防护：萝莉实体不被意外清除。 */
@EventBusSubscriber(modid = Constants.MODID)
public final class LoliEntityDefenseEvents {

    private LoliEntityDefenseEvents() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof LoliEntity loli && loli.isBugged()) {
            LoliEntity.removeInternally(loli);
        }
    }
}
