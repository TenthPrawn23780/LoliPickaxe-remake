package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** 氪金萝莉：普通萝莉的完全升级版（神器）。名称与描述使用实时流动的彩虹渐变。 */
public class LoliPickaxeItem extends SmallLoliPickaxeItem {

    /** 颜色按 80ms 一档缓存，避免每帧为每个字符重建 ITextComponent 造成卡顿。 */
    private static final long COLOR_BUCKET_MS = 80L;
    private static final int CACHE_LIMIT = 256;private static final class Cached {
    private final long bucket;
    private final ITextComponent component;

    public Cached(long bucket, ITextComponent component) {
        this.bucket = bucket;
        this.component = component;
    }

    public long bucket() { return bucket; }
    public ITextComponent component() { return component; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Cached)) return false;
            Cached other = (Cached) o;
            return java.util.Objects.equals(this.bucket, other.bucket) && java.util.Objects.equals(this.component, other.component);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.bucket) ^ java.util.Objects.hashCode(this.component);
        }

        @Override
        public String toString() {
            return "Cached(" + "bucket=" + this.bucket + ", " + "component=" + this.component + ")";
        }
    }

    private static final Map<String, Cached> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<String, Cached>(CACHE_LIMIT + 1, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
                    return size() > CACHE_LIMIT;
                }
            });

    public LoliPickaxeItem(Item.Properties props) {
        super(props);
    }

    /** 按时间流动的彩虹：同一时间档内复用已经拼好的 ITextComponent。 */
    private static ITextComponent rainbow(String text, long time) {
        if (text == null || text.isEmpty()) text = "氪金萝莉";
        long bucket = time / COLOR_BUCKET_MS;
        Cached cached = CACHE.get(text);
        if (cached != null && cached.bucket == bucket) return cached.component;

        IFormattableTextComponent out = new StringTextComponent("");
        int len = Math.max(1, text.length());
        float offset = (time % 4000L) / 4000.0F;
        for (int i = 0; i < text.length(); i++) {
            float hue = (offset + (float) i / len) % 1.0F;
            int rgb = MathHelper.hsvToRGB(hue, 0.85F, 1.0F) & 0xFFFFFF;
            out.appendSibling(new StringTextComponent(String.valueOf(text.charAt(i)))
                    .mergeStyle(net.minecraft.util.text.Style.EMPTY.setColor(net.minecraft.util.text.Color.fromInt(rgb))));
        }
        CACHE.put(text, new Cached(bucket, out));
        return out;
    }

    private static ITextComponent rainbow(ITextComponent component, long time) {
        return rainbow(component.getString(), time);
    }

    @Override
    public ITextComponent getDisplayName(ItemStack stack) {
        String text = TextFormatting.getTextWithoutFormattingCodes(
                new TranslationTextComponent("item.lolipickaxe.loli_pickaxe").getString());
        return rainbow(text, System.currentTimeMillis());
    }

    /**
     * ItemStack#getHoverName 会缓存名称；每 tick 更新缓存，名称才会真正流动。
     */
    @Override
    public void inventoryTick(ItemStack stack, World level, Entity entity, int slot, boolean selected) {
        if (level.isRemote) {
            stack.setDisplayName(getDisplayName(stack));
        }
    }

    @Override
    public void addInformation(ItemStack stack, World level, List<ITextComponent> tooltip, ITooltipFlag flag) {
        long now = System.currentTimeMillis();
        List<ITextComponent> raw = new ArrayList<>();
        // 氪金萝莉不显示普通萝莉的升级行，只显示自身功能提示。
        raw.add(new StringTextComponent("已在GitHub上开源"));

        int range = 1 + 2 * com.anotherstar.lolipickaxe.event.MiningEvents.rangeOf(stack);
        raw.add(new TranslationTextComponent("loliPickaxe.curRange", range, range, range));

        feature(raw, LoliConfig.loliPickaxeMandatoryDrop, "loliPickaxe.mandatoryDrop");
        feature(raw, LoliConfig.loliPickaxeAutoAccept, "loliPickaxe.autoAccept");
        if (LoliConfig.killRange > 0) {
            int k = LoliConfig.killRange * 2 + 1;
            raw.add(new TranslationTextComponent("loliPickaxe.killRange", k, k, k));
        }
        feature(raw, LoliConfig.blueScreenAttack, "loliPickaxe.blueScreenAttack");
        feature(raw, LoliConfig.exitAttack, "loliPickaxe.exitAttack");
        feature(raw, LoliConfig.failRespondAttack, "loliPickaxe.failRespondAttack");
        feature(raw, LoliConfig.kickPlayer, "loliPickaxe.kickPlayer");
        feature(raw, LoliConfig.loliPickaxeDropItems, "loliPickaxe.dropItems");
        feature(raw, LoliConfig.loliPickaxeInfiniteBattery, "loliPickaxe.infiniteBattery");

        for (ITextComponent line : raw) tooltip.add(rainbow(line, now));
    }

    private static void feature(List<ITextComponent> tooltip, boolean on, String key) {
        if (on) tooltip.add(new TranslationTextComponent(key));
    }
}
