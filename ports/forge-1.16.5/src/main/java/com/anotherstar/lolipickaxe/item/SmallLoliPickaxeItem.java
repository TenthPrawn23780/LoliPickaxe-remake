package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.TooltipFlag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

import javax.annotation.Nullable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 普通萝莉：挖掘等级 333 + isCorrectToolForDrops 恒真。 */
public class SmallLoliPickaxeItem extends PickaxeItem {

    public SmallLoliPickaxeItem(Item.Properties props) {
        super(LoliTier.INSTANCE, 0, 0.0F, props);
    }

    @Override public int getEnchantmentValue() { return 0; }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean isCorrectToolForDrops(BlockState state) { return true; }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        Object provider = com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.get().energyProvider(stack);
        return provider instanceof ICapabilityProvider ? (ICapabilityProvider) provider : null;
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

    /**
     * 潜行右键兜底：即使 RightClickItem 事件被其他模组拦截，也能触发范围攻击。
     * 1.16.5 的返回值类型是 ActionResult&lt;ItemStack&gt;。
     */
    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!hasAnyUpgrade(stack)) return ActionResult.pass(stack);
            // 范围攻击由 event 层统一触发（RightClickItem / 潜行右键），
            // 这里只保证潜行右键不会被其他模组的拦截逻辑吞掉。
            if (!world.isClientSide) {
                com.anotherstar.lolipickaxe.combat.AreaAttack.perform(player, stack);
            }
            return ActionResult.success(stack);
        }
        return super.use(world, player, hand);
    }

    @Override
    public boolean canAttackBlock(BlockState state, World world, BlockPos pos, PlayerEntity player) {
        return true;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return speed(stack);
    }

    public static float speed(ItemStack stack) {
        // 氪金萝莉始终瞬间挖掘；普通萝莉只要有挖掘速度升级或阶乘集合也瞬间挖掘。
        if (stack.getItem() instanceof LoliPickaxeItem) return Float.MAX_VALUE;
        if (Factorial.level(stack) > 0) return Float.MAX_VALUE;
        int lv = LoliPickaxeLevels.get(stack, UpgradeType.IRON);
        if (lv > 0) return Float.MAX_VALUE;
        // 没有 IRON / 阶乘时不得因为其他升级而获得挖掘速度。
        return 1.0F;
    }

    /** 第一次获得带阶乘集合的物品的玩家即成为制作者。 */
    @Override
    public void onCraftedBy(ItemStack stack, World world, PlayerEntity player) {
        super.onCraftedBy(stack, world, player);
        // 制作者是第一次给予升级的玩家，之后永久不变。
        Factorial.claim(stack, player);
    }

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, world, entity, slot, selected);
        if (!world.isClientSide && entity instanceof PlayerEntity) {
            Factorial.claim(stack, (PlayerEntity) entity);
        }
    }

    public static boolean isLoliPickaxe(ItemStack stack) {
        return stack.getItem() instanceof SmallLoliPickaxeItem;
    }

    /** 创造页样本：全部升级项取最高级。 */
    public static ItemStack maxedStack(Item item) {
        ItemStack s = new ItemStack(item);
        for (UpgradeType t : UpgradeType.values()) s = LoliPickaxeLevels.set(s, t, t.maxLevel);
        return s;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable World world, List<ITextComponent> tooltip, TooltipFlag flag) {
        if (!LoliConfig.tooltipUpgradeLines) return;
        List<ITextComponent> lines = new ArrayList<ITextComponent>();
        for (UpgradeType t : UpgradeType.values()) {
            int lv = LoliPickaxeLevels.get(stack, t);
            if (lv <= 0) continue;
            String key = "smallLoliPickaxe." + t.nbtKey;
            int v = LoliValues.displayInt(t, lv);
            if (v == LoliValues.FLOAT) {
                lines.add(new TranslationTextComponent(key, LoliValues.displayDouble(t, lv))
                        );
            } else {
                lines.add(new TranslationTextComponent(key, v));
            }
        }
        tooltip.addAll(lines);

        // 阶乘集合：逐项显示加成后的真实数值（科学记数法，避免天文数字溢出显示）。
        int factorial = Factorial.level(stack);
        if (factorial > 0) {
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.attack",
                    num(Factorial.attackBig(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.attackSpeed",
                    num(Factorial.attackSpeed(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.hitRange",
                    num(Factorial.hitRange(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.digSpeed",
                    num(Factorial.digSpeed(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.digLevel",
                    num(Factorial.digLevel(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.digRange",
                    num(Factorial.digRange(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.pages",
                    num(Factorial.pages(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.stackLimit",
                    num(Factorial.stackLimit(stack))));
            tooltip.add(new TranslationTextComponent("smallLoliPickaxe.factorial.trueDamage",
                    num(Factorial.trueDamageBig(stack))));
        }
    }

    /** BigDecimal 数值用科学记数法，最高可显示 1.00E1000。 */
    private static String num(BigDecimal value) {
        if (value == null || value.signum() <= 0) return "0";
        BigDecimal abs = value.abs();
        if (abs.compareTo(BigDecimal.valueOf(100000)) < 0) {
            return String.format(java.util.Locale.ROOT, "%.2f", value.doubleValue());
        }
        int exponent = abs.precision() - abs.scale() - 1;
        BigDecimal mantissa = value.movePointLeft(exponent);
        return String.format(java.util.Locale.ROOT, "%.2fE%d", mantissa.doubleValue(), exponent);
    }

    /** 小数字保留两位，大数字改用科学记数法。 */
    private static String num(double value) {
        if (Double.isInfinite(value) || Double.isNaN(value)) return "∞";
        if (Math.abs(value) < 100000.0D) {
            return String.format(java.util.Locale.ROOT, "%.2f", value);
        }
        int exp = (int) Math.floor(Math.log10(Math.abs(value)));
        double mantissa = value / Math.pow(10.0D, exp);
        return String.format(java.util.Locale.ROOT, "%.2fE%d", mantissa, exp);
    }

    /** 保留给 UI 的只读判定：本物品是否是普通萝莉（不含氪金萝莉）。 */
    public static boolean isSmallLoli(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof SmallLoliPickaxeItem;
    }

    /** 空实现占位以保持 1.20.1 的 API 形状（1.16.5 没有耐久条显隐钩子）。 */
    public boolean isBarVisible(ItemStack stack) { return false; }

    /** 供 tooltip 里显示纯文本行，避免调用方到处 new。 */
    protected static ITextComponent text(String value) {
        return new StringTextComponent(value == null ? "" : value);
    }
}
