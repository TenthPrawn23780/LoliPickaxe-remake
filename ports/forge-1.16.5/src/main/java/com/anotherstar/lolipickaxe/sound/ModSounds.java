package com.anotherstar.lolipickaxe.sound;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 音效注册表。sounds.json 顶层键 == 这里的注册名。
 *
 * <p>1.16.5 的 {@link SoundEvent} 只有公开构造器 {@code new SoundEvent(ResourceLocation)}，
 * 没有 1.20 的 {@code createVariableRangeEvent}。</p>
 */
public class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, LoliPickaxe.MODID);

    public static final RegistryObject<SoundEvent> LOLISUCCESS = reg("lolisuccess");
    public static final RegistryObject<SoundEvent> LOLICRAFT = reg("lolicraft");
    public static final RegistryObject<SoundEvent> LOLIWUQI = reg("loliwuqi");
    public static final RegistryObject<SoundEvent> UNLOCK = reg("unlock");
    public static final RegistryObject<SoundEvent> LOLI_AMBIENT = reg("loli_ambient");
    public static final RegistryObject<SoundEvent> LOLI_DEATH = reg("loli_death");
    public static final RegistryObject<SoundEvent> LOLI_HURT = reg("loli_hurt");
    public static final RegistryObject<SoundEvent> LOLI_STEP = reg("loli_step");
    public static final RegistryObject<SoundEvent> LOLI_HURT_1 = reg("loli_hurt_1");
    public static final RegistryObject<SoundEvent> LOLI_HURT_2 = reg("loli_hurt_2");
    public static final RegistryObject<SoundEvent> LOLI_HURT_3 = reg("loli_hurt_3");
    public static final RegistryObject<SoundEvent> LOLI_RECORD = reg("loli_record");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> new SoundEvent(new ResourceLocation(LoliPickaxe.MODID, name)));
    }

    private ModSounds() {}
}
