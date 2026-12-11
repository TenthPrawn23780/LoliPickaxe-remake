package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.ClientHandlersHolder;
import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;
import com.anotherstar.lolipickaxe.config.LegacyLoliSettings;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.event.MiningEvents;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.DistExecutor;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.function.Consumer;

/**
 * 包类与 ModNetwork / 客户端处理器之间的桥接，避免包类互相引用门面。
 *
 * <p>服务端动作统一转给 {@link ModNetwork#work}；客户端动作统一走
 * {@link DistExecutor}，保证专用服务器上不会加载任何客户端类。</p>
 */
final class PacketHelper {

    private PacketHelper() {}

    static void work(com.anotherstar.lolipickaxe.api.PacketContext ctx,
                     Consumer<ServerPlayerEntity> action) {
        ModNetwork.work(ctx, action);
    }

    /** 只在物理客户端执行客户端界面更新；未安装客户端处理器时安全跳过。 */
    static void client(final Consumer<ClientPacketHandlers> action) {
        DistExecutor.runWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                new java.util.function.Supplier<Runnable>() {
                    @Override
                    public Runnable get() {
                        return new Runnable() {
                            @Override
                            public void run() {
                                ClientPacketHandlers handlers = ClientHandlersHolder.get();
                                if (handlers != null) action.accept(handlers);
                            }
                        };
                    }
                });
    }

    static ItemStack handPickaxe(ServerPlayerEntity player) {
        return ModNetwork.heldPickaxe(player);
    }

    /** 饰品栏里的第一把萝莉；1.16.5 的 CuriosCompat 可能只提供 stacks()。 */
    static ItemStack firstLoli(ServerPlayerEntity player) {
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    static void openLoliStorage(ServerPlayerEntity player, ItemStack stack) {
        ModNetwork.openLoliStorage(player, stack);
    }

    static void openUltimateStorage(ServerPlayerEntity player) {
        ModNetwork.openUltimateStorage(player);
    }

    /** 客户端专用动作；专用服务器上不会执行。 */
    static void clientRun(Runnable action) {
        DistExecutor.runWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                new java.util.function.Supplier<Runnable>() {
                    @Override
                    public Runnable get() {
                        return action;
                    }
                });
    }

    /* ---------------- 配置读写 ----------------
     * 1.16.5 的 LoliConfig 还在逐步接入完整配置项，这里按 1.20.1 的字段名反射访问：
     * 字段已接入时使用真实值，尚未接入时回落到 1.20.1 的默认值，包逻辑无需随配置层改动。
     */

    private static Field configField(String name) {
        if (name == null || name.isEmpty()) return null;
        try {
            Field field = LoliConfig.class.getDeclaredField(name);
            if (!Modifier.isStatic(field.getModifiers())) return null;
            field.setAccessible(true);
            return field;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean hasConfigField(String name) {
        return configField(name) != null;
    }

    static boolean configBoolean(String name, boolean fallback) {
        Field field = configField(name);
        if (field == null || field.getType() != boolean.class) return fallback;
        try {
            return field.getBoolean(null);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static int configInt(String name, int fallback) {
        Field field = configField(name);
        if (field == null || field.getType() != int.class) return fallback;
        try {
            return field.getInt(null);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    /** 按字段类型解析并写入；字符串可直接清空，布尔只认 true/false，数字越界不写。 */
    static boolean setConfigField(String name, String value) {
        Field field = configField(name);
        if (field == null || value == null) return false;
        try {
            Class<?> type = field.getType();
            if (type == String.class) {
                field.set(null, value);
                return true;
            }
            String text = value.trim();
            if (text.isEmpty()) return false;
            if (type == boolean.class) {
                Boolean bool = parseBoolean(text);
                if (bool == null) return false;
                field.setBoolean(null, bool.booleanValue());
                return true;
            }
            if (type == int.class) {
                // 先用 long 解析：超出 int 范围的写法直接判非法，不会溢出成负数。
                long parsed = Long.parseLong(text);
                if (parsed < Integer.MIN_VALUE || parsed > Integer.MAX_VALUE) return false;
                field.setInt(null, (int) parsed);
                return true;
            }
            if (type == double.class) {
                double parsed = Double.parseDouble(text);
                if (!Double.isFinite(parsed)) return false;
                field.setDouble(null, parsed);
                return true;
            }
        } catch (Throwable ignored) {
            return false;
        }
        return false;
    }

    static void setConfigBoolean(String name, boolean value) {
        setConfigField(name, value ? "true" : "false");
    }

    private static Boolean parseBoolean(String text) {
        if ("true".equalsIgnoreCase(text)) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(text)) return Boolean.FALSE;
        return null;
    }

    /* ---------------- 普通萝莉的单物品配置 ----------------
     * 1.20.1 的 LegacyLoliSettings.set(stack,key,value) 在 1.16.5 尚未接入，
     * 这里按同一套键名与钳制规则直接落到 NBT，行为保持一致。
     */
    static boolean setLegacySetting(ItemStack stack, String key, String value) {
        if (stack == null || stack.isEmpty() || key == null || value == null) return false;
        try {
            LegacyLoliSettings settings = LegacyLoliSettings.read(stack);
            if ("attackRange".equals(key)) {
                settings.attackRange = clampRange(stack, value);
            } else if ("leftAttackRange".equals(key)) {
                settings.leftAttackRange = clampRange(stack, value);
            } else if ("counterAttack".equals(key)) {
                Boolean bool = parseBoolean(value);
                if (bool == null) return false;
                settings.counterAttack = bool.booleanValue();
            } else if ("autoStore".equals(key)) {
                Boolean bool = parseBoolean(value);
                if (bool == null) return false;
                settings.autoStore = bool.booleanValue();
            } else if ("autoFurnace".equals(key)) {
                Boolean bool = parseBoolean(value);
                if (bool == null) return false;
                settings.autoFurnace = bool.booleanValue();
            } else if ("debuffImmunity".equals(key)) {
                Boolean bool = parseBoolean(value);
                if (bool == null) return false;
                settings.debuffImmunity = bool.booleanValue();
            } else if ("attackAllEntities".equals(key)) {
                Boolean bool = parseBoolean(value);
                if (bool == null) return false;
                settings.attackAllEntities = bool.booleanValue();
            } else if ("diggingRange".equals(key)) {
                // 挖掘范围直接写物品当前半径，并钳制到该萝莉当前可达到的上限。
                int range = Math.max(0, Math.min(MiningEvents.maxRangeOf(stack),
                        Integer.parseInt(value.trim())));
                stack.getOrCreateTag().putInt(MiningEvents.TAG_RANGE, range);
                return true;
            } else if ("creatorOnly".equals(key)) {
                Boolean bool = parseBoolean(value);
                if (bool == null) return false;
                Factorial.setCreatorOnly(stack, bool.booleanValue());
                return true;
            } else {
                return false;
            }
            settings.write(stack);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static int clampRange(ItemStack stack, String value) {
        int parsed = Integer.parseInt(value.trim());
        int max = Math.max(0, MiningEvents.maxRangeOf(stack));
        return Math.max(0, Math.min(max, parsed));
    }
}
