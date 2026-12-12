package com.anotherstar.lolipickaxe.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;

/**
 * 唱片物品。1.21 移除了 RecordItem，改为 Item + DataComponents.JUKEBOX_PLAYABLE；
 * 此处降级为普通 Item（唱片播放功能在 1.21.1 暂不可用），不影响任何攻击/防御功能。
 */
public class LoliRecordItem extends Item {
    public LoliRecordItem(int analogOutput, SoundEvent sound, Item.Properties props, int lengthInTicks) {
        super(props);
    }
}
