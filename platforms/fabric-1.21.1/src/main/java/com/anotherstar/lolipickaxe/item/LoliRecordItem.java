package com.anotherstar.lolipickaxe.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;

/**
 * 唱片物品。1.21 移除了 RecordItem，改由 DataComponents.JUKEBOX_PLAYABLE 承载：
 * 具体曲目在 {@code registry/ModItems} 注册时通过 {@code JukeboxPlayable} 组件指定，
 * 曲目数据见 {@code data/lolipickaxe/jukebox_song/loli_record.json}，播放语义与 1.20.1 一致。
 */
public class LoliRecordItem extends Item {
    public LoliRecordItem(int analogOutput, SoundEvent sound, Item.Properties props, int lengthInTicks) {
        super(props);
    }
}
