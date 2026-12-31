package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 氪金萝莉：普通萝莉的完全升级版（神器）。名称与描述使用实时流动的彩虹渐变。 */
public class LoliPickaxeItem extends SmallLoliPickaxeItem {

    /** 颜色按 80ms 一档缓存，避免每帧为每个字符重建 Component 造成卡顿。 */
    private static final long COLOR_BUCKET_MS = 80L;
    private static final int CACHE_LIMIT = 256;

    private record Cached(long bucket, Component component) {}

    private static final Map<String, Cached> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(CACHE_LIMIT + 1, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
                    return size() > CACHE_LIMIT;
                }
            });

    public LoliPickaxeItem(Item.Properties props) {
        super(props);
    }

    /** 按时间流动的彩虹：同一时间档内复用已经拼好的 Component。 */
    private static Component rainbow(String text, long time) {
        if (text == null || text.isEmpty()) text = "氪金萝莉";
        long bucket = time / COLOR_BUCKET_MS;
        Cached cached = CACHE.get(text);
        if (cached != null && cached.bucket == bucket) return cached.component;

        MutableComponent out = Component.empty();
        int len = Math.max(1, text.length());
        float offset = (time % 4000L) / 4000.0F;
        for (int i = 0; i < text.length(); i++) {
            float hue = (offset + (float) i / len) % 1.0F;
            int rgb = Mth.hsvToRgb(hue, 0.85F, 1.0F) & 0xFFFFFF;
            out.append(Component.literal(String.valueOf(text.charAt(i)))
                    .withStyle(style -> style.withColor(rgb)));
        }
        CACHE.put(text, new Cached(bucket, out));
        return out;
    }

    private static Component rainbow(Component component, long time) {
        return rainbow(component.getString(), time);
    }

    @Override
    public Component getName(ItemStack stack) {
        String text = ChatFormatting.stripFormatting(
                Component.translatable("item.lolipickaxe.loli_pickaxe").getString());
        return rainbow(text, System.currentTimeMillis());
    }

    /**
     * ItemStack#getHoverName 会缓存名称；每 tick 更新缓存，名称才会真正流动。
     */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        // 名称由下面重写的 getName(ItemStack) 提供，不写名称 NBT；
        // 但创造栏/命令得到的氪金萝莉首次进入背包时要绑定制作者，丢出后才能被召回。
        if (!level.isClientSide && entity instanceof net.minecraft.world.entity.player.Player player) {
            com.anotherstar.lolipickaxe.core.Factorial.claim(stack, player);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        long now = System.currentTimeMillis();
        List<Component> raw = new ArrayList<>();
        // 氪金萝莉不显示普通萝莉的升级行，只显示自身功能提示。
        raw.add(Component.literal("已在GitHub上开源"));

        int range = 1 + 2 * com.anotherstar.lolipickaxe.event.MiningEvents.rangeOf(stack);
        raw.add(Component.translatable("loliPickaxe.curRange", range, range, range));

        feature(raw, LoliConfig.loliPickaxeMandatoryDrop, "loliPickaxe.mandatoryDrop");
        feature(raw, LoliConfig.loliPickaxeAutoAccept, "loliPickaxe.autoAccept");
        feature(raw, LoliConfig.counterAttack, "loliPickaxe.thorns");
        feature(raw, LoliConfig.attackAllEntities, "loliPickaxe.validToAllEntity");
        if (LoliConfig.killRange > 0) {
            int k = LoliConfig.killRange * 2 + 1;
            raw.add(Component.translatable("loliPickaxe.killRange", k, k, k));
        }
        feature(raw, LoliConfig.blueScreenAttack, "loliPickaxe.blueScreenAttack");
        feature(raw, LoliConfig.exitAttack, "loliPickaxe.exitAttack");
        feature(raw, LoliConfig.failRespondAttack, "loliPickaxe.failRespondAttack");
        feature(raw, LoliConfig.kickPlayer, "loliPickaxe.kickPlayer");
        feature(raw, LoliConfig.loliPickaxeDropItems, "loliPickaxe.dropItems");
        feature(raw, LoliConfig.loliPickaxeInfiniteBattery, "loliPickaxe.infiniteBattery");

        for (Component line : raw) tooltip.add(rainbow(line, now));
    }

    private static void feature(List<Component> tooltip, boolean on, String key) {
        if (on) tooltip.add(Component.translatable(key));
    }
}
