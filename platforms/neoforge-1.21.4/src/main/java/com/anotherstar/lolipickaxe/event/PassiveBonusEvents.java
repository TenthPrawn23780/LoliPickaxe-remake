package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.api.ItemDataHolder;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.config.LegacyLoliSettings;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import java.util.HashSet;

@EventBusSubscriber(modid = Constants.MODID)
public final class PassiveBonusEvents {

    private static final String FLIGHT_TAG = "LoliPickaxeFlight";
    /** 记录由萝莉状态升级施加的效果，丢弃萝莉后立即移除，避免残留。 */
    private static final Map<UUID, Set<Holder<MobEffect>>> APPLIED_BUFFS = new HashMap<>();
    private static final Map<UUID, Set<Holder<MobEffect>>> APPLIED_POTIONS = new HashMap<>();
    /** 上一 tick 是否在飞行，用于识别“非玩家取消飞行能力”。 */
    private static final Map<UUID, Boolean> WAS_FLYING = new HashMap<>();

    private PassiveBonusEvents() {}

    /** 检测不到任何萝莉时立即收回全部加成（属性、飞行、状态、配置药水）。 */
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

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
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
        var data = player.getPersistentData();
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
    }

    private static void refreshFlight(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        applyFlight(player);
        serverPlayer.onUpdateAbilities();
    }

    /** 身上任意一把萝莉带飞行升级即视为拥有飞行。 */
    public static boolean hasFlightUpgrade(Player player) {
        for (ItemStack bag : HeldLoliEvents.findUsablePickaxes(player)) {
            if (LoliPickaxeLevels.get(bag, UpgradeType.FLY) > 0) return true;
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

    /** 每 tick 把持续时间顶回 20 秒，让界面上的剩余时间始终保持 20 秒。 */
    private static void refreshEffect(Player player, Holder<MobEffect> effect, int duration, int amplifier) {
        // 大改：无条件 addEffect。原版 MobEffectInstance.update 会在新时长更长时刷新旧效果；
        // 旧的「duration 相等就 return」会在效果时长恰好等于目标值时跳过刷新，
        // 导致 buff 不再续期、逐渐衰减消失（用户症状：主手持有时夜视全没）。
        player.addEffect(new MobEffectInstance(effect, duration, amplifier, false, false));
    }

    /** 配置页保存的药水效果：背包里每一把萝莉都会生效，不要求手持；全部丢弃后效果消失。 */
    private static void applyStoredPotions(Player player, java.util.List<ItemStack> bags) {
        // 效果本身持续几百 tick，没必要每 tick 重新解析物品 NBT 与注册表。
        if ((player.tickCount % 10) != 0) return;
        UUID id = player.getUUID();
        Set<Holder<MobEffect>> applied = new HashSet<>();
        for (ItemStack bag : bags) {
            net.minecraft.nbt.CompoundTag tag = ItemDataHolder.get().tag(bag);
            if (tag == null || !tag.contains("LoliPotion")) continue;
            net.minecraft.nbt.ListTag list = tag.getList("LoliPotion", 10);
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag entry = list.getCompound(i);
                // 1.21.1：内置注册表返回 Holder<MobEffect>，不再返回 MobEffect 实例。
                // 1.21.2+：Registry.getHolder 移除，改 getOptional(...).map(registry::wrapAsHolder)。
                var mobEffectRegistry = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT;
                Holder<MobEffect> effect = mobEffectRegistry
                        .getOptional(net.minecraft.resources.ResourceLocation.tryParse(entry.getString("id")))
                        .map(mobEffectRegistry::wrapAsHolder)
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
    public static void onEffectApplicable(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player)) return;
        MobEffectInstance instance = event.getEffectInstance();
        if (instance == null || instance.getEffect().value().isBeneficial()) return;
        for (ItemStack bag : HeldLoliEvents.findUsablePickaxes(player)) {
            if (hasDebuffImmunity(bag)) {
                // NeoForge 21.1：MobEffectEvent.Applicable 用自有 Result 枚举拒绝。
                event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent
                        .Applicable.Result.DO_NOT_APPLY);
                return;
            }
        }
    }
}
