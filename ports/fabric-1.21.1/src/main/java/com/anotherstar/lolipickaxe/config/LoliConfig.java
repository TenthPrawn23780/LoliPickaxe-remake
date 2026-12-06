package com.anotherstar.lolipickaxe.config;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.anotherstar.lolipickaxe.config.LegacyGuiConfig.Option;
import com.anotherstar.lolipickaxe.config.LegacyGuiConfig.Type;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

/** 47 项配置。字段名即配置键，注解供 GUI 反射生成。 */
public final class LoliConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();


    /* ---- 储物室链接方块传输参数（只在配置文件修改，不进游戏内配置页） ---- */
    @Option(name = "linkItemPerTick", category = "feature") public static int linkItemPerTick = 3;
    @Option(name = "linkFluidPerTick", category = "feature") public static int linkFluidPerTick = 50;
    @Option(name = "linkGasPerTick", category = "feature") public static int linkGasPerTick = 50;
    @Option(name = "linkEnergyPerTick", category = "feature") public static int linkEnergyPerTick = 50;
    @Option(name = "linkHeatPerTick", category = "feature") public static int linkHeatPerTick = 50;
    @Option(name = "linkAttackSpeedExponent", category = "feature") public static int linkAttackSpeedExponent = 3;
    @Option(name = "linkFactorialDivisor", category = "feature") public static int linkFactorialDivisor = 2;
    /* ---- 萝莉镐 ---- */
    @Option(name = "loliPickaxeMaxPage", category = "pickaxe") public static int loliPickaxeMaxPage = 5;
    @Option(name = "loliPickaxeSlotStackLimit", type = Type.INT, category = "pickaxe") public static int loliPickaxeSlotStackLimit = 64;
    @Option(name = "loliPickaxeCancelStackLimit", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeCancelStackLimit = false;
    @Option(name = "loliPickaxeMandatoryDrop", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeMandatoryDrop = false;
    @Option(name = "loliPickaxeAutoAccept", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeAutoAccept = true;
    @Option(name = "loliPickaxeDropItems", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeDropItems = true;
    @Option(name = "loliPickaxeDropProtectTime", category = "pickaxe") public static int loliPickaxeDropProtectTime = 200;
    @Option(name = "loliPickaxeInfiniteBattery", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeInfiniteBattery = true;
    @Option(name = "FORBID_ON_LIVING_UPDATE", type = Type.BOOLEAN, category = "pickaxe") public static boolean FORBID_ON_LIVING_UPDATE = false;
    @Option(name = "TRIGGER_BREAK_EVENT", type = Type.BOOLEAN, category = "pickaxe") public static boolean TRIGGER_BREAK_EVENT = true;
    @Option(name = "DROP_PROTECT_TIME", category = "pickaxe") public static int DROP_PROTECT_TIME = 200;
    @Option(name = "EFFECT_DURATION", category = "pickaxe") public static int EFFECT_DURATION = 400;
    @Option(name = "CANCEL_STACK_LIMIT", type = Type.BOOLEAN, category = "pickaxe") public static boolean CANCEL_STACK_LIMIT = false;
    @Option(name = "SLOT_STACK_LIMIT", category = "pickaxe") public static int SLOT_STACK_LIMIT = 64;
    @Option(name = "STORAGE_PAGES", category = "pickaxe") public static int STORAGE_PAGES = 5;

    /* ---- 攻击 / 范围 ---- */
    @Option(name = "maxRange", category = "combat") public static int maxRange = 11;
    @Option(name = "killRange", category = "combat") public static int killRange = 128;
    @Option(name = "leftKillRange", category = "combat") public static int leftKillRange = 64;
    @Option(name = "blockReachDistance", type = Type.DOUBLE, category = "combat") public static double blockReachDistance = 16.0D;
    /** 攻击强度升级（默认开启）：开启时使用完全体判死（即时移除尸体、无死亡动画、通用强杀假人）；关闭后降低攻击力度并保留尸体/死亡动画。 */
    @Option(name = "rootAttack", type = Type.BOOLEAN, category = "combat") public static boolean rootAttack = true;
    @Option(name = "blueScreenAttack", type = Type.BOOLEAN, category = "combat") public static boolean blueScreenAttack = false;
    @Option(name = "exitAttack", type = Type.BOOLEAN, category = "combat") public static boolean exitAttack = false;
    @Option(name = "failRespondAttack", type = Type.BOOLEAN, category = "combat") public static boolean failRespondAttack = false;
    @Option(name = "kickPlayer", type = Type.BOOLEAN, category = "combat") public static boolean kickPlayer = false;
    @Option(name = "kickMessage", type = Type.STRING, category = "combat") public static String kickMessage = "被氪金萝莉踢出了服务器";

    /* ---- 功能开关 ---- */
    @Option(name = "entitySoulDropProbability", type = Type.DOUBLE, category = "feature") public static double entitySoulDropProbability = 0.05D;
    @Option(name = "autoFurnaceEnabled", type = Type.BOOLEAN, category = "feature") public static boolean autoFurnaceEnabled = true;
    @Option(name = "flyEnabled", type = Type.BOOLEAN, category = "feature") public static boolean flyEnabled = true;
    @Option(name = "areaBreakEnabled", type = Type.BOOLEAN, category = "feature") public static boolean areaBreakEnabled = true;
    @Option(name = "areaBreakLimit", category = "feature") public static int areaBreakLimit = 20000;
    @Option(name = "blacklistEnabled", type = Type.BOOLEAN, category = "feature") public static boolean blacklistEnabled = true;
    @Option(name = "passwordEnabled", type = Type.BOOLEAN, category = "feature") public static boolean passwordEnabled = true;
    @Option(name = "passwordValue", type = Type.STRING, category = "feature") public static String passwordValue = "";
    @Option(name = "attackAllEntities", type = Type.BOOLEAN, category = "feature") public static boolean attackAllEntities = false;
    @Option(name = "shieldEnabled", type = Type.BOOLEAN, category = "feature") public static boolean shieldEnabled = true;
    @Option(name = "debuffImmunity", type = Type.BOOLEAN, category = "feature") public static boolean debuffImmunity = true;
    @Option(name = "clearAllLolis", type = Type.BOOLEAN, category = "feature") public static boolean clearAllLolis = false;
    /** 是否允许通过祭坛召唤实体萝莉：默认关闭，仅可在配置文件里修改（不出现在配置界面）。 */
    @Option(name = "altarSummonEnabled", type = Type.BOOLEAN, category = "feature") public static boolean altarSummonEnabled = false;

    /* ---- ProjectE 等价交换 ----
     * 默认故意设为 0：萝莉不可被卖进转化桌，防止误操作丢失武器。 */
    @Option(name = "smallLoliEmc", category = "feature") public static int smallLoliEmc = 0;
    @Option(name = "loliPickaxeEmc", category = "feature") public static int loliPickaxeEmc = 0;

    /* ---- 防护 / 清理 ---- */
    @Option(name = "inventoryGuard", type = Type.BOOLEAN, category = "guard") public static boolean inventoryGuard = true;
    @Option(name = "cleanupInterval", category = "guard") public static int cleanupInterval = 200;
    @Option(name = "bossBarControl", type = Type.BOOLEAN, category = "guard") public static boolean bossBarControl = true;
    @Option(name = "detachedOwnerPurge", type = Type.BOOLEAN, category = "guard") public static boolean detachedOwnerPurge = true;
    @Option(name = "structuralPurge", type = Type.BOOLEAN, category = "guard") public static boolean structuralPurge = true;
    @Option(name = "promoteChat", type = Type.BOOLEAN, category = "guard") public static boolean promoteChat = true;
    @Option(name = "dyingMessage", type = Type.BOOLEAN, category = "guard") public static boolean dyingMessage = true;

    /* ---- 音效 / 渲染 ---- */
    @Option(name = "loliAmbientSound", type = Type.BOOLEAN, category = "client") public static boolean loliAmbientSound = true;
    @Option(name = "loliHurtSound", type = Type.BOOLEAN, category = "client") public static boolean loliHurtSound = true;
    @Option(name = "loliDeathSound", type = Type.BOOLEAN, category = "client") public static boolean loliDeathSound = true;
    @Option(name = "recordVolume", type = Type.DOUBLE, category = "client") public static double recordVolume = 1.0D;
    @Option(name = "tooltipUpgradeLines", type = Type.BOOLEAN, category = "client") public static boolean tooltipUpgradeLines = true;
    @Option(name = "enchantmentCap", category = "client") public static int enchantmentCap = 255;
    @Option(name = "potionDuration", category = "client") public static int potionDuration = 400;
    @Option(name = "configVersion", type = Type.STRING, category = "client") public static String configVersion = "1.1.0";

    private LoliConfig() {}

    private static Path file() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("lolipaxe-remake.json");
    }

    public static void load() {
        try {
            Path path = file();
            if (!Files.exists(path)) { save(); return; }
            JsonObject json = GSON.fromJson(Files.readString(path), JsonObject.class);
            if (json == null) return;
            for (Field f : LoliConfig.class.getDeclaredFields()) {
                if (!f.isAnnotationPresent(Option.class)) continue;
                if (!json.has(f.getName())) continue;
                Type type = f.getAnnotation(Option.class).type();
                switch (type) {
                    case INT -> f.setInt(null, json.get(f.getName()).getAsInt());
                    case DOUBLE -> f.setDouble(null, json.get(f.getName()).getAsDouble());
                    case BOOLEAN -> f.setBoolean(null, json.get(f.getName()).getAsBoolean());
                    case STRING -> f.set(null, json.get(f.getName()).getAsString());
                }
            }
        } catch (Exception e) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 配置读取失败，使用默认值", e);
        }
    }

    public static void save() {
        try {
            JsonObject json = new JsonObject();
            for (Field f : LoliConfig.class.getDeclaredFields()) {
                if (!f.isAnnotationPresent(Option.class)) continue;
                Type type = f.getAnnotation(Option.class).type();
                switch (type) {
                    case INT -> json.addProperty(f.getName(), f.getInt(null));
                    case DOUBLE -> json.addProperty(f.getName(), f.getDouble(null));
                    case BOOLEAN -> json.addProperty(f.getName(), f.getBoolean(null));
                    case STRING -> json.addProperty(f.getName(), String.valueOf(f.get(null)));
                }
            }
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(json));
        } catch (Exception e) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 配置保存失败", e);
        }
    }

    public static int optionCount() {
        int n = 0;
        for (Field f : LoliConfig.class.getDeclaredFields()) if (f.isAnnotationPresent(Option.class)) n++;
        return n;
    }

    public static String get(String name) {
        try {
            Field f = LoliConfig.class.getDeclaredField(name);
            return String.valueOf(f.get(null));
        } catch (Exception e) {
            return "";
        }
    }

    /** 设置并保存；按类型解析。 */
    public static void set(String name, String value) {
        try {
            Field f = LoliConfig.class.getDeclaredField(name);
            Type type = f.getAnnotation(Option.class).type();
            switch (type) {
                case INT -> f.setInt(null, Integer.parseInt(value.trim()));
                case DOUBLE -> f.setDouble(null, Double.parseDouble(value.trim()));
                case BOOLEAN -> f.setBoolean(null, Boolean.parseBoolean(value.trim()));
                case STRING -> f.set(null, value);
            }
            save();
        } catch (Exception ignored) {}
    }

    /** 原版配置页只暴露原版 GUI 中存在的项，其余仅在配置文件里。 */
    public static java.util.List<String> guiOptionNames() {
        return java.util.List.of(
                "loliPickaxeMandatoryDrop",
                "blockReachDistance",
                "loliPickaxeAutoAccept",
                "killRange",
                "leftKillRange",
                "rootAttack",
                "attackAllEntities",
                "kickPlayer",
                "kickMessage",
                "blueScreenAttack",
                "exitAttack",
                "failRespondAttack",
                "debuffImmunity",
                "clearAllLolis",
                "loliPickaxeInfiniteBattery");
    }

    public static Type optionType(String name) {
        try {
            return LoliConfig.class.getDeclaredField(name).getAnnotation(Option.class).type();
        } catch (Exception e) {
            return Type.STRING;
        }
    }
}
