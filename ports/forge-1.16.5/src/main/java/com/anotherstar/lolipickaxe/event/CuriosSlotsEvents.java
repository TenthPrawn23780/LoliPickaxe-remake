package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Curios 槽位扩展：
 * - 携带任意萝莉时确保有 1 个头部槽（Curios 默认 head 槽为 1）；
 * - 普通萝莉每级额外提供 1 个通用饰品槽；
 * - 氪金萝莉至少保证 1 个通用饰品槽；
 * - 只增不减，避免取下萝莉时把饰品挤掉。
 *
 * <p>1.16.5 的 CuriosCompat 目前只有 stacks()，没有槽位读写 API。这里把槽位操作收敛到
 * {@link SlotBridge}，默认实现不改变槽位数；接入 Curios 1.16.5 后由平台层调用
 * {@link #install(SlotBridge)} 注入真实实现即可，事件逻辑本身不用改。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class CuriosSlotsEvents {

    /** Curios 槽位读写桥；由平台层在 Curios 存在时注入。 */
    public interface SlotBridge {
        int slotCount(PlayerEntity player, String identifier);

        void setSlotCount(PlayerEntity player, String identifier, int count);

        int occupied(PlayerEntity player, String identifier);

        void enforceSingleLoli(PlayerEntity player);
    }

    private static final SlotBridge NOOP = new SlotBridge() {
        @Override
        public int slotCount(PlayerEntity player, String identifier) {
            return 0;
        }

        @Override
        public void setSlotCount(PlayerEntity player, String identifier, int count) {
            // Curios 未接入时不修改任何槽位。
        }

        @Override
        public int occupied(PlayerEntity player, String identifier) {
            return 0;
        }

        @Override
        public void enforceSingleLoli(PlayerEntity player) {
            // Curios 未接入时不需要去重。
        }
    };

    private static volatile SlotBridge bridge = NOOP;

    private CuriosSlotsEvents() {
    }

    public static void install(SlotBridge slotBridge) {
        bridge = slotBridge == null ? NOOP : slotBridge;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        PlayerEntity player = event.player;
        if (player == null || player.level.isClientSide) return;
        int normalLevel = 0;
        boolean hasPickaxe = false;
        boolean hasAnyLoli = false;
        // 与加成检测使用同一来源：主手/副手/背包/2x2 合成栏/光标/Curios。
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) continue;
            if (!Factorial.canUse(stack, player)) continue;
            hasAnyLoli = true;
            if (stack.getItem() instanceof LoliPickaxeItem) {
                hasPickaxe = true;
            } else {
                normalLevel = Math.max(normalLevel, Factorial.level(stack));
            }
        }

        // 任意普通萝莉（即使阶乘等级为 0）也至少给 1 个通用饰品槽。
        if (!hasAnyLoli && !hasPickaxe) return;
        SlotBridge slots = bridge;
        // 只增不减：避免其他模组（例如诡厄巫法）已经提供的饰品格被回收，
        // 也避免 shrink 时把已佩戴的饰品挤掉/抛异常导致储物室打不开。
        try {
            int head = slots.slotCount(player, "head");
            if (head < 1) slots.setSlotCount(player, "head", 1);
            // 普通萝莉：至少 1 格，并按阶乘等级给格；
            // 氪金萝莉：已占用 + 1，始终保留一个空位，无限扩展。
            int desired = hasPickaxe
                    ? slots.occupied(player, "curio") + 1
                    : Math.max(1, normalLevel);
            int current = slots.slotCount(player, "curio");
            if (desired > current) slots.setSlotCount(player, "curio", desired);
            slots.enforceSingleLoli(player);
        } catch (Throwable error) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] Curios 槽位同步失败", error);
        }
    }

    /** 当前 Curios 是否已接入（仅用于平台层诊断，不影响事件行为）。 */
    public static boolean hasBridge() {
        return bridge != NOOP;
    }
}
