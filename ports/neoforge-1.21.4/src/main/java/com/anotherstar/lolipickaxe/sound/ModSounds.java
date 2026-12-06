package com.anotherstar.lolipickaxe.sound;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.registry.Reg;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** 音效注册表。sounds.json 顶层键 == 这里的注册名。 */
public class ModSounds {

    public static final Reg<SoundEvent> LOLISUCCESS = reg("lolisuccess");
    public static final Reg<SoundEvent> LOLICRAFT = reg("lolicraft");
    public static final Reg<SoundEvent> LOLIWUQI = reg("loliwuqi");
    public static final Reg<SoundEvent> UNLOCK = reg("unlock");
    public static final Reg<SoundEvent> LOLI_AMBIENT = reg("loli_ambient");
    public static final Reg<SoundEvent> LOLI_DEATH = reg("loli_death");
    public static final Reg<SoundEvent> LOLI_HURT = reg("loli_hurt");
    public static final Reg<SoundEvent> LOLI_STEP = reg("loli_step");
    public static final Reg<SoundEvent> LOLI_HURT_1 = reg("loli_hurt_1");
    public static final Reg<SoundEvent> LOLI_HURT_2 = reg("loli_hurt_2");
    public static final Reg<SoundEvent> LOLI_HURT_3 = reg("loli_hurt_3");
    public static final Reg<SoundEvent> LOLI_RECORD = reg("loli_record");

    private static Reg<SoundEvent> reg(String name) {
        SoundEvent event = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, name));
        return Reg.of(BuiltInRegistries.SOUND_EVENT, name, event);
    }

    public static void bootstrap() {}

    private ModSounds() {}
}
