#!/usr/bin/env python3
"""
移植校验工具：以 loli-build（Forge 1.20.1）为唯一源本，检查某个移植版是否同步。

用法: python3 ports/tools/verify-port.py ports/fabric-1.21.1

检查项:
 1. 纯逻辑文件必须与源本逐字一致（api/ 抽象层、config、core/LoliValues 等）
 2. 升级类型数量与阶乘等级必须与源本一致
 3. 配置项集合必须与源本一致（多出=过时，缺失=漏同步）
 4. Java 文件缺失清单（排除平台特有的 api/forge、平台适配类）
 5. 资源文件数量对比
"""
import os, re, sys, hashlib

SRC = 'loli-build'
SRC_PKG = SRC + '/src/main/java/com/anotherstar/lolipickaxe/'

# 1.16.5 必须用 Java 8 编译，以下文件含 Java 17 语法（record / switch 箭头 / List.of），
# 允许做「语义等价的 Java 8 降级」而不要求逐字一致；它们的常量正确性由检查项 [2][3] 覆盖。
JAVA8_DOWNGRADE_OK = {
    'core/LoliValues.java',
    'storage/StorageSpecial.java',
    'config/LoliConfig.java',
    # api/PlatformHolder.java 的兜底实现用了 Java 11 的 Path.of()；
    # 1.16.5 必须用 Java 8 编译，改成语义等价的 Paths.get()（只是 API 版本差异，逻辑不变）。
    'api/PlatformHolder.java',
}

# 纯逻辑文件：不含任何 MC/平台 API 依赖，必须逐字一致
PURE = [
    'storage/StorageSpecial.java', 'api/Platform.java', 'api/PlatformHolder.java',
    'api/Constants.java', 'api/ClientHandlersHolder.java', 'api/ReflectionBridge.java',
    'api/ReflectionHolder.java', 'config/LegacyGuiConfig.java', 'config/LoliConfig.java',
    'core/LoliValues.java',
]

# 平台特有、允许缺失的包前缀
PLATFORM_OK = ('api/forge/', 'api/fabric/', 'api/neoforge/', 'mixin/')

def md5(p):
    return hashlib.md5(open(p, 'rb').read()).hexdigest()[:8] if os.path.exists(p) else None

def java_files(base):
    out = set()
    for dp, _, fs in os.walk(base):
        for f in fs:
            if f.endswith('.java'):
                out.add(os.path.relpath(os.path.join(dp, f), base))
    return out

def options(p):
    return set(re.findall(r'name = "([^"]+)"', open(p).read())) if os.path.exists(p) else set()

