# 移植指南（以 loli-build = Forge 1.20.1 为唯一源本）

## 铁律

1. **`loli-build/` 是绝对源本，禁止修改**。任何移植问题都只能在移植工程内解决。
2. 移植版必须通过 `python3 ports/tools/verify-port.py <工程路径>` 校验才算完成。
3. 功能必须**完整**：不允许空方法、不允许 stub、不允许「后续再补」。
4. 源本有 189 个 Java 文件、257 个资源文件、15 种升级（阶乘 **6** 级）、54 项配置。移植版数量必须对得上（平台特有类除外）。

## 必须逐字一致的文件（纯逻辑，不含 MC API）

| 文件 | 说明 |
|---|---|
| `api/Constants.java` | MODID |
| `api/Platform.java` / `PlatformHolder.java` | 平台抽象接口 |
| `api/ReflectionBridge.java` / `ReflectionHolder.java` | 反射桥接口 |
| `api/ClientHandlersHolder.java` | 客户端包处理注入点 |
| `config/LoliConfig.java` | **54 项配置，一项不能多、一项不能少** |
| `config/LegacyGuiConfig.java` | GUI 配置 |
| `core/LoliValues.java` | 等级→数值公式 |
| `storage/StorageSpecial.java` | 特殊存储条目 |

> 这些文件**直接复制**源本内容，不要改写、不要"优化"、不要加 NOOP 兜底之类的自创改动。

## 平台特有包（允许与源本不同）

- `api/forge/`：Forge/NeoForge 平台的桥接实现
- `api/fabric/`：Fabric 平台桥接（如需要）
- `mixin/`：各版本注入实现（必须按目标版本真实签名写）

## 已知致命坑（全部实际踩过）

### Fabric 通用

1. **Loom refmap 会串味**：多版本共用 `lolipickaxe.refmap.json` 时会拿到别的版本的 obf 名。
   → 每个版本用**独立文件名**：`loom { mixin { defaultRefmapName = "lolipickaxe-1211.refmap.json" } }`，且 `mixins.json` 的 `refmap` 字段与之一致。
2. **`@Shadow` 字段不可靠**：Loom 不生成 `@Shadow` 字段映射，跨版本 obf 名不同会崩。
   → 改用反射按类型查找字段并缓存。
3. **`@Inject` 注入匿名子类会失败**：如 `InventoryMenu$1` 没覆写父类方法。
   → 注入父类（如 `Slot`），在方法里判断。
4. **`StreamCodec.of(X::encode, X::decode)` 类型推断失败** → 写 `StreamCodec.of((buf,pkt)->pkt.encode(buf), X::decode)`。
5. **Payload 类型必须先注册**：1.21 Fabric 用 `PayloadTypeRegistry.playC2S()/playS2C().register(TYPE, STREAM_CODEC)`，否则 `registerGlobalReceiver` 抛 `no payload type has been registered`。
6. **同一个 TYPE 不能同时注册两个方向**。
7. **`fabric.mod.json` 的 `minecraft` 依赖必须写对本版本**（如 `~1.21.1`），写错加载器直接拒绝。
8. **JEI entrypoint**：`jei_mod_plugin` 指向的类必须真正实现 `IModPlugin`，否则移除该 entrypoint。

### 网络包方向（源本权威：27 C→S / 6 S→C）

- **S→C 只有 6 个**：`FluidCountsPacket`、`SpecialEntriesPacket`、`StorageDeltaPacket`、`SpecialDeltaPacket`、`ClientEffectPacket`、`StorageCountsPacket`
- **其余 27 个全部 C→S**（包括 `UltimateAttack`、`SpaceFolding`、`UpdatePassword`、`SetPotions`、`UpdateCardUrl`、`UpdateEnchantments`、`RefreshHeldItem`、`FlightSync`、`LeftAreaAttack`）
- 包 id `p0..p32` 顺序固定，不得重排。

### 1.21.x 数据格式

1. **配方 result 用 `"id"` 不是 `"item"`**（1.20.5+ 变更）。`key` 里的 Ingredient 仍用 `"item"`。
2. **`pack.mcmeta` 要同时兼容资源包与数据包**：
   ```json
   {"pack":{"description":"...","pack_format":34,"supported_formats":{"min_inclusive":34,"max_inclusive":48}}}
   ```
3. 附魔注册表在客户端取不到时（`Missing registry: minecraft:enchantment`）要用 `level.registryAccess()` 或服务端下发，不能在静态/空 RegistryAccess 上取。

### 升级材料档位（用户明确要求：不要耐久度）

- 源本做法：`AddonItem` 用 `new Item.Properties().stacksTo(64)`（**不设 durability**），档位存 `getDamageValue()`，`stack(tier)` 用 `setDamageValue(tier-1)`。
- **不要**改成 `.durability(...)`（会显示耐久条，用户不接受）。
- 若某版本 `setDamageValue` 对无耐久物品不生效，用自定义数据组件/NBT 存档位，但**不要**用 durability。

## 移植校验清单

```bash
python3 ports/tools/verify-port.py ports/<平台>
```
必须输出「✅ 通过」：纯逻辑 10/10 一致、15 种升级、阶乘 6 级、54 项配置、无 Java 缺失、资源数量正常。

## 构建验证

本地无法构建，只能通过 GitHub Actions。推送后触发对应 workflow，看 CI 是否通过。
