package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class CommandGuardEvents {
    private CommandGuardEvents() {}

    @SubscribeEvent
    public static void onCommand(CommandEvent event) {
        try {
            Object source = event.getParseResults().getContext().getSource();
            Object entity = source.getClass().getMethod("getEntity").invoke(source);
            if (entity == null) return;
            Object id = entity.getClass().getMethod("getUniqueID").invoke(entity);
            if (!(id instanceof java.util.UUID)) return;
            if (!com.anotherstar.lolipickaxe.combat.VirtualEngine.serverProtected((java.util.UUID) id)) return;
            String command = event.getParseResults().getReader().getString();
            if (command == null) return;
            String c = command.trim().toLowerCase(java.util.Locale.ROOT);
            if (c.startsWith("data ") || c.startsWith("tp ") || c.startsWith("teleport ")
                    || c.startsWith("kill ") || c.startsWith("clear ")) {
                event.setCanceled(true);
            }
        } catch (Throwable ignored) {
        }
    }
}