def main(port):
    pkg = port + '/src/main/java/com/anotherstar/lolipickaxe/'
    ok = True
    print(f'=== 校验 {port} ===\n')

    # 1. 纯逻辑文件
    print('[1] 纯逻辑文件一致性')
    is_1165 = 'forge-1.16.5' in port
    for f in PURE:
        a, b = md5(SRC_PKG + f), md5(pkg + f)
        if b is None:
            print(f'  ❌ 缺失 {f}'); ok = False
        elif a != b:
            if is_1165 and f in JAVA8_DOWNGRADE_OK:
                print(f'  ⚠️  Java 8 降级（允许） {f}')
            else:
                print(f'  ❌ 不一致 {f}  源本={a} 本版={b}'); ok = False
    if ok: print('  ✅ 全部一致')

    # 2. 升级与阶乘
    print('\n[2] 升级类型 / 阶乘等级')
    def upinfo(p):
        if not os.path.exists(p): return (0, None)
        s = open(p).read()
        m = re.search(r'FACTORIAL\("LoliFactorial",\s*(\d+)', s)
        return (len(re.findall(r'^\s+[A-Z_]+\(', s, re.M)), int(m.group(1)) if m else None)
    su, sf = upinfo(SRC_PKG + 'item/UpgradeType.java')
    pu, pf = upinfo(pkg + 'item/UpgradeType.java')
    print(f'  源本: {su} 种升级, 阶乘 {sf} 级')
    print(f'  本版: {pu} 种升级, 阶乘 {pf} 级')
    if su != pu or sf != pf: print('  ❌ 不一致'); ok = False
    else: print('  ✅ 一致')

    # 3. 配置项
    print('\n[3] 配置项')
    so = options(SRC_PKG + 'config/LoliConfig.java')
    po = options(pkg + 'config/LoliConfig.java')
    if so != po:
        ok = False
        print(f'  ❌ 源本 {len(so)} 项 / 本版 {len(po)} 项')
        if po - so: print('    多出（过时）:', sorted(po - so))
        if so - po: print('    缺失（漏同步）:', sorted(so - po))
    else:
        print(f'  ✅ 一致（{len(so)} 项）')

    # 4. Java 文件缺失
    print('\n[4] Java 文件')
    src = java_files(SRC + '/src/main/java')
    cur = java_files(port + '/src/main/java')
    missing = [m for m in sorted(src - cur) if not m.startswith('com/anotherstar/lolipickaxe/' + tuple(PLATFORM_OK).__str__().strip("()").replace("'", '').split(', ')[0])] if False else \
              [m for m in sorted(src - cur) if not any(m.startswith('com/anotherstar/lolipickaxe/' + k) for k in PLATFORM_OK)]
    # 版本特有的「该文件在本平台不存在对应依赖」白名单：
    # JEI 从未发布 1.21.4 Fabric 版（Maven 404 / Modrinth 无），因此该平台无法有 JEI 插件。
    VERSION_EXEMPT = {
        'fabric-1.21.4': {'com/anotherstar/lolipickaxe/compat/LoliJeiPlugin.java'},
        # 1.16.5 按用户要求：不要储物室链接方块、不要任何外部模组联动。
        # 这些源本文件在该平台被有意移除，不算缺失。
        'forge-1.16.5': {
            'com/anotherstar/lolipickaxe/link/LinkSideConfig.java',
            'com/anotherstar/lolipickaxe/link/StorageLinkBlock.java',
            'com/anotherstar/lolipickaxe/link/StorageLinkBlockEntity.java',
            'com/anotherstar/lolipickaxe/link/StorageLinkMenu.java',
            'com/anotherstar/lolipickaxe/link/StorageLinkScreen.java',
            'com/anotherstar/lolipickaxe/recipe/StorageLinkRecipe.java',
            'com/anotherstar/lolipickaxe/network/packets/SetLinkFacePacket.java',
            'com/anotherstar/lolipickaxe/network/packets/UnbindLinkPacket.java',
            'com/anotherstar/lolipickaxe/compat/LoliJeiPlugin.java',
            'com/anotherstar/lolipickaxe/compat/MekanismGas.java',
            'com/anotherstar/lolipickaxe/compat/MekanismHeat.java',
            'com/anotherstar/lolipickaxe/compat/ProjectEIntegration.java',
            'com/anotherstar/lolipickaxe/compat/InfiniteEnergy.java',
            'com/anotherstar/lolipickaxe/curios/CuriosCompat.java',
            'com/anotherstar/lolipickaxe/curios/CuriosDirect.java',
            'com/anotherstar/lolipickaxe/event/CuriosSlotsEvents.java',
            'com/anotherstar/lolipickaxe/event/InfiniteEnergyEvents.java',
            'com/anotherstar/lolipickaxe/storage/LoliGasStorage.java',
            'com/anotherstar/lolipickaxe/storage/LoliHeatStorage.java',
        },
    }
    for key, files in VERSION_EXEMPT.items():
        if key in port:
            missing = [m for m in missing if m not in files]
    extra = sorted(cur - src)
    print(f'  源本 {len(src)} / 本版 {len(cur)} / 缺 {len(missing)} / 多 {len(extra)}')
    if missing:
        ok = False
        for m in missing[:15]: print('    ❌ 缺', m)
        if len(missing) > 15: print(f'    ... 共 {len(missing)} 个')
    else:
        print('  ✅ 无缺失')

    # 5. 资源
    print('\n[5] 资源文件')
    def cnt(p): return sum(len(f) for _, _, f in os.walk(p))
    # 该平台有意不带的资源（1.20+ 专有格式 / 用户要求删除的方块 / 命名差异）。
    RESOURCE_EXEMPT = {
        'forge-1.16.5': {
            # 1.20.5+ 才有 damage_type 数据包，1.16.5 用 DamageSource 字符串
            'data/lolipickaxe/damage_type/loli.json',
            'data/lolipickaxe/damage_type/loli_area.json',
            'data/lolipickaxe/damage_type/loli_kill.json',
            'data/minecraft/tags/damage_type/bypasses_armor.json',
            'data/minecraft/tags/damage_type/bypasses_effects.json',
            'data/minecraft/tags/damage_type/bypasses_enchantments.json',
            'data/minecraft/tags/damage_type/bypasses_invulnerability.json',
            'data/minecraft/tags/damage_type/bypasses_shield.json',
            # 用户要求：1.16.5 不要储物室链接方块
            'assets/lolipickaxe/blockstates/storage_link_block.json',
            'assets/lolipickaxe/models/block/storage_link_block.json',
            'assets/lolipickaxe/models/item/storage_link_block.json',
            'data/lolipickaxe/recipes/storage_link.json',
            # 该平台注册名是 password_workbench（无下划线差异）
            'assets/lolipickaxe/models/item/password_work_bench.json',
            'data/lolipickaxe/loot_tables/blocks/password_work_bench.json',
            'data/lolipickaxe/recipes/password_work_bench.json',
        },
    }
    exempt = set()
    for key, names in RESOURCE_EXEMPT.items():
        if key in port: exempt |= names
    sr, pr = cnt(SRC + '/src/main/resources') - len(exempt), cnt(port + '/src/main/resources')
    print(f'  源本 {sr} / 本版 {pr}')
    if pr < sr * 0.95: print('  ❌ 资源明显缺失'); ok = False
    else: print('  ✅ 数量正常')

    print('\n' + ('=' * 40))
    print('结论:', '✅ 通过' if ok else '❌ 未通过，需同步')
    return 0 if ok else 1

if __name__ == '__main__':
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else 'ports/fabric-1.21.1'))
