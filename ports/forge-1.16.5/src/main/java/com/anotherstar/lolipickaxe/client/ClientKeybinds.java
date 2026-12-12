package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;

/** 按键与原版一致：N 配置、M 附魔、P 药水、K 空间折叠、B 储藏室、U 黑名单。 */
public final class ClientKeybinds {

    public static final String CATEGORY = "key.categories.lolipickaxe";

    public static final KeyBinding OPEN_CONFIG = new KeyBinding("key.lolipickaxe.loli_config",
            GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyBinding OPEN_ENCHANT = new KeyBinding("key.lolipickaxe.loli_enchantment",
            GLFW.GLFW_KEY_M, CATEGORY);
    public static final KeyBinding OPEN_POTION = new KeyBinding("key.lolipickaxe.loli_potion",
            GLFW.GLFW_KEY_P, CATEGORY);
    public static final KeyBinding SPACE_FOLD = new KeyBinding("key.lolipickaxe.loli_space_folding",
            GLFW.GLFW_KEY_K, CATEGORY);
    public static final KeyBinding OPEN_MENU = new KeyBinding("key.lolipickaxe.loli_container",
            GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyBinding OPEN_BLACKLIST = new KeyBinding("key.lolipickaxe.loli_container_blacklist",
            GLFW.GLFW_KEY_U, CATEGORY);

    private ClientKeybinds() {}

    /** 在线卡配置页（由 OnlineCardItem 在客户端调用）。 */
    public static void openOnlineCardConfig(ItemStack stack) {
        Minecraft.getInstance().displayGuiScreen(new LegacyCardOnlineConfigScreen(stack));
    }

    /**
     * 1.16.5 没有 {@code RegisterKeyMappingsEvent}（1.17+），按键在客户端初始化时
     * 用 {@code ClientRegistry.registerKeyBinding} 逐个登记。
     */
    public static void register() {
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(OPEN_CONFIG);
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(OPEN_ENCHANT);
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(OPEN_POTION);
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(SPACE_FOLD);
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(OPEN_MENU);
        net.minecraftforge.fml.client.registry.ClientRegistry.registerKeyBinding(OPEN_BLACKLIST);
    }

    /**
     * 客户端每 tick 处理按键。
     *
     * <p>这里**不用** {@code @Mod.EventBusSubscriber}：嵌套类依赖注解扫描，
     * 一旦没被扫到，所有快捷键会全部静默失效（表现为「打不开任何界面」）。
     * 由 {@code ClientEvents} 显式注册到 {@code MinecraftForge.EVENT_BUS}。</p>
     */
    public static final class Handler {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            // 无论当前是否能打开界面，都先消费按键，避免点击被缓存到之后手持萝莉时才触发。
            boolean menu = OPEN_MENU.isPressed();
            boolean blacklist = OPEN_BLACKLIST.isPressed();
            boolean config = OPEN_CONFIG.isPressed();
            boolean enchant = OPEN_ENCHANT.isPressed();
            boolean potion = OPEN_POTION.isPressed();
            boolean fold = SPACE_FOLD.isPressed();

            if (mc.player == null || mc.currentScreen != null) return;
            if (menu || blacklist || config || enchant || potion || fold) {
                // 诊断用：按键确实被处理了（配合日志可判断是「处理器没跑」还是「后续逻辑被拦」）。
                LoliPickaxe.LOGGER.info("[LoliPickaxe] 按键: menu={} blacklist={} config={} enchant={} potion={} fold={}",
                        menu, blacklist, config, enchant, potion, fold);
            }
            // 只按需判定，避免每 tick 无条件扫背包。
            if (menu) {
                // 潜行 → 专属储物室；否则手持萝莉开手持的，空手由服务端优先开饰品栏里的萝莉。
                if (mc.player.isSneaking()) ModNetwork.sendOpenUltimateStorage();
                else if (canOpenStorage(mc)) ModNetwork.sendOpenMenu();
                else ModNetwork.sendOpenUltimateStorage();
            }
            // 黑名单：氪金萝莉和普通萝莉的储物室都支持。
            if (blacklist && holdsAnyLoli(mc)) ModNetwork.sendOpenBlacklist();
            // 跨世界传送：只要身上（背包/副手）带氪金萝莉就能打开，不要求手持。
            if (fold && hasRealLoli(mc)) mc.displayGuiScreen(new LegacySpaceFoldingScreen());
            if (!holdsAnyLoli(mc)) return;
            boolean realLoli = holdsRealLoli(mc);
            if (config) {
                if (realLoli) {
                    mc.displayGuiScreen(new LegacyLoliConfigScreen());
                } else {
                    mc.displayGuiScreen(new LegacySmallLoliConfigScreen());
                }
            }
            // 附魔 / 药水只属于手持的氪金萝莉，普通萝莉不能使用。
            if (!realLoli) return;
            if (enchant) mc.displayGuiScreen(new LegacyEnchantmentScreen());
            if (potion) mc.displayGuiScreen(new LegacyPotionScreen());
        }
        /** 普通萝莉需加载储存室升级（下界之星）才能打开；氪金萝莉始终可以。 */
        private static boolean canOpenStorage(Minecraft mc) {
            if (mc.player == null) return false;
            net.minecraft.item.ItemStack held = mc.player.getHeldItemMainhand();
            if (held.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
            // 副手也算「手持」：服务端 handPickaxe 同样认主手/副手，两边保持一致。
            net.minecraft.item.ItemStack off = mc.player.getHeldItemOffhand();
            if (off.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
            if (!(held.getItem() instanceof SmallLoliPickaxeItem)
                    && !(off.getItem() instanceof SmallLoliPickaxeItem)) return false;
            if (!(held.getItem() instanceof SmallLoliPickaxeItem)) held = off;
            return com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                    held, com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR) > 0;
        }
        private static boolean holdsAnyLoli(Minecraft mc) {
            return mc.player != null && mc.player.getHeldItemMainhand().getItem() instanceof SmallLoliPickaxeItem;
        }
        private static boolean holdsRealLoli(Minecraft mc) {
            return mc.player != null
                    && mc.player.getHeldItemMainhand().getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
        }
        private static boolean hasRealLoli(Minecraft mc) {
            if (mc.player == null) return false;
            if (mc.player.getHeldItemOffhand().getItem()
                    instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
            for (int i = 0; i < mc.player.inventory.getSizeInventory(); i++) {
                if (mc.player.inventory.getStackInSlot(i).getItem()
                        instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
            }
            return false;
        }
        private Handler() {}
    }
}
