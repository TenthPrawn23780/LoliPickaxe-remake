package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** 萝莉卡册内容（对应 1.12.2 原版 assets/lolipickaxe/lolicards）。 */
public final class LoliCards {

    public record Card(String id, String display, String group) {}

    public static final List<Card> ALL = List.of(
            new Card("altar_layout", "召唤祭坛摆放方式", null),
            new Card("mo_daughter_1", "小莫女儿 1", "小莫女儿"),
            new Card("mo_daughter_2", "小莫女儿 2", "小莫女儿"),
            new Card("mo_daughter_3", "小莫女儿 3", "小莫女儿"),
            new Card("mo_daughter_4", "小莫女儿 4", "小莫女儿"),
            new Card("mo_daughter_5", "小莫女儿 5", "小莫女儿"),
            new Card("mo_daughter_6", "小莫女儿 6", "小莫女儿"),
            new Card("mo_daughter_7", "小莫女儿 7", "小莫女儿"),
            new Card("mo_daughter_8", "小莫女儿 8", "小莫女儿"),
            new Card("gk_head_portrait", "gk_head_portrait", null)
    );

    /** 体积较大的卡图不打包，运行时从 GitHub 仓库下载。 */
    public static final java.util.Set<String> REMOTE = java.util.Collections.unmodifiableSet(new java.util.HashSet<>(java.util.Arrays.asList(
            "altar_layout",
            "mo_daughter_1", "mo_daughter_2", "mo_daughter_3", "mo_daughter_4",
            "mo_daughter_5", "mo_daughter_6", "mo_daughter_7", "mo_daughter_8",
            "gk_head_portrait"
    )));

    public static boolean isRemote(String id) {
        if (!REMOTE.contains(id)) return false;
        // 某些版本已把卡图打进 jar：优先使用本地资源，避免远端下载导致显示错误/加载中。
        return LoliCards.class.getResource("/assets/lolipickaxe/textures/lolicards/" + id + ".png") == null;
    }

    private LoliCards() {}

    /** 单张卡（原版：名字不含两个单引号的图片）。 */
    public static List<Card> cards() {
        List<Card> out = new ArrayList<>();
        for (Card card : ALL) if (card.group() == null) out.add(card);
        return out;
    }

    public static List<String> groups() {
        List<String> out = new ArrayList<>();
        for (Card card : ALL) if (card.group() != null && !out.contains(card.group())) out.add(card.group());
        return out;
    }

    public static List<Card> groupCards(String group) {
        List<Card> out = new ArrayList<>();
        for (Card card : ALL) if (group.equals(card.group())) out.add(card);
        return out;
    }

    public static Card byId(String id) {
        for (Card card : ALL) if (card.id().equals(id)) return card;
        return ALL.get(0);
    }

    public static ResourceLocation texture(String id) {
        return ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, "textures/lolicards/" + id + ".png");
    }
}
