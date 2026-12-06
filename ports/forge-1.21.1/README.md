# Forge 1.21.1 移植

## 进度
工程骨架已建，代码尚未迁移。

## 关键差异（相对 1.20.1）
1. **NBT → DataComponents**：`ItemStack.getTag()` 被移除，用 `DataComponents.CUSTOM_DATA`。
   已备好迁移工具 `ports/tools/nbt-to-components.py` 与共用实现 `ports/shared-1.21/.../DataComponentItemData.java`。
   ⚠️ 注意 `editableTag()` 返回副本，必须显式 `setTag()` 写回，详见 `ports/DATA-COMPONENTS.md`。
2. **Holder 化**：Enchantment / MobEffect / Attribute 变成 `Holder<>`。
3. **SwordItem/TieredItem 移除**：镐类改继承 `Item` + 自定义行为。
4. **Mixin priority/refmap 与 1.20.1 相同**，可直接复用。

## 复用策略
- `ports/shared-sources.txt` 里的 128 个文件可原样复用（combat/core/network/mixin 等）
- 事件层 43 个处理器需按 `ports/EVENT-ADAPT.md` 适配
- 注册表 7 个文件需按 1.21.1 API 重写
