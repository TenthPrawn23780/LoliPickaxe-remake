package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 实体防护：萝莉实体不被意外清除。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class LoliEntityDefenseEvents {

    private LoliEntityDefenseEvents() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LoliEntity loli = event.getEntityLiving() instanceof LoliEntity ? (LoliEntity) event.getEntityLiving() : null;
        if (loli != null && loli.isBugged()) {
            LoliEntity.removeInternally(loli);
        }
    }
}
