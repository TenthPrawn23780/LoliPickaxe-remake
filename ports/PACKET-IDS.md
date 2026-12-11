# 网络包 id 表（协议兼容基线）

> 包 id 是 `ModNetwork.register()` 里 `i++` 的顺序，**跨所有平台必须完全一致**。
> 改一个包或插入新包时，只能在表尾追加，不能重排，否则 C/S 互相解析错乱。

| id | 包 | 方向 |
|---|---|---|
| 0 | `OpenPickaxeMenuPacket`  | C→S |
| 1 | `OpenBlacklistMenuPacket`  | C→S |
| 2 | `ChangePagePacket`  | C→S |
| 3 | `SetPagePacket`  | C→S |
| 4 | `SetLinkFacePacket`  | C→S |
| 5 | `SetSearchPacket`  | C→S |
| 6 | `MineFluidPacket`  | C→S |
| 7 | `FluidCountsPacket`  | S→C |
| 8 | `UnbindLinkPacket`  | C→S |
| 9 | `SpecialEntriesPacket`  | S→C |
| 10 | `MoveSpecialPacket`  | C→S |
| 11 | `PrioritizeSpecialPacket`  | C→S |
| 12 | `SpecialClickPacket`  | C→S |
| 13 | `StorageDeltaPacket`  | S→C |
| 14 | `SpecialDeltaPacket`  | S→C |
| 15 | `UltimateAttackPacket`  | C→S |
| 16 | `SpaceFoldingPacket`  | C→S |
| 17 | `UpdatePasswordPacket`  | C→S |
| 18 | `SetPotionsPacket`  | C→S |
| 19 | `UpdateCardUrlPacket`  | C→S |
| 20 | `UpdateLoliSettingsPacket`  | C→S |
| 21 | `UpdateEnchantmentsPacket`  | C→S |
| 22 | `KillFacingPacket`  | C→S |
| 23 | `ForceEntityCleanupPacket`  | C→S |
| 24 | `RefreshHeldItemPacket`  | C→S |
| 25 | `SetSmallLoliConfigPacket`  | C→S |
| 26 | `SetGlobalConfigPacket`  | C→S |
| 27 | `ClientEffectPacket`  | S→C |
| 28 | `StorageCountsPacket`  | S→C |
| 29 | `FlightSyncPacket`  | C→S |
| 30 | `LeftAreaAttackPacket`  | C→S |
| 31 | `ClearAllLolisPacket`  | C→S |
| 32 | `OpenUltimateStoragePacket`  | C→S |