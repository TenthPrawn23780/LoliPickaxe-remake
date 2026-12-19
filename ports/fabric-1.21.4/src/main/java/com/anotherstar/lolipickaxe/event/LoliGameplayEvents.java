package com.anotherstar.lolipickaxe.event;

import net.minecraft.nbt.CompoundTag;
import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import com.anotherstar.lolipickaxe.bridge.PlayerEvent;
import com.anotherstar.lolipickaxe.bridge.PlayerInteractEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 萝莉镐的完整运行时行为：属性、常驻效果、飞行、右键切档、潜行范围攻击。 */
public final class LoliGameplayEvents {

    private static final UUID ATK_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000001");
    private static final UUID SPD_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000002");
    private static final String FLIGHT_TAG = "LoliPickaxeFlight";

    /** 记录由萝莉状态升级施加的效果，丢弃萝莉后立即移除，避免残留。 */
    private static final Map<UUID, Set<Holder<MobEffect>>> APPLIED_BUFFS = new HashMap<>();
    private static final Map<UUID, Set<Holder<MobEffect>>> APPLIED_POTIONS = new HashMap<>();
    /** 上一 tick 是否在飞行，用于识别“非玩家取消飞行能力”。 */
    private static final Map<UUID, Boolean> WAS_FLYING = new HashMap<>();

    private LoliGameplayEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        ItemStack held = player.getMainHandItem();
        boolean heldPick = held.getItem() instanceof SmallLoliPickaxeItem;
        ItemStack bag = HeldLoliEvents.findPickaxe(player);

