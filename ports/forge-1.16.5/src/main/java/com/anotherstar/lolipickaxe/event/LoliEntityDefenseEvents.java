package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

/**
 * 实体防护：被标记为 bug 的萝莉实体在死亡时直接移除，避免残留在世界里。
 *
 * <p>1.16.5 的 LoliEntity stub 还没有 {@code isBugged()}，这里先按同名方法反射读取；
 * 方法不存在时回落到持久化 NBT 的 {@code LoliBugged} 标记。1.16.5 只有
 * {@code Entity#remove()}，没有 1.20 的 {@code discard()}。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class LoliEntityDefenseEvents {

    private static final String BUGGED_TAG = "LoliBugged";

    private LoliEntityDefenseEvents() {
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntityLiving() instanceof LoliEntity)) return;
        LoliEntity loli = (LoliEntity) event.getEntityLiving();
        if (isBugged(loli)) {
            loli.remove();
        }
    }

    private static boolean isBugged(LoliEntity loli) {
        try {
            Method method = loli.getClass().getMethod("isBugged");
            Object value = method.invoke(loli);
            if (value instanceof Boolean) return ((Boolean) value).booleanValue();
        } catch (Throwable ignored) {
            // 方法尚未实现时使用 NBT 标记。
        }
        try {
            return loli.getPersistentData().getBoolean(BUGGED_TAG);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
