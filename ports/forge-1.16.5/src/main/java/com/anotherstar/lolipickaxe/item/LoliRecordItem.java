package com.anotherstar.lolipickaxe.item;

import net.minecraft.util.SoundEvent;
import net.minecraft.item.Item;
import net.minecraft.item.MusicDiscItem;

/** 1.20.1 的 RecordItem 构造器是 protected，用子类公开调用，唱片才能放进唱片机播放。 */
public class LoliRecordItem extends MusicDiscItem {
    public LoliRecordItem(int analogOutput, SoundEvent sound, Item.Properties props, int lengthInTicks) {
        super(analogOutput, sound, props, lengthInTicks);
    }
}
