package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;

/** 按键与原版一致：N 配置、M 附魔、P 药水、K 空间折叠、B 储藏室、U 黑名单。 */
public final class ClientKeybinds {

    public static final String CATEGORY = "key.categories.lolipickaxe";

    public static final KeyMapping OPEN_CONFIG = new KeyMapping("key.lolipickaxe.loli_config",
            InputConstants.Type.KEYSYM, InputConstants.KEY_N, CATEGORY);
    public static final KeyMapping OPEN_ENCHANT = new KeyMapping("key.lolipickaxe.loli_enchantment",
            InputConstants.Type.KEYSYM, InputConstants.KEY_M, CATEGORY);
    public static final KeyMapping OPEN_POTION = new KeyMapping("key.lolipickaxe.loli_potion",
            InputConstants.Type.KEYSYM, InputConstants.KEY_P, CATEGORY);
    public static final KeyMapping SPACE_FOLD = new KeyMapping("key.lolipickaxe.loli_space_folding",
            InputConstants.Type.KEYSYM, InputConstants.KEY_K, CATEGORY);
    public static final KeyMapping OPEN_MENU = new KeyMapping("key.lolipickaxe.loli_container",
            InputConstants.Type.KEYSYM, InputConstants.KEY_B, CATEGORY);
    public static final KeyMapping OPEN_BLACKLIST = new KeyMapping("key.lolipickaxe.loli_container_blacklist",
            InputConstants.Type.KEYSYM, InputConstants.KEY_U, CATEGORY);

    private ClientKeybinds() {}

    /** 在线卡配置页（由 OnlineCardItem 在客户端调用）。 */
    public static void openOnlineCardConfig(ItemStack stack) {
        Minecraft.getInstance().setScreen(new LegacyCardOnlineConfigScreen(stack));
    }

    @Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        @SubscribeEvent
        public static void onRegister(RegisterKeyMappingsEvent event) {
            event.register(OPEN_CONFIG);
            event.register(OPEN_ENCHANT);
            event.register(OPEN_POTION);
            event.register(SPACE_FOLD);
            event.register(OPEN_MENU);
            event.register(OPEN_BLACKLIST);
        }
        private Register() {}
    }

    @Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT)
    public static final class Handler {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            // 无论当前是否能打开界面，都先消费按键，避免点击被缓存到之后手持萝莉时才触发。
            boolean menu = OPEN_MENU.consumeClick();
            boolean blacklist = OPEN_BLACKLIST.consumeClick();
            boolean config = OPEN_CONFIG.consumeClick();
            boolean enchant = OPEN_ENCHANT.consumeClick();
            boolean potion = OPEN_POTION.consumeClick();
            boolean fold = SPACE_FOLD.consumeClick();

            if (mc.player == null || mc.screen != null) return;
            // 只按需判定，避免每 tick 无条件扫背包。
            if (menu) {
                // 潜行 → 专属储物室；否则手持萝莉开手持的，空手由服务端优先开饰品栏里的萝莉。
                if (mc.player.isShiftKeyDown()) ModNetwork.sendOpenUltimateStorage();
                else if (canOpenStorage(mc)) ModNetwork.sendOpenMenu();
                else ModNetwork.sendOpenUltimateStorage();
            }
            // 黑名单：氪金萝莉和普通萝莉的储物室都支持。
            if (blacklist && holdsAnyLoli(mc)) ModNetwork.sendOpenBlacklist();
            // 跨世界传送：只要身上（背包/副手）带氪金萝莉就能打开，不要求手持。
            if (fold && hasRealLoli(mc)) mc.setScreen(new LegacySpaceFoldingScreen());
            if (!holdsAnyLoli(mc)) return;
            boolean realLoli = holdsRealLoli(mc);
            if (config) {
                if (realLoli) {
                    mc.setScreen(new LegacyLoliConfigScreen());
                } else {
                    mc.setScreen(new LegacySmallLoliConfigScreen());
                }
            }
            // 附魔 / 药水只属于手持的氪金萝莉，普通萝莉不能使用。
            if (!realLoli) return;
            if (enchant) mc.setScreen(new LegacyEnchantmentScreen());
            if (potion) mc.setScreen(new LegacyPotionScreen());
        }
        /** 普通萝莉需加载储存室升级（下界之星）才能打开；氪金萝莉始终可以。 */
        private static boolean canOpenStorage(Minecraft mc) {
            if (mc.player == null) return false;
            // 主手或副手任意一边持着可用萝莉，就开它自己的储物室；空手交给专属储物室。
            if (usable(mc.player.getMainHandItem())) return true;
            return usable(mc.player.getOffhandItem());
        }
                /** 主手/副手这把萝莉能不能开储物室（氪金萝莉恒可，普通萝莉需要下界之星升级）。 */
        private static boolean usable(net.minecraft.world.item.ItemStack held) {
            if (held == null || held.isEmpty()) return false;
            if (held.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
            if (!(held.getItem() instanceof SmallLoliPickaxeItem)) return false;
            return com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                    held, com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR) > 0;
        }

        private static boolean holdsAnyLoli(Minecraft mc) {
            return mc.player != null && mc.player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem;
        }
        private static boolean holdsRealLoli(Minecraft mc) {
            return mc.player != null
                    && mc.player.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
        }
        private static boolean hasRealLoli(Minecraft mc) {
            if (mc.player == null) return false;
            if (mc.player.getOffhandItem().getItem()
                    instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                if (mc.player.getInventory().getItem(i).getItem()
                        instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
            }
            return false;
        }
        private Handler() {}
    }
}
