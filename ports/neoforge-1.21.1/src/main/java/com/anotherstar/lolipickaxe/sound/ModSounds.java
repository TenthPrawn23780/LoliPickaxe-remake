package com.anotherstar.lolipickaxe.sound;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 音效注册表。sounds.json 顶层键 == 这里的注册名。 */
public class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, LoliPickaxe.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> LOLISUCCESS = reg("lolisuccess");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLICRAFT = reg("lolicraft");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLIWUQI = reg("loliwuqi");
    public static final DeferredHolder<SoundEvent, SoundEvent> UNLOCK = reg("unlock");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_AMBIENT = reg("loli_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_DEATH = reg("loli_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_HURT = reg("loli_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_STEP = reg("loli_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_HURT_1 = reg("loli_hurt_1");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_HURT_2 = reg("loli_hurt_2");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_HURT_3 = reg("loli_hurt_3");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOLI_RECORD = reg("loli_record");

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, name)));
    }

    private ModSounds() {}
}