        if (!player.level().isClientSide()) {
            java.util.List<ItemStack> bags = HeldLoliEvents.findUsablePickaxes(player);
            // 非制作者且未开放他人使用时：不给任何加成，只提示。
            for (ItemStack heldStack : HeldLoliEvents.findPickaxes(player)) {
                if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(heldStack, player)) {
                    if (player.tickCount % 40 == 0) {
                        player.displayClientMessage(Component.translatable("message.lolipickaxe.not_creator"), true);
                    }
                    break;
                }
            }
            if (bags.isEmpty()) {
                // 检测不到任何萝莉（背包、副手、光标、专属储物室都没有）：立即关闭全部加成。
                closeAllBonuses(player);
            } else {
                AttributeEvents.applyAttributes(player, heldPick ? held : ItemStack.EMPTY);
                if (heldPick) AttributeEvents.syncFortune(player, held);
                applyFlight(player);
                applyBuffs(player, bags);
                applyStoredPotions(player, bags);
                clearDebuffsAtMaxBuff(player, bags);
                // 绝对防御强效清负面：每10tick彻底清除所有负面，力度不降低；受 debuffImmunity 配置控制。
                if (com.anotherstar.lolipickaxe.combat.LoliCombat.isProtected(player) && LoliConfig.debuffImmunity) {
                    if (player.tickCount % 10 == 0) {
                        for (MobEffectInstance instance : List.copyOf(player.getActiveEffects())) {
                            if (!instance.getEffect().value().isBeneficial()) player.removeEffect(instance.getEffect());
                        }
                    }
                }
                // 氪金萝莉额外免疫火焰：只清状态，不做任何额外扫描，几乎零开销。
                if (!bag.isEmpty() && LoliConfig.shieldEnabled
                        && bag.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) {
                    player.clearFire();
                    if (player.getRemainingFireTicks() > 0) player.setRemainingFireTicks(0);
                }
            }
        }
    }

    /**
     * 检测不到任何萝莉时，立即撤销全部由萝莉提供的加成：
     * 攻击 / 攻速属性、飞行、状态升级效果与配置药水效果。
     * 只撤销「加成」，不改动血量，避免对玩家造成额外伤害。
     */
    private static void closeAllBonuses(Player player) {
        AttributeEvents.applyAttributes(player, ItemStack.EMPTY);
        applyFlight(player);
        UUID id = player.getUUID();
        Set<Holder<MobEffect>> buffs = APPLIED_BUFFS.remove(id);
        if (buffs != null) {
            for (Holder<MobEffect> effect : buffs) player.removeEffect(effect);
        }
        Set<Holder<MobEffect>> potions = APPLIED_POTIONS.remove(id);
        if (potions != null) {
            for (Holder<MobEffect> effect : potions) player.removeEffect(effect);
        }
    }

    /* ---------------- 属性 ---------------- */

    /** 属性应用已收敛到 {@link AttributeEvents}，与主工程保持单份实现。 */
    @Deprecated
    private static void applyAttributes(Player player, ItemStack stack) {
        AttributeEvents.applyAttributes(player, stack);
    }

    @Deprecated
    private static void syncFortune(Player player, ItemStack stack) {
        AttributeEvents.syncFortune(player, stack);
    }

    /* ---------------- 飞行 / 常驻效果 ---------------- */

    /**
     * 采用常见的“能力归属 + 变更同步”模式：只收回本模组授予的飞行，
     * 并在登录、重生、切维度及运行中定期同步，避免 mayfly 两端不一致。
     * 是否拥有飞行以「身上所有萝莉」为准：手持一把没有飞行升级的萝莉，
     * 不会覆盖背包里另一把带飞行升级的萝莉所提供的飞行。
     */
    private static void applyFlight(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        if (player.isCreative() || player.isSpectator()) {
            WAS_FLYING.put(player.getUUID(), player.getAbilities().flying);
            return;
        }

        boolean hasFly = LoliConfig.flyEnabled && hasFlightUpgrade(player);
        var abilities = player.getAbilities();
        var data = com.anotherstar.lolipickaxe.util.Compat.persistentData(player);
        boolean owned = data.getBoolean(FLIGHT_TAG);
        boolean wasFlying = WAS_FLYING.getOrDefault(player.getUUID(), false);

        if (hasFly) {
            boolean sync = false;
            // 只要 mayfly 被非玩家清掉，就立刻恢复；玩家的主动关闭只会改 flying，不会改 mayfly。
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                sync = true;
            }
            // flying 完全交给客户端上报（FlightSyncPacket），服务端不再主动改它，
            // 这样玩家双击空格可以正常停下飞行，Boss 的服务端修改又会被客户端覆盖。
            if (sync || player.tickCount % 20 == 0) {
                serverPlayer.onUpdateAbilities();
            }
            data.putBoolean(FLIGHT_TAG, true);
        } else if (owned) {
            abilities.mayfly = false;
            abilities.flying = false;
            data.putBoolean(FLIGHT_TAG, false);
            serverPlayer.onUpdateAbilities();
        }
        WAS_FLYING.put(player.getUUID(), abilities.flying);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        refreshFlight(event.getEntity());
        // 玩家重新进入游戏：删除该玩家被储存的溢出伤害。
        com.anotherstar.lolipickaxe.combat.DamageStoreFiles.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        refreshFlight(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        refreshFlight(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        APPLIED_BUFFS.remove(id);
        APPLIED_POTIONS.remove(id);
        WAS_FLYING.remove(id);
        HeldLoliEvents.forget(id);
    }

    private static void refreshFlight(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        applyFlight(player);
        serverPlayer.onUpdateAbilities();
    }

    /** 身上任意一把萝莉带飞行升级即视为拥有飞行。 */
    public static boolean hasFlightUpgrade(Player player) {
        for (ItemStack bag : HeldLoliEvents.findUsablePickaxes(player)) {
            if (com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(bag, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private static void applyBuffs(Player player, java.util.List<ItemStack> bags) {
        UUID id = player.getUUID();
        int level = 0;
        // 大改：buff 只按「是否持有萝莉」判定，不经 canUse/制作者过滤。
        // 主手持满级萝莉时 canUse 可能因 creatorOnly 判定把它过滤掉，导致 bags 为空、buff 被清除。
        // 状态效果属于持有型加成，只要身上有萝莉就应生效，故直接从 findPickaxes 读取。
        for (ItemStack bag : com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxes(player)) {
            level = Math.max(level, LoliPickaxeLevels.get(bag, UpgradeType.GLOW));
        }
        if (player.tickCount % 40 == 0) {
            MobEffectInstance nv = player.getEffect(MobEffects.NIGHT_VISION);
            com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[BuffDiag] applyBuffs lvl=" + level
                    + " bags=" + bags.size() + " all=" + com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxes(player).size()
                    + " nvDur=" + (nv == null ? -1 : nv.getDuration()) + " side=" + player.level().isClientSide());
        }
        Set<Holder<MobEffect>> previous = APPLIED_BUFFS.getOrDefault(id, Set.of());
        if (level <= 0) {
            // 萝莉被丢弃/放进箱子后，立刻清掉由它提供的效果。
            if (!previous.isEmpty()) {
                for (Holder<MobEffect> effect : previous) player.removeEffect(effect);
            }
            APPLIED_BUFFS.remove(id);
            return;
        }
        // 状态效果时长走配置，默认 400 tick = 20 秒。
        int ticks = Math.max(20, LoliConfig.EFFECT_DURATION);
        Set<Holder<MobEffect>> applied = new HashSet<>();
        for (int i = 0; i < LoliValues.buff(level); i++) {
            switch (i) {
                case 0 -> {
                    refreshEffect(player, MobEffects.NIGHT_VISION, ticks, 0);
                    applied.add(MobEffects.NIGHT_VISION);
                }
                case 1 -> {
                    refreshEffect(player, MobEffects.REGENERATION, ticks, 0);
                    applied.add(MobEffects.REGENERATION);
                }
                case 2 -> {
                    refreshEffect(player, MobEffects.SATURATION, ticks, 0);
                    applied.add(MobEffects.SATURATION);
                    player.getFoodData().eat(20, 1.0F);
                }
                default -> { }
            }
        }
        for (Holder<MobEffect> effect : previous) {
            if (!applied.contains(effect)) player.removeEffect(effect);
        }
        APPLIED_BUFFS.put(id, applied);
    }

    /**
     * 原版攻击力 RangedAttribute 上限只有 2048，高级攻击升级会被截断。
     * 反射解除攻击力/攻速上限，让假人等目标能显示真实伤害。
     */
    public static void unlockAttributeCaps() {
        // 生产环境字段是 SRG 名，不能按 maxValue 反射；改为扫描 double 字段，
        // 只把正数上限（2048/1024）改成统一上限 1e308，minValue(0) 不动。
        unlock(Attributes.ATTACK_DAMAGE);
        unlock(Attributes.ATTACK_SPEED);
    }

    private static void unlock(Holder<net.minecraft.world.entity.ai.attributes.Attribute> attributeHolder) {
        net.minecraft.world.entity.ai.attributes.Attribute attribute = attributeHolder.value();
        try {
            for (java.lang.reflect.Field field : attribute.getClass().getDeclaredFields()) {
                if (field.getType() != double.class) continue;
                field.setAccessible(true);
                double value = field.getDouble(attribute);
                if (value > 0.0D) {
                    field.setDouble(attribute, com.anotherstar.lolipickaxe.core.Factorial.MAX);
                    LoliPickaxe.LOGGER.info("[LoliPickaxe] 已解除属性上限：{}", attribute.getDescriptionId());
                }
            }
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 解除属性上限失败", throwable);
        }
    }

    /** 每 tick 把持续时间顶回 20 秒，让界面上的剩余时间始终保持 20 秒。 */
    private static void refreshEffect(Player player, Holder<MobEffect> effect, int duration, int amplifier) {
        // 大改：无条件 addEffect。原版 MobEffectInstance.update 会在新时长更长时刷新旧效果；
        // 旧的「duration 相等就 return」会在效果时长恰好等于目标值时跳过刷新，
        // 导致 buff 不再续期、逐渐衰减消失（用户症状：主手持有时夜视全没）。
        player.addEffect(new MobEffectInstance(effect, duration, amplifier, false, true));
    }

    /** 配置页保存的药水效果：背包里每一把萝莉都会生效，不要求手持；全部丢弃后效果消失。 */
    private static void applyStoredPotions(Player player, java.util.List<ItemStack> bags) {
        // 效果本身持续几百 tick，没必要每 tick 重新解析 NBT。
        if ((player.tickCount % 10) != 0) return;
        UUID id = player.getUUID();
        Set<Holder<MobEffect>> applied = new HashSet<>();
        for (ItemStack bag : bags) {
            net.minecraft.nbt.CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(bag);
            if (tag == null || !tag.contains("LoliPotion")) continue;
            net.minecraft.nbt.ListTag list = tag.getList("LoliPotion", 10);
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag entry = list.getCompound(i);
                Holder<MobEffect> effect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                        .getOptional(net.minecraft.resources.ResourceLocation.tryParse(entry.getString("id"))).map(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT::wrapAsHolder)
                        .orElse(null);
                if (effect == null) continue;
                int amp = Math.max(0, Math.min(entry.getInt("lvl"), 10));
                refreshEffect(player, effect, Math.max(20, LoliConfig.potionDuration), amp);
                applied.add(effect);
            }
        }
        Set<Holder<MobEffect>> previous = APPLIED_POTIONS.getOrDefault(id, Set.of());
        Set<Holder<MobEffect>> stillBuffed = APPLIED_BUFFS.getOrDefault(id, Set.of());
        for (Holder<MobEffect> effect : previous) {
            // 若状态升级仍在提供该效果，不要移除，避免两个集合互相清除导致 1-tick 闪烁。
            if (!applied.contains(effect) && !stillBuffed.contains(effect)) player.removeEffect(effect);
        }
        if (applied.isEmpty()) APPLIED_POTIONS.remove(id);
        else APPLIED_POTIONS.put(id, applied);
    }

    /** 状态升级满级：持续清除玩家的负面效果。 */
    private static void clearDebuffsAtMaxBuff(Player player, java.util.List<ItemStack> bags) {
        boolean immune = false;
        for (ItemStack bag : bags) {
            if (hasDebuffImmunity(bag)) {
                immune = true;
                break;
            }
        }
        if (!immune) return;
        for (MobEffectInstance instance : List.copyOf(player.getActiveEffects())) {
            if (!instance.getEffect().value().isBeneficial()) {
                player.removeEffect(instance.getEffect());
            }
        }
    }

    /** 三级状态（满级）提供的负面效果免疫；普通萝莉可在自身配置里关闭，氪金萝莉走全局配置。 */
    public static boolean hasDebuffImmunity(ItemStack bag) {
        if (bag.isEmpty()) return false;
        if (LoliPickaxeLevels.get(bag, UpgradeType.GLOW) < UpgradeType.GLOW.maxLevel) return false;
        if (bag.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) {
            return LoliConfig.debuffImmunity;
        }
        return com.anotherstar.lolipickaxe.config.LegacyLoliSettings.read(bag).debuffImmunity;
    }

    /** 负面效果在即将被添加时就拒绝，而不是等下一 tick 再移除。 */
    @SubscribeEvent
    public static void onEffectApplicable(com.anotherstar.lolipickaxe.bridge.MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player)) return;
        MobEffectInstance instance = event.getEffectInstance();
        if (instance == null || instance.getEffect().value().isBeneficial()) return;
        for (ItemStack bag : HeldLoliEvents.findUsablePickaxes(player)) {
            if (hasDebuffImmunity(bag)) {
                event.setResult(com.anotherstar.lolipickaxe.bridge.Event.Result.DENY);
                return;
            }
        }
    }

    /* ---------------- 右键 ---------------- */

    @SubscribeEvent(receiveCanceled = true)
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        RangeConfigEvents.onRightClick(event);
    }

    /** 潜行右键范围攻击：实现已收敛到 {@link AreaAttackEvents}。 */
    public static void areaAttack(Player player, ItemStack stack) {
        AreaAttackEvents.areaAttack(player, stack);
    }

    /** 左键范围攻击：实现已收敛到 {@link AreaAttackEvents}。 */
    public static void leftAreaAttack(Player player, ItemStack stack) {
        AreaAttackEvents.leftAreaAttack(player, stack);
    }

    public static void areaAttack(Player player, ItemStack stack, boolean leftClick) {
        AreaAttackEvents.areaAttack(player, stack, leftClick);
    }

    /** double 伤害转 float 时钳制：NaN / 溢出统一按 Float.MAX_VALUE 处理，避免假死。 */
    private static float damageToFloat(double value) {
        if (Double.isNaN(value)) return Float.MAX_VALUE;
        if (value <= 0.0D) return 0.0F;
        if (value >= Float.MAX_VALUE) return Float.MAX_VALUE;
        return (float) value;
    }
}
