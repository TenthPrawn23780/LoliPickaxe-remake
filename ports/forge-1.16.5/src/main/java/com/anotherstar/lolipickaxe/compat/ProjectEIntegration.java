package com.anotherstar.lolipickaxe.compat;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.InterModComms;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * ProjectE（等价交换）联动。
 *
 * <p>1.20.1 的 ProjectE 已经移除了 {@code IEMCProxy#registerCustomEMC}，改为在加载阶段通过 IMC
 * 发送 {@code CustomEMCRegistration(NSSItem, long)}。NSSItem 会携带 ItemStack 的 NBT，
 * 因此可以给“同一个物品的不同档位”分别定价。</p>
 *
 * <p>定价规则：
 * <ul>
 *   <li>普通萝莉 / 氪金萝莉：故意固定为 0，避免被误卖进转化桌。</li>
 *   <li>升级材料：一档 = 合成配方成本，每升一档 ×9（对应 9 合 1 的叠合配方）。</li>
 * </ul></p>
 */
public final class ProjectEIntegration {

    private ProjectEIntegration() {}

    /**
     * 在 EMCRemapEvent 之后清理映射表。
     *
     * <p>关键点：ProjectE 的 filterEMCMap 会把值 <=0 的条目直接删掉，所以“注册 0”只能保证
     * 基物品没有 EMC；而升级配方会给“带 NBT 的萝莉”单独算出 EMC。这里把映射表里所有
     * 萝莉条目（含任意 NBT 变体）整体删除，普通萝莉无论装没装升级，EMC 都是 0。</p>
     */
    public static void init() {
        if (!com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("projecte")) return;
        try {
            @SuppressWarnings("unchecked")
            Class<? extends net.minecraftforge.eventbus.api.Event> eventClass =
                    (Class<? extends net.minecraftforge.eventbus.api.Event>) Class.forName(
                            "moze_intel.projecte.api.event.EMCRemapEvent");
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                    net.minecraftforge.eventbus.api.EventPriority.NORMAL, false, eventClass,
                    event -> purge());
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 无法监听 EMCRemapEvent", throwable);
        }
    }

    /** 删除 EMC 映射表里的全部萝莉条目，服务端登录同步后客户端也会拿到 0。 */
    public static void purge() {
        if (!com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("projecte")) return;
        try {
            Class<?> handler = Class.forName("moze_intel.projecte.emc.EMCMappingHandler");
            java.lang.reflect.Field field = handler.getDeclaredField("emc");
            field.setAccessible(true);
            Object value = field.get(null);
            if (!(value instanceof java.util.Map)) return;
            java.util.Map<?, ?> emc = (java.util.Map<?, ?>) value;

            Class<?> itemInfoClass = Class.forName("moze_intel.projecte.api.ItemInfo");
            Method getItem = itemInfoClass.getMethod("getItem");
            int before = emc.size();
            emc.entrySet().removeIf(entry -> {
                try {
                    Object info = entry.getKey();
                    if (!itemInfoClass.isInstance(info)) return false;
                    return getItem.invoke(info)
                            instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
                } catch (Throwable ignored) {
                    return false;
                }
            });
            int removed = before - emc.size();
            if (removed > 0) {
                LoliPickaxe.LOGGER.info("[LoliPickaxe] 已从 ProjectE 映射表删除 {} 条萝莉 EMC", removed);
            }
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 清理萝莉 EMC 失败", throwable);
        }
    }

    public static void register() {
        if (!com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("projecte")) return;
        try {
            Class<?> nssItemClass = Class.forName("moze_intel.projecte.api.nss.NSSItem");
            Class<?> nssClass = Class.forName("moze_intel.projecte.api.nss.NormalizedSimpleStack");
            Class<?> registrationClass = Class.forName("moze_intel.projecte.api.imc.CustomEMCRegistration");
            Method createItem = nssItemClass.getMethod("createItem", ItemStack.class);
            Constructor<?> constructor = registrationClass.getConstructor(nssClass, long.class);

            int sent = 0;
            // 萝莉镐故意 EMC=0：即使有原版合成表，也强制取消其 EMC，防止误卖。
            sent += send(createItem, constructor, new ItemStack(ModItems.SMALL_LOLI_PICKAXE.get()),
                    Math.max(0, LoliConfig.smallLoliEmc));
            sent += send(createItem, constructor, new ItemStack(ModItems.LOLI_PICKAXE.get()),
                    Math.max(0, LoliConfig.loliPickaxeEmc));

            // 升级材料：每个档位单独注册，档位越高 EMC ×9。
            for (UpgradeType type : UpgradeType.values()) {
                long value = baseEmc(type);
                for (int tier = 1; tier <= type.maxLevel; tier++) {
                    sent += send(createItem, constructor, type.stack(tier), value);
                    if (tier == 1) {
                        // 合成表产出的是一档物品，且不带 Damage 标签；与 type.stack(1) 是两种 ItemInfo。
                        sent += send(createItem, constructor, new ItemStack(type.item()), value);
                    }
                    value = safeMultiply(value, 9L);
                }
            }
            LoliPickaxe.LOGGER.info("[LoliPickaxe] ProjectE EMC registered: {} entries", sent);
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] ProjectE integration skipped", throwable);
        }
    }

    private static int send(Method createItem, Constructor<?> constructor, ItemStack stack, long value) {
        try {
            Object nss = createItem.invoke(null, stack);
            Object registration = constructor.newInstance(nss, value);
            InterModComms.sendTo("projecte", "register_custom_emc", () -> registration);
            return 1;
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] Failed to register ProjectE EMC for {}", stack, throwable);
            return 0;
        }
    }

    private static long safeMultiply(long value, long factor) {
        if (value <= 0L) return 0L;
        return value > Long.MAX_VALUE / factor ? Long.MAX_VALUE : value * factor;
    }

    /**
     * 一档升级材料的 EMC，按配方用料估算（使用 ProjectE 默认原版 EMC）：
     * 5 个基础材料 + 4 个对应块，块按 9 个基础材料计算。
     */
    private static long baseEmc(UpgradeType type) {
        switch (type) {
    case COAL:
        return 5248L;          // 5 煤 + 4 煤块;
    case IRON:
        return 10496L;         // 5 铁锭 + 4 铁块;
    case GOLD:
        return 83968L;         // 5 金锭 + 4 金块;
    case REDSTONE:
        return 2624L;      // 5 红石 + 4 红石块;
    case LAPIS:
        return 35424L;        // 5 青金石 + 4 青金石块;
    case DIAMOND:
        return 8192L;       // 1 钻石;
    case EMERALD:
        return 163840L;     // 1 绿宝石 + 1 绿宝石块;
    case OBSIDIAN:
        return 261L;       // 5 玻璃 + 4 黑曜石;
    case GLOW:
        return 8064L;          // 5 荧石粉 + 4 荧石;
    case QUARTZ:
        return 21L;          // 5 石英 + 4 石英块;
    case NETHER_STAR:
        return 139264L; // 1 下界之星;
    case AUTO_FURNACE:
        return 7936L;  // 5 烈焰棒 + 4 岩浆桶;
    case FLY:
        return 561152L;         // 4 下界之星 + 4 生物灵魂（鞘翅无 EMC）;
    case ENTITY_SOUL:
        return 1024L;   // 生物掉落物，按固定基准价;
    case FACTORIAL:
        return 262144L;   // 5 下界合金锭 + 4 下界合金块;
    default:
        return 0L;
    }
    }
}
