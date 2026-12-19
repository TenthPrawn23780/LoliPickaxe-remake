package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.event.AreaAttackEvents;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import java.util.ArrayList;
import java.util.List;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import net.minecraft.util.text.TranslationTextComponent;

/** 普通萝莉：挖掘等级 333 + isCorrectToolForDrops 恒真。 */
public class SmallLoliPickaxeItem extends PickaxeItem {

    public SmallLoliPickaxeItem(Item.Properties props) {
        super(LoliTier.INSTANCE, 0, 0.0F, props);
    }

    @Override public int getItemEnchantability() { return 0; }
    @Override public boolean showDurabilityBar(ItemStack stack) { return false; }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean canHarvestBlock(BlockState state) { return true; }

    /** 本版本无外部能量前置：不注册任何物品能力。 */
    @Override
    public net.minecraftforge.common.capabilities.ICapabilityProvider initCapabilities(ItemStack stack, CompoundNBT nbt) {
        Object provider = com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.energyProvider(stack);
        return provider instanceof net.minecraftforge.common.capabilities.ICapabilityProvider
                ? (net.minecraftforge.common.capabilities.ICapabilityProvider) provider : null;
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
    public ActionResult<ItemStack> onItemRightClick(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (player.isSecondaryUseActive()) {
            if (!hasAnyUpgrade(stack)) return ActionResult.resultPass(stack);
            if (!level.isRemote) {
                AreaAttackEvents.areaAttack(player, stack);
            }
            return ActionResult.resultSuccess(stack);
        }
        return super.onItemRightClick(level, player, hand);
    }

    // 氪金萝莉/普通萝莉耐久无限：DiggerItem 的 hitEntity/onBlockDestroyed 会调用 damageItem，
    // 这里直接返回 true 且不调用 super，杜绝任何耐久损耗。
    @Override public boolean hitEntity(ItemStack stack, net.minecraft.entity.LivingEntity target,
                                       net.minecraft.entity.LivingEntity attacker) { return true; }
    @Override public boolean onBlockDestroyed(ItemStack stack, World level, BlockState state, BlockPos pos,
                                              net.minecraft.entity.LivingEntity miner) { return true; }

    @Override
    public boolean canPlayerBreakBlockWhileHolding(BlockState state, World level, BlockPos pos, PlayerEntity player) {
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
    public void onCreated(ItemStack stack, World level, PlayerEntity player) {
        super.onCreated(stack, level, player);
        // 制作者是第一次给予升级的玩家，之后永久不变。
        com.anotherstar.lolipickaxe.core.Factorial.claim(stack, player);
    }

    @Override
    public void inventoryTick(ItemStack stack, World level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!level.isRemote && entity instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) entity;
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
    public void addInformation(ItemStack stack, World level, List<ITextComponent> tooltip, ITooltipFlag flag) {
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.tooltipUpgradeLines) return;
        List<ITextComponent> lines = new ArrayList<>();
        for (UpgradeType t : UpgradeType.values()) {
            int lv = LoliPickaxeLevels.get(stack, t);
            if (lv <= 0) continue;
            String key = "smallLoliPickaxe." + t.nbtKey;
            int v = LoliValues.displayInt(t, lv);
            if (v == LoliValues.FLOAT) {
                lines.add(new TranslationTextComponent(key, LoliValues.displayDouble(t, lv)).mergeStyle(TextFormatting.GRAY));
            } else {
                lines.add(new TranslationTextComponent(key, v).mergeStyle(TextFormatting.GRAY));
            }
        }
        tooltip.addAll(lines);

        // 阶乘集合：逐项显示加成后的真实数值（科学记数法，避免天文数字溢出显示）。
        int factorial = com.anotherstar.lolipickaxe.core.Factorial.level(stack);
        if (factorial > 0) {
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.attack",
                    num(com.anotherstar.lolipickaxe.core.Factorial.attackBig(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.attackSpeed",
                    num(com.anotherstar.lolipickaxe.core.Factorial.attackSpeed(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.hitRange",
                    num(com.anotherstar.lolipickaxe.core.Factorial.hitRange(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.digSpeed",
                    num(com.anotherstar.lolipickaxe.core.Factorial.digSpeed(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.digLevel",
                    num(com.anotherstar.lolipickaxe.core.Factorial.digLevel(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.digRange",
                    num(com.anotherstar.lolipickaxe.core.Factorial.digRange(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.pages",
                    num(com.anotherstar.lolipickaxe.core.Factorial.pages(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.stackLimit",
                    num(com.anotherstar.lolipickaxe.core.Factorial.stackLimit(stack))).mergeStyle(TextFormatting.GOLD));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.trueDamage",
                    num(com.anotherstar.lolipickaxe.core.Factorial.trueDamageBig(stack))).mergeStyle(TextFormatting.RED));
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
