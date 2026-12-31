package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.config.LegacyLoliSettings;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import net.minecraft.potion.Effect;
import net.minecraft.potion.Effects;
import net.minecraft.potion.EffectInstance;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attribute;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.Event;
import java.lang.reflect.Field;
import net.minecraft.enchantment.EnchantmentHelper;
import java.util.HashSet;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.nbt.CompoundNBT;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class PassiveBonusEvents {

    private static final String FLIGHT_TAG = "LoliPickaxeFlight";
    /** 记录由萝莉状态升级施加的效果，丢弃萝莉后立即移除，避免残留。 */
    private static final Map<UUID, Set<Effect>> APPLIED_BUFFS = new HashMap<>();
    private static final Map<UUID, Set<Effect>> APPLIED_POTIONS = new HashMap<>();
    /** 上一 tick 是否在飞行，用于识别“非玩家取消飞行能力”。 */
    private static final Map<UUID, Boolean> WAS_FLYING = new HashMap<>();

    private PassiveBonusEvents() {}

    /** 检测不到任何萝莉时立即收回全部加成（属性、飞行、状态、配置药水）。 */
    private static void closeAllBonuses(PlayerEntity player) {
        AttributeEvents.applyAttributes(player, ItemStack.EMPTY);
        applyFlight(player);
        UUID id = player.getUniqueID();
        Set<Effect> buffs = APPLIED_BUFFS.remove(id);
        if (buffs != null) {
            for (Effect effect : buffs) player.removeActivePotionEffect(effect);
        }
        Set<Effect> potions = APPLIED_POTIONS.remove(id);
        if (potions != null) {
            for (Effect effect : potions) player.removeActivePotionEffect(effect);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        PlayerEntity player = event.player;
        ItemStack held = player.getHeldItemMainhand();
        boolean heldPick = held.getItem() instanceof SmallLoliPickaxeItem;
        ItemStack bag = HeldLoliEvents.findPickaxe(player);

        if (!player.world.isRemote) {
            java.util.List<ItemStack> bags = HeldLoliEvents.findUsablePickaxes(player);
            // 非制作者且未开放他人使用时：不给任何加成，只提示。
            for (ItemStack heldStack : HeldLoliEvents.findPickaxes(player)) {
                if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(heldStack, player)) {
                    if (player.ticksExisted % 40 == 0) {
                        player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.not_creator"), true);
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
                    if (player.ticksExisted % 10 == 0) {
                        for (EffectInstance instance : new java.util.ArrayList<>(player.getActivePotionEffects())) {
                            if (!instance.getPotion().isBeneficial()) player.removeActivePotionEffect(instance.getPotion());
                        }
                    }
                }
                // 氪金萝莉额外免疫火焰：只清状态，不做任何额外扫描，几乎零开销。
                if (!bag.isEmpty() && LoliConfig.shieldEnabled
                        && bag.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) {
                    player.extinguish();
                    if (player.getFireTimer() > 0) player.setFire(0);
                }
            }
        }
    }

    /**
     * 检测不到任何萝莉时，立即撤销全部由萝莉提供的加成：
     * 攻击 / 攻速属性、飞行、状态升级效果与配置药水效果。

    /**
     * 采用常见的“能力归属 + 变更同步”模式：只收回本模组授予的飞行，
     * 并在登录、重生、切维度及运行中定期同步，避免 mayfly 两端不一致。
     * 是否拥有飞行以「身上所有萝莉」为准：手持一把没有飞行升级的萝莉，
     * 不会覆盖背包里另一把带飞行升级的萝莉所提供的飞行。
     */
    private static void applyFlight(PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        if (player.isCreative() || player.isSpectator()) {
            WAS_FLYING.put(player.getUniqueID(), player.abilities.isFlying);
            return;
        }

        boolean hasFly = LoliConfig.flyEnabled && hasFlightUpgrade(player);
        PlayerAbilities abilities = player.abilities;
        CompoundNBT data = player.getPersistentData();
        boolean owned = data.getBoolean(FLIGHT_TAG);
        boolean wasFlying = WAS_FLYING.getOrDefault(player.getUniqueID(), false);

        if (hasFly) {
            boolean sync = false;
            // 只要 mayfly 被非玩家清掉，就立刻恢复；玩家的主动关闭只会改 flying，不会改 mayfly。
            if (!abilities.allowFlying) {
                abilities.allowFlying = true;
                sync = true;
            }
            // flying 完全交给客户端上报（FlightSyncPacket），服务端不再主动改它，
            // 这样玩家双击空格可以正常停下飞行，Boss 的服务端修改又会被客户端覆盖。
            if (sync || player.ticksExisted % 20 == 0) {
                serverPlayer.sendPlayerAbilities();
            }
            data.putBoolean(FLIGHT_TAG, true);
        } else if (owned) {
            abilities.allowFlying = false;
            abilities.isFlying = false;
            data.putBoolean(FLIGHT_TAG, false);
            serverPlayer.sendPlayerAbilities();
        }
        WAS_FLYING.put(player.getUniqueID(), abilities.isFlying);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        refreshFlight((PlayerEntity) event.getEntityLiving());
        // 玩家重新进入游戏：删除该玩家被储存的溢出伤害。
        com.anotherstar.lolipickaxe.combat.DamageStoreFiles.clear(event.getEntityLiving().getUniqueID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        refreshFlight((PlayerEntity) event.getEntityLiving());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        refreshFlight((PlayerEntity) event.getEntityLiving());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntityLiving().getUniqueID();
        APPLIED_BUFFS.remove(id);
        APPLIED_POTIONS.remove(id);
        WAS_FLYING.remove(id);
    }

    private static void refreshFlight(PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        applyFlight(player);
        serverPlayer.sendPlayerAbilities();
    }

    /** 身上任意一把萝莉带飞行升级即视为拥有飞行。 */
    public static boolean hasFlightUpgrade(PlayerEntity player) {
        for (ItemStack bag : HeldLoliEvents.findUsablePickaxes(player)) {
            if (LoliPickaxeLevels.get(bag, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private static void applyBuffs(PlayerEntity player, java.util.List<ItemStack> bags) {
        UUID id = player.getUniqueID();
        int level = 0;
        // 大改：buff 只按「是否持有萝莉」判定，不经 canUse/制作者过滤。
        // 主手持满级萝莉时 canUse 可能因 creatorOnly 判定把它过滤掉，导致 bags 为空、buff 被清除。
        // 状态效果属于持有型加成，只要身上有萝莉就应生效，故直接从 findPickaxes 读取。
        for (ItemStack bag : com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxes(player)) {
            level = Math.max(level, LoliPickaxeLevels.get(bag, UpgradeType.GLOW));
        }
        Set<Effect> previous = APPLIED_BUFFS.getOrDefault(id, java.util.Collections.emptySet());
        if (level <= 0) {
            // 萝莉被丢弃/放进箱子后，立刻清掉由它提供的效果。
            if (!previous.isEmpty()) {
                for (Effect effect : previous) player.removeActivePotionEffect(effect);
            }
            APPLIED_BUFFS.remove(id);
            return;
        }
        // 状态效果时长走配置，默认 400 tick = 20 秒。
        int ticks = Math.max(20, LoliConfig.EFFECT_DURATION);
        Set<Effect> applied = new HashSet<>();
        for (int i = 0; i < LoliValues.buff(level); i++) {
            switch (i) {
                case 0: {
                    refreshEffect(player, Effects.NIGHT_VISION, ticks, 0);
                    applied.add(Effects.NIGHT_VISION);
                }
                case 1: {
                    refreshEffect(player, Effects.REGENERATION, ticks, 0);
                    applied.add(Effects.REGENERATION);
                }
                case 2: {
                    refreshEffect(player, Effects.SATURATION, ticks, 0);
                    applied.add(Effects.SATURATION);
                    player.getFoodStats().addStats(20, 1.0F);
                }
                default: { }
            }
        }
        for (Effect effect : previous) {
            if (!applied.contains(effect)) player.removeActivePotionEffect(effect);
        }
        APPLIED_BUFFS.put(id, applied);
    }

    /** 每 tick 把持续时间顶回 20 秒，让界面上的剩余时间始终保持 20 秒。 */
    private static void refreshEffect(PlayerEntity player, Effect effect, int duration, int amplifier) {
        // 大改：无条件 addPotionEffect，由原版 update 刷新时长；避免 duration 相等时跳过续期导致 buff 消失。
        player.addPotionEffect(new EffectInstance(effect, duration, amplifier, false, false));
    }

    /** 配置页保存的药水效果：背包里每一把萝莉都会生效，不要求手持；全部丢弃后效果消失。 */
    private static void applyStoredPotions(PlayerEntity player, java.util.List<ItemStack> bags) {
        // 效果本身持续几百 tick，没必要每 tick 重新解析物品 NBT 与注册表。
        if ((player.ticksExisted % 10) != 0) return;
        UUID id = player.getUniqueID();
        Set<Effect> applied = new HashSet<>();
        for (ItemStack bag : bags) {
            net.minecraft.nbt.CompoundNBT tag = bag.getTag();
            if (tag == null || !tag.contains("LoliPotion")) continue;
            net.minecraft.nbt.ListNBT list = tag.getList("LoliPotion", 10);
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundNBT entry = list.getCompound(i);
                net.minecraft.util.ResourceLocation effectId =
                        com.anotherstar.lolipickaxe.LoliPickaxe.tryResourceLocation(entry.getString("id"));
                Effect effect = effectId == null ? null
                        : net.minecraftforge.registries.ForgeRegistries.POTIONS.getValue(effectId);
                if (effect == null) continue;
                int amp = Math.max(0, Math.min(entry.getInt("lvl"), 10));
                refreshEffect(player, effect, Math.max(20, LoliConfig.potionDuration), amp);
                applied.add(effect);
            }
        }
        Set<Effect> previous = APPLIED_POTIONS.getOrDefault(id, java.util.Collections.emptySet());
        Set<Effect> stillBuffed = APPLIED_BUFFS.getOrDefault(id, java.util.Collections.emptySet());
        for (Effect effect : previous) {
            if (!applied.contains(effect) && !stillBuffed.contains(effect)) player.removeActivePotionEffect(effect);
        }
        if (applied.isEmpty()) APPLIED_POTIONS.remove(id);
        else APPLIED_POTIONS.put(id, applied);
    }

    /** 状态升级满级：持续清除玩家的负面效果。 */
    private static void clearDebuffsAtMaxBuff(PlayerEntity player, java.util.List<ItemStack> bags) {
        boolean immune = false;
        for (ItemStack bag : bags) {
            if (hasDebuffImmunity(bag)) {
                immune = true;
                break;
            }
        }
        if (!immune) return;
        for (EffectInstance instance : new java.util.ArrayList<>(player.getActivePotionEffects())) {
            if (!instance.getPotion().isBeneficial()) {
                player.removeActivePotionEffect(instance.getPotion());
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
    public static void onEffectApplicable(net.minecraftforge.event.entity.living.PotionEvent.PotionApplicableEvent event) {
        if (!(event.getEntityLiving() instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) event.getEntityLiving();
        EffectInstance instance = event.getPotionEffect();
        if (instance == null || instance.getPotion().isBeneficial()) return;
        for (ItemStack bag : HeldLoliEvents.findUsablePickaxes(player)) {
            if (hasDebuffImmunity(bag)) {
                event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
                return;
            }
        }
    }

    /* ---------------- 右键 ---------------- */
}
