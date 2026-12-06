# 物品数据抽象：1.20.1 NBT → 1.21.x DataComponents

## 为什么这是 1.21.x 移植的最大障碍

1.20.1 里本模组把所有升级、伤害储存、储物页、黑名单等都塞在 `ItemStack` 的 NBT 里：

```java
stack.getOrCreateTag().putInt("LoliLevels", ...);
stack.getTag().getList("LoliStores", 10);
```

1.21 起 `ItemStack.getTag()` / `setTag()` 被**彻底移除**，改用 `DataComponents`。
如果逐处手写替换，涉及到 `core/LoliPickaxeLevels`、`combat/DamageStore`、
`storage/PagedPickaxeStorage`、`config/LegacyLoliSettings`、`item/*` 等几十个文件，
且每个平台（Forge/NeoForge/Fabric 1.21.1/1.21.4）的注册 API 各不相同。

## 解法：ItemData 抽象

在共享层定义 `ItemData` 接口，屏蔽底层存储差异：

```java
public interface ItemData {
    int  getInt(ItemStack stack, String key, int def);
    void setInt(ItemStack stack, String key, int value);
    long getLong(...);     void setLong(...);
    String getString(...); void setString(...);
    CompoundLike getCompound(...);   // 1.21 用 CustomData + CompoundTag 仍可用！
    ListLike getList(...);
    boolean has(...); void remove(...);
}
```

**关键洞察**：1.21 的 `DataComponents.CUSTOM_DATA` 里面**仍然是一个 `CompoundTag`**
（NeoForge/Forge/Fabric 皆是），所以：

- 只要把 `stack.getOrCreateTag()` 换成 `stack.getOrDefault(DataComponents.CUSTOM_DATA, ...).copyTag()`
- 把 `stack.setTag(tag)` 换成 `stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag))`
- NBT 的所有结构（`ListTag`、`CompoundTag`、字段名、BigDecimal 字符串）**完全不用改**

也就是说，**存档格式与数据结构 100% 兼容**，只需替换 4 个入口调用。

## 实现清单（1.21.x）

| 1.20.1 写法 | 1.21.x 写法 |
|---|---|
| `stack.getTag()` | `stack.get(DataComponents.CUSTOM_DATA) == null ? null : stack.get(DataComponents.CUSTOM_DATA).copyTag()` |
| `stack.getOrCreateTag()` | `stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()` |
| `stack.setTag(tag)` | `stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag))` |
| `stack.hasTag()` | `stack.has(DataComponents.CUSTOM_DATA)` |
| `stack.getTag().getCompound("x")` | 不变（CompoundTag API 保留） |
| `stack.getTag().getList("x", 10)` | 不变 |

## 必须在 1.21.x 注册的东西

```java
// 需要在 Items 注册阶段给所有萝莉物品加上：
Item.Properties .component(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
```

否则 `CustomData` 组件不存在，`set(DataComponents.CUSTOM_DATA, ...)` 会失效。

## 兼容性验证清单

- [ ] 1.20.1 存档里的萝莉镐，升级等级不丢
- [ ] 伤害储存 `LoliDamageStores` 里的 BigDecimal 字符串能正确读出
- [ ] 储物页 `Pages` 与 `LoliGases` / `LoliFluids` 结构一致
- [ ] 黑名单 `Blacklist` 列表项不变
- [ ] 密码、药水、附魔条目不变

## 工作量评估

有了 `ItemData` 抽象后：
- 1.21.x 的 NBT 替换：约 40 处调用，机械替换，风险低
- 真正的难点仍在事件层（43 个处理器）与注册表（DeferredRegister → 各平台 API）

## ⚠️ 关键语义差异（最容易出 bug 的地方）

1.20.1 的 `stack.getOrCreateTag()` 返回**活引用**：
```java
stack.getOrCreateTag().putInt("x", 1);   // 直接生效，不用 setTag
```

1.21 的 `CustomData.copyTag()` 返回**副本**：
```java
CompoundTag t = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
t.putInt("x", 1);                        // ❌ 只改了副本，物品没变
stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t)); // ✅ 必须写回
```

我们的 `ItemData.editableTag()` 返回副本，因此迁移脚本替换后，
**所有 `ItemDataHolder.get().editableTag(stack).put...` 的链式调用都必须补一次 `setTag`**。

### 自动检测
```bash
# 找出替换后「只改不写回」的调用
grep -rn 'ItemDataHolder.get().editableTag' <源码目录> \\
  | grep -v 'ItemDataHolder.get().setTag'
```

### 更安全的做法
在移植时优先使用「读-改-写」三步：
```java
CompoundTag tag = ItemDataHolder.get().editableTag(stack);
tag.putInt("x", 1);
ItemDataHolder.get().setTag(stack, tag);
```

这一步是 1.21 移植中最容易丢数据的地方，务必逐处核对。
