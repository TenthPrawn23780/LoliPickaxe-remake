package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.ability.LoliValues;
import com.anotherstar.lolipickaxe.item.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 萝莉镐的完整运行时行为：属性、常驻效果、飞行、右键切档、潜行范围攻击。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class LoliGameplayEvents {

    private static final UUID ATK_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000001");
    private static final UUID SPD_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000002");
    private static final String FLIGHT_TAG = "LoliPickaxeFlight";

    /** 记录由萝莉状态升级施加的效果，丢弃萝莉后立即移除，避免残留。 */
    private static final Map<UUID, Set<MobEffect>> APPLIED_BUFFS = new HashMap<>();
    private static final Map<UUID, Set<MobEffect>> APPLIED_POTIONS = new HashMap<>();
    /** 上一 tick 是否在飞行，用于识别“非玩家取消飞行能力”。 */
    private static final Map<UUID, Boolean> WAS_FLYING = new HashMap<>();

    private LoliGameplayEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        ItemStack held = player.getMainHandItem();
        boolean heldPick = held.getItem() instanceof SmallLoliPickaxeItem;
        ItemStack bag = LegacyLivingEvents.findPickaxe(player);

        if (!player.level().isClientSide()) {
            java.util.List<ItemStack> bags = LegacyLivingEvents.findUsablePickaxes(player);
            // 非制作者且未开放他人使用时：不给任何加成，只提示。
            for (ItemStack heldStack : LegacyLivingEvents.findPickaxes(player)) {
                if (!com.anotherstar.lolipickaxe.ability.Factorial.canUse(heldStack, player)) {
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
                applyAttributes(player, heldPick ? held : ItemStack.EMPTY);
                if (heldPick) syncFortune(player, held);
                applyFlight(player);
                applyBuffs(player, bags);
                applyStoredPotions(player, bags);
                clearDebuffsAtMaxBuff(player, bags);
                // 绝对防御：氪金萝莉（或勇气之霎满级）持有者每 tick 回满并清除负面状态。
                if (LoliCombat.isProtected(player)) {
                    LoliCombat.keepAlive(player);
                    if (player.tickCount % 10 == 0) {
                        for (MobEffectInstance instance : List.copyOf(player.getActiveEffects())) {
                            if (!instance.getEffect().isBeneficial()) player.removeEffect(instance.getEffect());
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
        applyAttributes(player, ItemStack.EMPTY);
        applyFlight(player);
        UUID id = player.getUUID();
        Set<MobEffect> buffs = APPLIED_BUFFS.remove(id);
        if (buffs != null) {
            for (MobEffect effect : buffs) player.removeEffect(effect);
        }
        Set<MobEffect> potions = APPLIED_POTIONS.remove(id);
        if (potions != null) {
            for (MobEffect effect : potions) player.removeEffect(effect);
        }
    }

    /* ---------------- 属性 ---------------- */

    private static void applyAttributes(Player player, ItemStack stack) {
        AttributeInstance dmg = player.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance spd = player.getAttribute(Attributes.ATTACK_SPEED);
        if (dmg == null || spd == null) return;

        double atk = 0.0D;
        double spdAmt = 0.0D;
        boolean active = !stack.isEmpty() && com.anotherstar.lolipickaxe.ability.Factorial.bonusesActive(stack, player);
        if (active) {
            boolean hasGold = com.anotherstar.lolipickaxe.ability.Factorial.level(stack) > 0
                    || stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                    || LoliPickaxeLevels.get(stack, UpgradeType.GOLD) > 0;
            boolean hasRed = com.anotherstar.lolipickaxe.ability.Factorial.level(stack) > 0
                    || stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                    || LoliPickaxeLevels.get(stack, UpgradeType.REDSTONE) > 0;
            if (hasGold) atk = com.anotherstar.lolipickaxe.ability.Factorial.attack(stack);
            if (hasRed) spdAmt = com.anotherstar.lolipickaxe.ability.Factorial.attackSpeed(stack);
        }
        setMod(dmg, ATK_UUID, "LoliAttackDamage", atk);
        setMod(spd, SPD_UUID, "LoliAttackSpeed", spdAmt);
    }

    private static void setMod(AttributeInstance attr, UUID id, String name, double amount) {
        AttributeModifier current = attr.getModifier(id);
        if (amount == 0.0D) {
            if (current != null) attr.removeModifier(id);
            return;
        }
        if (current != null && current.getAmount() == amount) return;
        if (current != null) attr.removeModifier(id);
        attr.addPermanentModifier(new AttributeModifier(id, name, amount, AttributeModifier.Operation.ADDITION));
    }

    private static void syncFortune(Player player, ItemStack stack) {
        int level = LoliPickaxeLevels.get(stack, UpgradeType.LAPIS);
        if (level <= 0) return;
        int target = LoliValues.fortune(level);
        ItemStack held = player.getMainHandItem();
        int cur = net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
                net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE, held);
        if (cur == target) return;
        ItemStack copy = held.copy();
        copy.enchant(net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE, target);
        copy.enchant(net.minecraft.world.item.enchantment.Enchantments.MOB_LOOTING, target);
        player.getInventory().setItem(player.getInventory().selected, copy);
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
        for (ItemStack bag : LegacyLivingEvents.findUsablePickaxes(player)) {
            if (LoliPickaxeLevels.get(bag, UpgradeType.FLY) > 0) return true;
        }
        return false;
    }

    private static void applyBuffs(Player player, java.util.List<ItemStack> bags) {
        UUID id = player.getUUID();
        int level = 0;
        for (ItemStack bag : bags) {
            level = Math.max(level, LoliPickaxeLevels.get(bag, UpgradeType.GLOW));
        }
        Set<MobEffect> previous = APPLIED_BUFFS.getOrDefault(id, Set.of());
        if (level <= 0) {
            // 萝莉被丢弃/放进箱子后，立刻清掉由它提供的效果。
            if (!previous.isEmpty()) {
                for (MobEffect effect : previous) player.removeEffect(effect);
            }
            APPLIED_BUFFS.remove(id);
            return;
        }
        // 状态效果时长走配置，默认 400 tick = 20 秒。
        int ticks = Math.max(1, LoliConfig.EFFECT_DURATION);
        Set<MobEffect> applied = new HashSet<>();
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
        for (MobEffect effect : previous) {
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

    private static void unlock(net.minecraft.world.entity.ai.attributes.Attribute attribute) {
        try {
            for (java.lang.reflect.Field field : attribute.getClass().getDeclaredFields()) {
                if (field.getType() != double.class) continue;
                field.setAccessible(true);
                double value = field.getDouble(attribute);
                if (value > 0.0D) {
                    field.setDouble(attribute, com.anotherstar.lolipickaxe.ability.Factorial.MAX);
                    LoliPickaxe.LOGGER.info("[LoliPickaxe] 已解除属性上限：{}", attribute.getDescriptionId());
                }
            }
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 解除属性上限失败", throwable);
        }
    }

    /** 每 tick 把持续时间顶回 20 秒，让界面上的剩余时间始终保持 20 秒。 */
    private static void refreshEffect(Player player, MobEffect effect, int duration, int amplifier) {
        MobEffectInstance current = player.getEffect(effect);
        if (current != null && current.getAmplifier() == amplifier && current.getDuration() == duration) return;
        player.addEffect(new MobEffectInstance(effect, duration, amplifier, false, false));
    }

    /** 配置页保存的药水效果：背包里每一把萝莉都会生效，不要求手持；全部丢弃后效果消失。 */
    private static void applyStoredPotions(Player player, java.util.List<ItemStack> bags) {
        UUID id = player.getUUID();
        Set<MobEffect> applied = new HashSet<>();
        for (ItemStack bag : bags) {
            net.minecraft.nbt.CompoundTag tag = bag.getTag();
            if (tag == null || !tag.contains("LoliPotion")) continue;
            net.minecraft.nbt.ListTag list = tag.getList("LoliPotion", 10);
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag entry = list.getCompound(i);
                MobEffect effect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                        .get(net.minecraft.resources.ResourceLocation.tryParse(entry.getString("id")));
                if (effect == null) continue;
                int amp = Math.max(0, Math.min(entry.getInt("lvl"), 10));
                refreshEffect(player, effect, Math.max(1, LoliConfig.potionDuration), amp);
                applied.add(effect);
            }
        }
        Set<MobEffect> previous = APPLIED_POTIONS.getOrDefault(id, Set.of());
        for (MobEffect effect : previous) {
            if (!applied.contains(effect)) player.removeEffect(effect);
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
            if (!instance.getEffect().isBeneficial()) {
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
    public static void onEffectApplicable(net.minecraftforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player)) return;
        MobEffectInstance instance = event.getEffectInstance();
        if (instance == null || instance.getEffect().isBeneficial()) return;
        for (ItemStack bag : LegacyLivingEvents.findUsablePickaxes(player)) {
            if (hasDebuffImmunity(bag)) {
                event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
                return;
            }
        }
    }

    /* ---------------- 右键 ---------------- */

    @SubscribeEvent(receiveCanceled = true)
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (level.isClientSide()) return;
        if (!SmallLoliPickaxeItem.hasAnyUpgrade(stack)) {
            // 没有任何升级：不提供范围/右键功能，等同于空手。
            return;
        }
        if (!com.anotherstar.lolipickaxe.ability.Factorial.canUse(stack, player)) {
            // 非制作者不享受萝莉特效，但仍允许普通攻击，避免整个交互被吞掉。
            return;
        }

        int max = LegacyMiningEvents.maxRangeOf(stack);
        boolean hasRangeAttack = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                || LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) > 0
                || com.anotherstar.lolipickaxe.ability.Factorial.level(stack) > 0;

        if (player.isSecondaryUseActive()) {
            if (!hasRangeAttack) return;
            areaAttack(player, stack);
            event.setCanceled(true);
            return;
        }

        // 没有范围挖掘升级/阶乘增幅时不能调整范围。
        if (max <= 0) return;
        var tag = stack.getTag();
        boolean has = tag != null && tag.contains(LegacyMiningEvents.TAG_RANGE);
        int cur = LegacyMiningEvents.rangeOf(stack);
        int next = !has ? 1 : (cur >= max ? 0 : cur + 1);
        setRange(player, event.getHand(), stack, next);
        int side = 1 + 2 * next;
        player.displayClientMessage(Component.translatable("smallLoliPickaxe.loliPickaxe.range", side, side, side), true);
        level.playSound(null, player.blockPosition(), com.anotherstar.lolipickaxe.sound.ModSounds.LOLISUCCESS.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.0F);
        event.setCanceled(true);
    }

    private static void setRange(Player player, net.minecraft.world.InteractionHand hand, ItemStack stack, int range) {
        ItemStack out = stack.copy();
        out.getOrCreateTag().putInt(LegacyMiningEvents.TAG_RANGE, Math.max(0, range));
        player.setItemInHand(hand, out);
    }

    /**
     * 潜行右键范围攻击。
     * 氪金萝莉使用配置项 killRange；普通萝莉使用自身配置，但不超过石英升级提供的上限。
     * 即使范围内没有目标也会播放动作、音效并提示（空挥也触发）。
     */
    public static void areaAttack(Player player, ItemStack stack) {
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) <= 0
                && com.anotherstar.lolipickaxe.ability.Factorial.level(stack) <= 0) {
            return;
        }
        areaAttack(player, stack, false);
    }

    /** 左键范围攻击：仅氪金萝莉，使用独立配置 leftKillRange。 */
    public static void leftAreaAttack(Player player, ItemStack stack) {
        areaAttack(player, stack, true);
    }

    public static void areaAttack(Player player, ItemStack stack, boolean leftClick) {
        if (player.level().isClientSide()) return;
        boolean loli = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
        // 氪金萝莉的强化范围攻击对全部生物生效（假人、动物、怪物），不再受配置限制。
        boolean allEntities = LoliConfig.attackAllEntities || loli;
        int radius;
        if (loli) {
            radius = Math.max(0, leftClick ? LoliConfig.leftKillRange : LoliConfig.killRange);
        } else {
            com.anotherstar.lolipickaxe.config.LegacyLoliSettings settings =
                    com.anotherstar.lolipickaxe.config.LegacyLoliSettings.read(stack);
            allEntities |= settings.attackAllEntities;
            // 左键用 leftAttackRange，蹲下右键用 attackRange，二者独立配置。
            int configured = leftClick ? settings.leftAttackRange : settings.attackRange;
            // 上限与 tooltip 的“范围攻击”数值一致；装了阶乘集合后取阶乘加成后的范围。
            boolean fact = com.anotherstar.lolipickaxe.ability.Factorial.bonusesActive(stack, player);
            int upgrade = fact
                    ? com.anotherstar.lolipickaxe.ability.Factorial.toInt(
                            com.anotherstar.lolipickaxe.ability.Factorial.hitRange(stack))
                    : LoliValues.hitRange(LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ));
            radius = Math.max(1, Math.min(Math.max(0, configured), Math.max(1, upgrade)));
        }

        int count = hitArea(player, stack, radius, loli, allEntities);
        int side = Math.max(1, radius * 2 + 1);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        player.displayClientMessage(Component.translatable("loliPickaxe.killrangeentity", side, count), true);
        player.level().playSound(null, player.blockPosition(), com.anotherstar.lolipickaxe.sound.ModSounds.LOLISUCCESS.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static int hitArea(Player player, ItemStack stack, int radius, boolean loli, boolean allEntities) {
        if (!SmallLoliPickaxeItem.hasAnyUpgrade(stack)) return 0;
        boolean allowed = com.anotherstar.lolipickaxe.ability.Factorial.canUse(stack, player);
        int cooldown = player.swingTime;
        int count = 0;
        double damage = Math.max(1.0D, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        boolean trueDmg = !loli && com.anotherstar.lolipickaxe.ability.Factorial.bonusesActive(stack, player);
        double extra = trueDmg ? com.anotherstar.lolipickaxe.ability.Factorial.trueDamage(stack) : 0.0D;
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius + 0.7D, radius + 0.1D, radius + 0.7D),
                e -> e != player
                        && (allEntities || e instanceof net.minecraft.world.entity.monster.Monster))) {
            // 实体萝莉不受伤、不被击杀，但仍计入攻击数量提示。
            if (target instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) {
                count++;
                continue;
            }
            if (loli && allowed) {
                // 氪金萝莉：范围攻击直接判定死亡（掉线打击仅近战左键触发，不在范围内触发）。
                LoliCombat.hitWithLoli(target, player, true);
            } else if (loli) {
                // 非制作者：只造成普通范围伤害，不触发萝莉真伤/处决。
                target.invulnerableTime = 0;
                target.hurt(player.damageSources().playerAttack(player), damageToFloat(damage));
            } else {
                // 普通萝莉：每个目标都按满攻击力结算，不受连续攻击的蓄力衰减影响。
                target.invulnerableTime = 0;
                target.hurt(player.damageSources().playerAttack(player), damageToFloat(damage));
                if (extra > 0.0D) {
                    com.anotherstar.lolipickaxe.event.DamageOverflow.submit(player, target,
                            java.math.BigDecimal.ZERO,
                            com.anotherstar.lolipickaxe.ability.Factorial.trueDamageBig(stack));
                }
            }
            player.swingTime = cooldown;
            count++;
        }
        player.resetAttackStrengthTicker();
        player.swingTime = cooldown;
        return count;
    }

    /** double 伤害转 float 时钳制：NaN / 溢出统一按 Float.MAX_VALUE 处理，避免假死。 */
    private static float damageToFloat(double value) {
        if (Double.isNaN(value)) return Float.MAX_VALUE;
        if (value <= 0.0D) return 0.0F;
        if (value >= Float.MAX_VALUE) return Float.MAX_VALUE;
        return (float) value;
    }
}
