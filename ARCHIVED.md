# 已归档平台（冻结基线）

以下八个平台已通过验收并**冻结**，代码不再接受任何修改，也不再随其它平台升版/重建：

| 平台 | 目录 | 归档版本 |
|---|---|---|
| Forge 1.20.1 | `loli-build/` | 1.0.48 |
| Forge 1.16.5 | `ports/forge-1.16.5/` | 1.0.75 |
| Fabric 1.20.1 | `ports/fabric-1.20.1/` | 1.0.53 |
| Fabric 1.21.1 | `ports/fabric-1.21.1/` | 1.0.64 |
| Fabric 1.21.4 | `ports/fabric-1.21.4/` | 1.0.71 |
| Forge 1.21.1 | `ports/forge-1.21.1/` | 1.0.68 |
| NeoForge 1.21.1 | `ports/neoforge-1.21.1/` | 1.0.66 |
| NeoForge 1.21.4 | `ports/neoforge-1.21.4/` | 1.0.64 |

## 规则

1. **不要再修改这八个目录下的任何文件**（除非用户明确要求解冻）。
2. 所有平台均已归档，没有活跃平台。
3. `ports/tools/verify-port.py` 以 `loli-build/` 为源本做一致性校验，这一点不变。
4. 归档平台保持现有发布资产不变。
5. 归档平台没有的后续新功能不再补做，除非用户要求解冻。

## 归档时的校验状态

```
python3 ports/tools/verify-port.py ports/forge-1.16.5   → ✅ 通过
python3 ports/tools/verify-port.py ports/fabric-1.20.1  → ✅ 通过
python3 ports/tools/verify-port.py ports/fabric-1.21.1  → ✅ 通过
python3 ports/tools/verify-port.py ports/fabric-1.21.4  → ✅ 通过
python3 ports/tools/verify-port.py ports/forge-1.21.1   → ✅ 通过
python3 ports/tools/verify-port.py ports/neoforge-1.21.1 → ✅ 通过
python3 ports/tools/verify-port.py ports/neoforge-1.21.4 → ✅ 通过
```
