package com.anotherstar.lolipickaxe.config;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.anotherstar.lolipickaxe.config.LegacyGuiConfig.Option;
import com.anotherstar.lolipickaxe.config.LegacyGuiConfig.Type;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 54 项配置（数量以 {@link #optionCount()} 为准）。字段名即配置键，注解供 GUI 反射生成。
 * 读写一律走 {@link #optionField(String)}，非法值只做兜底、不抛异常。
 */
public final class LoliConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /* ---- 萝莉镐 ---- */
    @Option(name = "loliPickaxeSlotStackLimit", type = Type.INT, category = "pickaxe") public static int loliPickaxeSlotStackLimit = 64;
    @Option(name = "loliPickaxeMandatoryDrop", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeMandatoryDrop = false;
    @Option(name = "loliPickaxeAutoAccept", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeAutoAccept = true;
    @Option(name = "loliPickaxeDropItems", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeDropItems = true;
    @Option(name = "loliPickaxeInfiniteBattery", type = Type.BOOLEAN, category = "pickaxe") public static boolean loliPickaxeInfiniteBattery = true;
    @Option(name = "EFFECT_DURATION", category = "pickaxe") public static int EFFECT_DURATION = 400;

    /* ---- 攻击 / 范围 ---- */
    @Option(name = "maxRange", category = "combat") public static int maxRange = 23;
    /** 氪金萝莉默认挖掘半径（可在 UI 配置）。 */
    @Option(name = "loliPickaxeDiggingRange", category = "combat") public static int loliPickaxeDiggingRange = 1;
    @Option(name = "killRange", category = "combat") public static int killRange = 128;
    @Option(name = "leftKillRange", category = "combat") public static int leftKillRange = 64;
    /** 攻击强度升级（默认开启）：开启时使用完全体判死（即时移除尸体、无死亡动画、通用强杀假人）；关闭后降低攻击力度并保留尸体/死亡动画。 */
    @Option(name = "rootAttack", type = Type.BOOLEAN, category = "combat") public static boolean rootAttack = false;
    @Option(name = "blueScreenAttack", type = Type.BOOLEAN, category = "combat") public static boolean blueScreenAttack = false;
    @Option(name = "exitAttack", type = Type.BOOLEAN, category = "combat") public static boolean exitAttack = false;
    @Option(name = "failRespondAttack", type = Type.BOOLEAN, category = "combat") public static boolean failRespondAttack = false;
    @Option(name = "kickPlayer", type = Type.BOOLEAN, category = "combat") public static boolean kickPlayer = false;
    @Option(name = "kickMessage", type = Type.STRING, category = "combat") public static String kickMessage = "被氪金萝莉踢出了服务器";
    /** 击杀玩家时清空其玩家数据/存档（原版 reincarnation 行为）。 */
    @Option(name = "reincarnation", type = Type.BOOLEAN, category = "combat") public static boolean reincarnation = true;
    /** 按类封杀已并入完全体攻击（rootAttack）；本配置项不再单独存在。 */
    /** 按类封杀持续 tick；0 表示永久。 */
    /** 实体类持续清除：开启后击杀记录实体类并持续阻止该类生成。 */
    @Option(name = "antiEntity", type = Type.BOOLEAN, category = "combat") public static boolean antiEntity = false;
    @Option(name = "antiEntityTicks", category = "combat") public static int antiEntityTicks = 0;


    /* ---- 功能开关 ---- */
    @Option(name = "entitySoulDropProbability", type = Type.DOUBLE, category = "feature") public static double entitySoulDropProbability = 0.05D;
    @Option(name = "autoFurnaceEnabled", type = Type.BOOLEAN, category = "feature") public static boolean autoFurnaceEnabled = true;
    @Option(name = "flyEnabled", type = Type.BOOLEAN, category = "feature") public static boolean flyEnabled = true;
    @Option(name = "areaBreakEnabled", type = Type.BOOLEAN, category = "feature") public static boolean areaBreakEnabled = true;
    @Option(name = "areaBreakLimit", category = "feature") public static int areaBreakLimit = 20000;
    @Option(name = "blacklistEnabled", type = Type.BOOLEAN, category = "feature") public static boolean blacklistEnabled = true;
    /* ---- 储物室链接方块 ---- */
    @Option(name = "linkItemPerTick", category = "feature") public static int linkItemPerTick = 3;
    @Option(name = "linkFluidPerTick", category = "feature") public static int linkFluidPerTick = 50;
    @Option(name = "linkGasPerTick", category = "feature") public static int linkGasPerTick = 50;
    @Option(name = "linkEnergyPerTick", category = "feature") public static int linkEnergyPerTick = 50;
    @Option(name = "linkHeatPerTick", category = "feature") public static int linkHeatPerTick = 50;
    @Option(name = "linkAttackSpeedExponent", category = "feature") public static int linkAttackSpeedExponent = 3;
    @Option(name = "linkFactorialDivisor", category = "feature") public static int linkFactorialDivisor = 2;
    @Option(name = "counterAttack", type = Type.BOOLEAN, category = "pickaxe") public static boolean counterAttack = true;
    @Option(name = "objectOutline", type = Type.BOOLEAN, category = "client") public static boolean objectOutline = false;
    @Option(name = "attackAllEntities", type = Type.BOOLEAN, category = "feature") public static boolean attackAllEntities = false;
    @Option(name = "shieldEnabled", type = Type.BOOLEAN, category = "feature") public static boolean shieldEnabled = true;
    @Option(name = "debuffImmunity", type = Type.BOOLEAN, category = "feature") public static boolean debuffImmunity = true;
    @Option(name = "clearAllLolis", type = Type.BOOLEAN, category = "feature") public static boolean clearAllLolis = false;
    /** 是否允许通过祭坛召唤实体萝莉：默认关闭，仅可在配置文件里修改（不出现在配置界面）。 */
    @Option(name = "altarSummonEnabled", type = Type.BOOLEAN, category = "feature") public static boolean altarSummonEnabled = false;
    /** 实体萝莉是否会进行攻击行为（可在配置文件里关闭）。 */
    @Option(name = "loliEntityAttack", type = Type.BOOLEAN, category = "feature") public static boolean loliEntityAttack = true;

    /* ---- 等价交换数值（本版本无外部联动，仅为原版 54 项配置保留） ----
     * 默认故意设为 0：防止误操作丢失武器。 */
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
    @Option(name = "configVersion", type = Type.STRING, category = "client") public static String configVersion = "2.0.0";

    private LoliConfig() {}

    private static Path file() {
        // 新版本统一放到 config/LoliPickaxe-remake/config.json；不再读取旧路径。
        return com.anotherstar.lolipickaxe.api.PlatformHolder.get().configDir()
                .resolve("LoliPickaxe-remake").resolve("config.json");
    }

    private static final java.util.Map<String, String> COMMENTS = new java.util.HashMap<>();
    static {
        COMMENTS.put("loliPickaxeSlotStackLimit", "单格堆叠上限");
        COMMENTS.put("loliPickaxeMandatoryDrop", "强制掉落方块");
        COMMENTS.put("loliPickaxeAutoAccept", "自动收纳进储藏室");
        COMMENTS.put("loliPickaxeDropItems", "氪金萝莉掉落物品");
        COMMENTS.put("loliPickaxeDiggingRange", "氪金萝莉默认挖掘半径（无上限配置）");
        COMMENTS.put("loliPickaxeInfiniteBattery", "超级电池");
        COMMENTS.put("EFFECT_DURATION", "状态效果持续时间");
        COMMENTS.put("maxRange", "配置挖掘范围上限");
        COMMENTS.put("killRange", "范围攻击范围");
        COMMENTS.put("leftKillRange", "左键范围攻击范围");
        COMMENTS.put("rootAttack", "完全体攻击");
        COMMENTS.put("blueScreenAttack", "蓝屏打击");
        COMMENTS.put("exitAttack", "蹦溃打击");
        COMMENTS.put("failRespondAttack", "未响应打击");
        COMMENTS.put("kickPlayer", "踢出玩家");
        COMMENTS.put("kickMessage", "踢出玩家时显示的消息");
        COMMENTS.put("reincarnation", "击杀清空玩家数据");
        COMMENTS.put("antiEntity", "实体类持续清除");
        COMMENTS.put("antiEntityTicks", "按类封杀持续 tick（0=永久）");
        COMMENTS.put("entitySoulDropProbability", "生物灵魂掉落概率");
        COMMENTS.put("autoFurnaceEnabled", "自动熔炼");
        COMMENTS.put("flyEnabled", "允许飞行");
        COMMENTS.put("areaBreakEnabled", "允许范围挖掘");
        COMMENTS.put("areaBreakLimit", "范围挖掘每轮方块上限");
        COMMENTS.put("blacklistEnabled", "启用挖掘黑名单");
        COMMENTS.put("linkItemPerTick", "链接方块每 tick 基础物品传输数量");
        COMMENTS.put("linkFluidPerTick", "链接方块每 tick 基础液体传输量（mB）");
        COMMENTS.put("linkGasPerTick", "链接方块每 tick 基础气体传输量（mB）");
        COMMENTS.put("linkEnergyPerTick", "链接方块每 tick 基础能量传输量（FE）");
        COMMENTS.put("linkHeatPerTick", "链接方块每 tick 基础热量传输量（J）");
        COMMENTS.put("linkAttackSpeedExponent", "链接方块攻速加成指数（默认 3，即 n³）");
        COMMENTS.put("linkFactorialDivisor", "链接方块阶乘平方后的除数（默认 2）");
        COMMENTS.put("counterAttack", "被攻击后是否用氪金萝莉反击攻击者");
        COMMENTS.put("objectOutline", "物体描边：准星指向的方块/液体显示白色描边");
        COMMENTS.put("attackAllEntities", "范围攻击对全部实体有效");
        COMMENTS.put("shieldEnabled", "护盾保护");
        COMMENTS.put("debuffImmunity", "免疫负面效果");
        COMMENTS.put("clearAllLolis", "请出所有实体萝莉");
        COMMENTS.put("altarSummonEnabled", "允许祭坛召唤实体萝莉");
        COMMENTS.put("loliEntityAttack", "实体萝莉主动攻击");
        COMMENTS.put("smallLoliEmc", "普通萝莉 EMC");
        COMMENTS.put("loliPickaxeEmc", "氪金萝莉 EMC");
        COMMENTS.put("inventoryGuard", "背包保护");
        COMMENTS.put("cleanupInterval", "清理间隔 tick");
        COMMENTS.put("bossBarControl", "Boss 血条控制");
        COMMENTS.put("detachedOwnerPurge", "清理失去主人的萝莉");
        COMMENTS.put("structuralPurge", "结构清理");
        COMMENTS.put("promoteChat", "升级提示聊天");
        COMMENTS.put("dyingMessage", "死亡提示");
        COMMENTS.put("loliAmbientSound", "萝莉环境音");
        COMMENTS.put("loliHurtSound", "萝莉受伤音");
        COMMENTS.put("loliDeathSound", "萝莉死亡音");
        COMMENTS.put("recordVolume", "唱片音量");
        COMMENTS.put("tooltipUpgradeLines", "升级提示行");
        COMMENTS.put("enchantmentCap", "附魔等级上限");
        COMMENTS.put("potionDuration", "药水效果持续时间");
        COMMENTS.put("configVersion", "配置项 configVersion 的说明");
    }

    public static void load() {
        try {
            Path path = file();
            if (!Files.exists(path)) { save(); return; }
            JsonObject json = GSON.fromJson(new String(Files.readAllBytes(path),
                    java.nio.charset.StandardCharsets.UTF_8), JsonObject.class);
            if (json == null) return;
            boolean missing = !json.has("_comments");
            for (Field f : LoliConfig.class.getDeclaredFields()) {
                if (!f.isAnnotationPresent(Option.class)) continue;
                if (!json.has(f.getName())) {
                    // 新版本新增的配置项：补写进配置文件，方便直接编辑。
                    missing = true;
                    continue;
                }
                // 单项写坏（类型不对、溢出、非法数字）只跳过这一项，其它配置照常读取。
                try {
                    readField(f, json.get(f.getName()));
                } catch (Exception e) {
                    LoliPickaxe.LOGGER.warn("[LoliPickaxe] 配置项 {} 读取失败，保留默认值", f.getName(), e);
                }
            }
            if (missing) save();
        } catch (Exception e) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 配置读取失败，使用默认值", e);
        }
    }

    /** 把 JSON 里的一项写回字段；非法值交给 clampInt / clampDouble 兜底。 */
    private static void readField(Field f, JsonElement element) throws IllegalAccessException {
        if (element == null || element.isJsonNull()) return;
        switch (f.getAnnotation(Option.class).type()) {
            case INT:
                f.setInt(null, clampInt(f.getName(), element.getAsInt()));
                break;
            case DOUBLE:
                f.setDouble(null, clampDouble(f.getName(), element.getAsDouble()));
                break;
            case BOOLEAN:
                f.setBoolean(null, element.getAsBoolean());
                break;
            case STRING:
                f.set(null, element.getAsString());
                break;
            default:
                break;
        }
    }

    public static void save() {
        try {
            JsonObject json = new JsonObject();
            json.addProperty("_comment", "LoliPickaxe 配置文件：各配置项含义见 _comments（说明字段，不参与读取）。");
            JsonObject comments = new JsonObject();
            for (java.util.Map.Entry<String, String> entry : COMMENTS.entrySet()) {
                comments.addProperty(entry.getKey(), entry.getValue());
            }
            json.add("_comments", comments);
            for (Field f : LoliConfig.class.getDeclaredFields()) {
                if (!f.isAnnotationPresent(Option.class)) continue;
                Type type = f.getAnnotation(Option.class).type();
                switch (type) {
                    case INT:
                        json.addProperty(f.getName(), f.getInt(null));
                        break;
                    case DOUBLE:
                        json.addProperty(f.getName(), f.getDouble(null));
                        break;
                    case BOOLEAN:
                        json.addProperty(f.getName(), f.getBoolean(null));
                        break;
                    case STRING:
                        json.addProperty(f.getName(), String.valueOf(f.get(null)));
                        break;
                    default:
                        break;
                }
            }
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.write(path, GSON.toJson(json).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 配置保存失败", e);
        }
    }

    public static int optionCount() {
        int n = 0;
        for (Field f : LoliConfig.class.getDeclaredFields()) if (f.isAnnotationPresent(Option.class)) n++;
        return n;
    }

    /** 按名字取配置字段；名字为空、字段不存在或不是配置项时返回 null。 */
    private static Field optionField(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        try {
            Field f = LoliConfig.class.getDeclaredField(name);
            return f.isAnnotationPresent(Option.class) ? f : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 整数兜底。各消费方本来就有 max(1, x) / max(0, x) 之类的保护，
     * 这里只是把同样的规则提前到配置层，因此任何合法配置的效果与原来完全一致。
     */
    private static int clampInt(String name, int value) {
        // 采掘范围按边长算，23 即半径 11；更大的值在 MiningEvents.configRangeCap 里也会被截成 11。
        if ("maxRange".equals(name)) return Math.max(1, Math.min(23, value));
        // 其余数值项（计数、时长、范围、EMC）负数没有意义，统一按 0 处理。
        return Math.max(0, value);
    }

    /** 浮点兜底：NaN / Infinity 归零；概率与音量钳到 0~1（超出的部分本来也没有意义）。 */
    private static double clampDouble(String name, double value) {
        if (!Double.isFinite(value)) return 0.0D;
        if ("entitySoulDropProbability".equals(name) || "recordVolume".equals(name)) {
            return Math.max(0.0D, Math.min(1.0D, value));
        }
        return value;
    }

    /** 布尔只认 true / false（忽略大小写）；其它写法一律视为非法值。 */
    private static Boolean parseBooleanStrict(String text) {
        if ("true".equalsIgnoreCase(text)) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(text)) return Boolean.FALSE;
        return null;
    }

    /** 读取配置；名字不是配置项时返回空串，不会抛异常。 */
    public static String get(String name) {
        Field f = optionField(name);
        if (f == null) return "";
        try {
            Object value = f.get(null);
            return value == null ? "" : String.valueOf(value);
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 设置并保存；按类型解析。
     * 非法值（数字格式错误、超出 int 范围、NaN / Infinity、非 true/false 的布尔）一律保持原值，
     * 合法但越界的数值按 {@link #clampInt} / {@link #clampDouble} 兜底，绝不把异常抛给调用方。
     */
    public static void set(String name, String value) {
        Field f = optionField(name);
        if (f == null || value == null) return;
        try {
            Type type = f.getAnnotation(Option.class).type();
            if (type == Type.STRING) {
                // 字符串允许为空：清空密码、清空踢出消息都是合法操作。
                f.set(null, value);
                save();
                return;
            }
            String text = value.trim();
            if (text.isEmpty()) return;
            switch (type) {
                case INT: {
                    // 先用 long 解析：超出 int 范围的写法直接判非法，不会溢出成负数。
                    long parsed = Long.parseLong(text);
                    if (parsed < Integer.MIN_VALUE || parsed > Integer.MAX_VALUE) return;
                    f.setInt(null, clampInt(name, (int) parsed));
                    break;
                }
                case DOUBLE: {
                    double parsed = Double.parseDouble(text);
                    if (!Double.isFinite(parsed)) return;
                    f.setDouble(null, clampDouble(name, parsed));
                    break;
                }
                case BOOLEAN: {
                    Boolean parsed = parseBooleanStrict(text);
                    if (parsed == null) return;
                    f.setBoolean(null, parsed);
                    break;
                }
                default:
                    return;
            }
        } catch (Exception e) {
            // 数字格式错误等情况：保留原值。
            return;
        }
        save();
    }

    /** 原版配置页只暴露原版 GUI 中存在的项，其余仅在配置文件里。 */
    public static java.util.List<String> guiOptionNames() {
        return java.util.Arrays.asList(
                "counterAttack",
                "objectOutline",
                "loliPickaxeMandatoryDrop",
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
                "reincarnation",
                "antiEntity",
                "antiEntityTicks",
                "areaBreakLimit",
                "loliPickaxeDiggingRange",
                "debuffImmunity",
                "clearAllLolis",
                "loliPickaxeInfiniteBattery");
    }

    public static Type optionType(String name) {
        Field f = optionField(name);
        if (f == null) return Type.STRING;
        try {
            return f.getAnnotation(Option.class).type();
        } catch (Exception e) {
            return Type.STRING;
        }
    }
}
