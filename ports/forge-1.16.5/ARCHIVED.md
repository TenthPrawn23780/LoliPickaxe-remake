# 已归档平台（冻结基线）

以下两个平台是**已归档的参考实现**，代码冻结，不再接受任何修改：

| 平台 | 目录 | 版本 |
|---|---|---|
| Forge 1.20.1 | `loli-build/` | 1.0.17 |
| Forge 1.16.5 | `ports/forge-1.16.5/` | 1.0.45 |

## 规则

1. **不要再修改这两个目录下的任何文件。**
2. 其余平台（Forge 1.21.1、NeoForge 1.21.1、NeoForge 1.21.4、Fabric 1.20.1、Fabric 1.21.1、Fabric 1.21.4）
   出现问题时，以这两个归档版本的行为为基准去修，而不是反过来改它们。
3. `ports/tools/verify-port.py` 以 `loli-build/` 为源本做一致性校验，这一点不变。
4. 归档平台不再随其它平台一起升版、不再重新构建发布。

## 归档时的校验状态

```
python3 ports/tools/verify-port.py ports/forge-1.16.5   → ✅ 通过
```
