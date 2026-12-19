package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.event.AreaAttackEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;

/** 普通萝莉：挖掘等级 333 + isCorrectToolForDrops 恒真。 */
public class SmallLoliPickaxeItem extends PickaxeItem {

    public SmallLoliPickaxeItem(Item.Properties props) {
        super(LoliTier.INSTANCE, props);
    }

    @Override public int getEnchantmentValue() { return 0; }
    @Override public boolean isBarVisible(ItemStack stack) { return false; }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) { return true; }

    // Forge 1.21.1 移除了 Item.initCapabilities 钩子；保留方法仅供兼容调用，不再标注 @Override。
    public net.minecraftforge.common.capabilities.ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return (net.minecraftforge.common.capabilities.ICapabilityProvider)
                com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.energyProvider(stack);
    }

    /** 是否加载了任意升级；氪金萝莉视为全满。 */
    public static boolean hasAnyUpgrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof LoliPickaxeItem) return true;
        for (UpgradeType type : UpgradeType.values()) {
            if (LoliPickaxeLevels.get(stack, type) > 0) return true;
        }
        return false;
    }

    /** 潜行右键兜底：即使 RightClickItem 事件被其他模组拦截，也能触发范围攻击。 */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            if (!hasAnyUpgrade(stack)) return InteractionResultHolder.pass(stack);
            if (!level.isClientSide()) {
                AreaAttackEvents.areaAttack(player, stack);
            }
            return InteractionResultHolder.success(stack);
        }
        return super.use(level, player, hand);
    }

    // 氪金萝莉/普通萝莉耐久无限：DiggerItem 的 hurtEnemy/mineBlock 会调用 hurtAndBreak，
    // 在 1.21.x 组件系统下 0 耐久镐一击即碎；这里直接返回 true 且不调用 super，杜绝任何耐久损耗。
    @Override public boolean hurtEnemy(ItemStack stack, net.minecraft.world.entity.LivingEntity target,
                                       net.minecraft.world.entity.LivingEntity attacker) { return true; }
    @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, net.minecraft.core.BlockPos pos,
                                       net.minecraft.world.entity.LivingEntity miner) { return true; }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return true;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return speed(stack);
    }

    public static float speed(ItemStack stack) {
        // 氪金萝莉始终瞬间挖掘；普通萝莉只要有挖掘速度升级或阶乘集合也瞬间挖掘。
        if (stack.getItem() instanceof LoliPickaxeItem) return Float.MAX_VALUE;
        if (com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0) return Float.MAX_VALUE;
        int lv = LoliPickaxeLevels.get(stack, UpgradeType.IRON);
        if (lv > 0) return Float.MAX_VALUE;
        // 没有 IRON / 阶乘时不得因为其他升级而获得挖掘速度。
        return 1.0F;
    }

    /** 第一次获得带阶乘集合的物品的玩家即成为制作者。 */
    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        super.onCraftedBy(stack, level, player);
        // 制作者是第一次给予升级的玩家，之后永久不变。
        com.anotherstar.lolipickaxe.core.Factorial.claim(stack, player);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!level.isClientSide && entity instanceof Player player) {
            com.anotherstar.lolipickaxe.core.Factorial.claim(stack, player);
        }
    }

    public static boolean isLoliPickaxe(ItemStack stack) {
        return stack.getItem() instanceof SmallLoliPickaxeItem;
    }

    /** 创造页样本：13 项全部最高级 */
    public static ItemStack maxedStack(Item item) {
        ItemStack s = new ItemStack(item);
        for (UpgradeType t : UpgradeType.values()) s = LoliPickaxeLevels.set(s, t, t.maxLevel);
        return s;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.tooltipUpgradeLines) return;
        List<Component> lines = new ArrayList<>();
        for (UpgradeType t : UpgradeType.values()) {
            int lv = LoliPickaxeLevels.get(stack, t);
            if (lv <= 0) continue;
            String key = "smallLoliPickaxe." + t.nbtKey;
            int v = LoliValues.displayInt(t, lv);
            if (v == LoliValues.FLOAT) {
                lines.add(Component.translatable(key, LoliValues.displayDouble(t, lv)).withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable(key, v).withStyle(ChatFormatting.GRAY));
            }
        }
        tooltip.addAll(lines);

        // 阶乘集合：逐项显示加成后的真实数值（科学记数法，避免天文数字溢出显示）。
        int factorial = com.anotherstar.lolipickaxe.core.Factorial.level(stack);
        if (factorial > 0) {
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.attack",
                    num(com.anotherstar.lolipickaxe.core.Factorial.attackBig(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.attackSpeed",
                    num(com.anotherstar.lolipickaxe.core.Factorial.attackSpeed(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.hitRange",
                    num(com.anotherstar.lolipickaxe.core.Factorial.hitRange(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.digSpeed",
                    num(com.anotherstar.lolipickaxe.core.Factorial.digSpeed(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.digLevel",
                    num(com.anotherstar.lolipickaxe.core.Factorial.digLevel(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.digRange",
                    num(com.anotherstar.lolipickaxe.core.Factorial.digRange(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.pages",
                    num(com.anotherstar.lolipickaxe.core.Factorial.pages(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.stackLimit",
                    num(com.anotherstar.lolipickaxe.core.Factorial.stackLimit(stack))).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("smallLoliPickaxe.factorial.trueDamage",
                    num(com.anotherstar.lolipickaxe.core.Factorial.trueDamageBig(stack))).withStyle(ChatFormatting.RED));
        }
    }

    /** BigDecimal 数值用科学记数法，最高可显示 1.00E1000。 */
    private static String num(java.math.BigDecimal value) {
        if (value == null || value.signum() <= 0) return "0";
        java.math.BigDecimal abs = value.abs();
        if (abs.compareTo(java.math.BigDecimal.valueOf(100000)) < 0) {
            return String.format(java.util.Locale.ROOT, "%.2f", value.doubleValue());
        }
        int exponent = abs.precision() - abs.scale() - 1;
        java.math.BigDecimal mantissa = value.movePointLeft(exponent);
        return String.format(java.util.Locale.ROOT, "%.2fE%d", mantissa.doubleValue(), exponent);
    }

    /** 小数字保留两位，大数字改用科学记数法。 */
    private static String num(double value) {
        if (!Double.isFinite(value)) return "∞";
        if (Math.abs(value) < 100000.0D) {
            return String.format(java.util.Locale.ROOT, "%.2f", value);
        }
        int exp = (int) Math.floor(Math.log10(Math.abs(value)));
        double mantissa = value / Math.pow(10.0D, exp);
        return String.format(java.util.Locale.ROOT, "%.2fE%d", mantissa, exp);
    }
}
