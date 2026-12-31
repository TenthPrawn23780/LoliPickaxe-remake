#!/usr/bin/env python3
"""
移植校验工具：以 loli-build（Forge 1.20.1）为唯一源本，检查某个移植版是否同步。

用法: python3 tools/verify-port.py platforms/fabric-1.21.1

检查项:
 1. 纯逻辑文件必须与源本逐字一致（api/ 抽象层、config、core/LoliValues 等）
 2. 升级类型数量与阶乘等级必须与源本一致
 3. 配置项集合必须与源本一致（多出=过时，缺失=漏同步）
 4. Java 文件缺失清单（排除平台特有的 api/forge、平台适配类）
 5. 资源文件数量对比
"""
import os, re, sys, hashlib

SRC = 'platforms/forge-1.20.1'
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
    TRANSFORMER_EXEMPT = {
        'com/anotherstar/lolipickaxe/core/LoliAsmPatcher.java',
        'com/anotherstar/lolipickaxe/core/LoliTransformHooks.java',
        'com/anotherstar/lolipickaxe/core/LoliTransformerService.java',
    }
    VERSION_EXEMPT = {
        'fabric-1.20.1': set(TRANSFORMER_EXEMPT),
        'fabric-1.21.1': set(TRANSFORMER_EXEMPT),
        'fabric-1.21.4': {'com/anotherstar/lolipickaxe/compat/LoliJeiPlugin.java'} | TRANSFORMER_EXEMPT,
        # 1.16.5 按用户要求：不要储物室链接方块、不要任何外部模组联动。
        # 这些源本文件在该平台被有意移除，不算缺失。
        'forge-1.16.5': set(TRANSFORMER_EXEMPT) | {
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

    # 3.6 防回归：完全体攻击强制掉落 + 跳过死亡动画
    print('\n[3.6] 完全体强制掉落')
    aa = pkg + 'combat/AbsoluteAttack.java'
    fl = pkg + 'combat/ForcedLootDrop.java'
    if os.path.exists(aa) and os.path.exists(fl):
        aas = open(aa).read(); fls = open(fl).read()
        if 'ForcedLootDrop' not in aas or 'dropAllDeathLoot' not in fls or 'forceDeathFields' not in aas:
            print('  ❌ 完全体攻击未挂钩强制掉落/跳过死亡动画')
            ok = False
        else:
            print('  ✅ 完全体攻击强制掉落（含抢夺）+ 跳过死亡动画')
    else:
        print('  ❌ 缺少 ForcedLootDrop 工具类')
        ok = False

    # 3.7 防回归：syncFortune 必须捕获异常，避免中断 onPlayerTick 导致 buff 不续期
    print('\n[3.7] syncFortune 异常保护')
    af = pkg + 'event/AttributeEvents.java'
    if os.path.exists(af):
        afs = open(af).read()
        idx = afs.find('void syncFortune(')
        seg = afs[idx:idx+1800] if idx>=0 else ''
        if 'try {' not in seg or 'catch (Throwable' not in seg:
            print('  ❌ syncFortune 未捕获异常，注册表不可用时会中断 onPlayerTick 导致 buff 不续期')
            ok = False
        else:
            print('  ✅ syncFortune 有异常保护，不会中断 tick')

    # 3.8 防回归：清负面统一走配置、效果归属不互相清、duration 下限
    print('\n[3.8] buff 配置与归属')
    import glob as _g38
    evf = None
    for ef in _g38.glob(pkg + 'event/*.java'):
        if 'private static void applyBuffs' in open(ef).read(): evf = ef; break
    if evf:
        es = open(evf).read()
        bad38 = False
        if 'isProtected(player)' in es and 'isProtected(player) && LoliConfig.debuffImmunity' not in es:
            print('  ❌ isProtected 清负面未受 debuffImmunity 配置控制')
            bad38 = True
        if 'stillBuffed' not in es:
            print('  ❌ 状态升级/配置药水两个集合仍互相清除同一效果')
            bad38 = True
        if 'Math.max(20, LoliConfig.EFFECT_DURATION)' not in es:
            print('  ❌ EFFECT_DURATION 下限未钳到 20')
            bad38 = True
        if bad38: ok = False
        else: print('  ✅ 清负面走配置 + 效果归属互斥 + duration 下限20')
    # 3.9 防回归：buff 不依赖 canUse 过滤 + refreshEffect 强制续期
    print('\n[3.9] buff 续期与持有判定')
    import glob as _g39
    evfiles = _g39.glob(pkg + 'event/*.java')
    ab = None; rf = None
    for ef in evfiles:
        es = open(ef).read()
        if 'private static void applyBuffs' in es: ab = es
        if 'void refreshEffect' in es: rf = es
    if ab and 'findPickaxes(player)' in ab:
        print('  ✅ buff 按持有判定（不依赖 canUse 过滤）')
    else:
        print('  ❌ buff 仍依赖 bags/canUse，主手持满级萝莉可能被过滤导致无 buff')
        ok = False
    if rf and 'getDuration() == duration' not in rf:
        print('  ✅ refreshEffect 无条件续期')
    else:
        print('  ❌ refreshEffect 的 duration 相等 early return 会导致 buff 不续期')
        ok = False

    # 4.0 防回归：CHUNK_LOAD 回调不得同步遍历方块实体（间歇性进不去地图根因）
    print('\n[4.0] 区块加载不阻塞')
    cr = pkg + 'event/CreatorRecallEvents.java'
    if os.path.exists(cr):
        crs = open(cr).read()
        # 只有 fabric 平台用 ServerChunkEvents.CHUNK_LOAD 同步回调，必须延迟队列；
        # Forge/NeoForge 用原生 ChunkEvent.Load，语义安全，不检查。
        is_fabric = 'fabric-' in port
        if 'onChunkLoad' not in crs and 'PENDING_CHUNKS' not in crs and 'SCANNED_CHUNKS' not in crs:
            print('  ✅ 容器检测已彻底移除（区块加载不再扫描方块实体）')
        elif is_fabric:
            idx = crs.find('public static void onChunkLoad')
            seg = crs[idx:idx+400] if idx >= 0 else ''
            if 'getBlockEntities()' in seg or 'PENDING_CHUNKS' not in crs:
                print('  ❌ CHUNK_LOAD 仍同步遍历方块实体，会间歇性卡死进地图')
                ok = False
            else:
                print('  ✅ CHUNK_LOAD 只入队，容器扫描延迟到 tick')
        else:
            print('  ✅ 原生 ChunkEvent.Load（无需延迟队列）')

    # 4.1 防回归：不得残留陈旧的 item.LoliPickaxeLevels（缺氪金满级修复，导致 buff 失效）
    print('\n[4.1] 等级工具类统一到 core')
    oldlv = pkg + 'item/LoliPickaxeLevels.java'
    if os.path.exists(oldlv):
        print('  ❌ 残留陈旧 item/LoliPickaxeLevels.java，氪金萝莉 buff 会读成 0')
        ok = False
    import glob as _g41
    stale = [f for f in _g41.glob(pkg + '**/*.java', recursive=True)
             if 'item.LoliPickaxeLevels' in open(f).read()]
    if stale:
        print('  ❌ 仍有文件引用 item.LoliPickaxeLevels：' + os.path.basename(stale[0]))
        ok = False
    if not os.path.exists(oldlv) and not stale:
        print('  ✅ 等级工具类统一到 core（氪金萝莉恒满级生效）')

    # 4.2 防回归：无限能量必须阶乘≥4门槛 + 无重复 tick 调用
    print('\n[4.2] 无限能量门槛 + tick 去重')
    # 能量能力：Forge/NeoForge 平台的 InfiniteEnergy 必须有 active() 门槛
    ie = pkg + 'compat/InfiniteEnergy.java'
    if os.path.exists(ie):
        ies = open(ie).read()
        iee = pkg + 'event/InfiniteEnergyEvents.java'
        iees = open(iee).read() if os.path.exists(iee) else ''
        direct = 'Factorial.level(stack) >= 4' in ies and 'active()' in ies
        via_events = 'Factorial.level(stack) >= 4' in iees
        if direct or via_events:
            print('  ✅ 无限能量有阶乘≥4门槛')
        elif 'return null' in ies and 'Integer.MAX_VALUE' not in ies:
            print('  ✅ Fabric 无能量能力（降级）')
        else:
            print('  ❌ 无限能量缺少阶乘≥4门槛，无阶乘也能无限 FE')
            ok = False
    ce = pkg + 'event/CommonEvents.java'
    if os.path.exists(ce):
        ces = open(ce).read()
        lp = pkg + 'LoliPickaxe.java'
        lps = open(lp).read() if os.path.exists(lp) else ''
        # AbsoluteAttack 重复：CommonEvents 直接调 combat.AbsoluteAttack.tick 且 LoliPickaxe 又 register 了 AbsoluteAttackTickEvent
        dup_abs = 'combat.AbsoluteAttack.tick(server)' in ces and 'AbsoluteAttackTickEvent.register' in lps
        dup_kill = sum(1 for ln in ces.splitlines() if 'tickKillQueue()' in ln and not ln.strip().startswith('//')) > 1
        if dup_kill or dup_abs:
            print('  ❌ CommonEvents 存在重复 tick 调用（tickKillQueue/AbsoluteAttack），造成卡顿')
            ok = False
        else:
            print('  ✅ tick 调用无重复')

    # 4.3 防回归：堆叠公式精确 + 页码安全上限（防止按页号补齐 OOM / 网络位数错配）
    print('\n[4.3] 堆叠公式精确 + 页码安全上限')
    fac = pkg + 'core/Factorial.java'
    st2 = pkg + 'storage/PagedPickaxeStorage.java'
    fs = open(fac).read() if os.path.exists(fac) else ''
    ss2 = open(st2).read() if os.path.exists(st2) else ''
    bad43 = False
    if 'stackLimitBig' not in fs or 'pagesBig' not in fs:
        print('  ❌ Factorial 缺少精确的 BigDecimal 堆叠/页数公式')
        bad43 = True
    # 页码物理上限必须是安全值（10000），否则 saveVirtual 按页补齐会 OOM 卡死
    import re as _re43
    m = _re43.search(r'MAX_PAGE\s*=\s*(\d+)', ss2)
    if not m or int(m.group(1)) > 10000:
        print('  ❌ MAX_PAGE 超过 10000：按页补齐 PageList 会分配上亿 CompoundTag 导致卡死/OOM')
        bad43 = True
    # 补齐循环必须有 MAX_PAGE 硬上限
    if 'list.size() <= MAX_PAGE' not in ss2:
        print('  ❌ PageList 补齐循环缺少 MAX_PAGE 兜底')
        bad43 = True
    # 网络 COUNT_UTF 必须 > MAX_COUNT 位数（20001），否则编码越界
    import glob as _glob43
    pkts = _glob43.glob(pkg + 'network/packets/*.java')
    for pf in pkts:
        ps = open(pf).read()
        cm = _re43.search(r'COUNT_UTF\s*=\s*(\d+)', ps)
        if cm and int(cm.group(1)) < 20001:
            print(f'  ❌ {os.path.basename(pf)} 的 COUNT_UTF < 20001，数量字符串会被截断')
            bad43 = True
            break
    if bad43:
        ok = False
    else:
        print('  ✅ 堆叠公式精确 + 页码安全上限(10000) + 补齐兜底 + 网络位数充足')

    # 4.4 防回归：氪金萝莉恒满级 + 储物室 B 方案（页数/堆叠真实受限）
    print('\n[4.4] 氪金萝莉满级 + 储物室上限')
    lv = pkg + 'core/LoliPickaxeLevels.java'
    if os.path.exists(lv) and 'LoliPickaxeItem) return type.maxLevel' not in open(lv).read():
        print('  ❌ 氪金萝莉未恒满级，主手持氪金萝莉时加成会消失')
        ok = False
    else:
        print('  ✅ 氪金萝莉恒满级')
    st = pkg + 'storage/PagedPickaxeStorage.java'
    if os.path.exists(st):
        ss = open(st).read()
        if 'stackCap' not in ss or 'return false;' not in ss[ss.find('unlimitedPages'):ss.find('unlimitedPages')+250]:
            print('  ❌ 储物室未按 B 方案限制页数/堆叠上限')
            ok = False
        else:
            print('  ✅ 储物室页数/堆叠上限受限')

    # 4.5 防回归：萝莉镐必须耐久无限（覆盖 hurtEnemy/mineBlock 杜绝损耗）
    spi = pkg + 'item/SmallLoliPickaxeItem.java'
    if os.path.exists(spi):
        ss = open(spi).read()
        has_dmg = ('hurtEnemy' in ss and 'mineBlock' in ss) or ('hitEntity' in ss and 'onBlockDestroyed' in ss)
        print('\n[4.5] 萝莉镐耐久无限')
        if not has_dmg:
            print('  ❌ 萝莉镐未覆盖 hurtEnemy/mineBlock，挖方块/打生物会损耗耐久直至消失')
            ok = False
        else:
            print('  ✅ 萝莉镐覆盖 hurtEnemy/mineBlock，耐久无限')
        # 1.21.x 还需 UNBREAKABLE 组件
        if '1.21.' in port:
            mi = pkg + 'registry/ModItems.java'
            ms = open(mi).read() if os.path.exists(mi) else ''
            if 'UNBREAKABLE' not in ms:
                print('  ❌ 1.21.x 萝莉镐缺少 UNBREAKABLE 组件')
                ok = False
            else:
                print('  ✅ 1.21.x 萝莉镐带 UNBREAKABLE 组件')

    # 5. 防回归：叠合配方必须按格子判定（每格一个材料即可），不检测堆叠数量
    print('\n[5] 叠合配方按格子判定')
    mr = pkg + 'recipe/ModRecipes.java'
    if os.path.exists(mr):
        ms = open(mr).read()
        # 定位 SuperpositionRecipe 的 scan 方法区域
        si = ms.find('SuperpositionRecipe')
        seg = ms[si:] if si >= 0 else ''
        has3x3 = ('width() == 3 && inv.height() == 3' in seg) or ('getWidth() == 3 && inv.getHeight() == 3' in seg)
        if '按格子判定' not in seg or 'count += s.getCount()' in seg or not has3x3:
            print('  ❌ 叠合配方必须按格子判定、不检测数量、且限定 3×3 工作台')
            ok = False
        else:
            print('  ✅ 叠合配方按格子判定、不检测数量、限定 3×3')
    else:
        print('  ⚠️ 无 ModRecipes.java，跳过')

    # 6. 防回归检查（1.21.x 平台）
    if '1.21.' in port:
        print('\n[6] 防回归检查')
        import json as _json
        mixin_dir = pkg + 'mixin'
        cfg_path = port + '/src/main/resources/lolipickaxe.mixins.json'
        listed = set()
        if os.path.exists(cfg_path):
            cfg = _json.load(open(cfg_path))
            for k in ('mixins', 'client', 'server'):
                listed |= set(cfg.get(k, []))
        extra_mixin = []
        for dp, _, fs in os.walk(mixin_dir):
            for f in fs:
                if not f.endswith('.java'): continue
                rel = os.path.relpath(os.path.join(dp, f), mixin_dir)[:-5].replace(os.sep, '.')
                if rel not in listed:
                    extra_mixin.append(rel)
        if extra_mixin:
            print('  ❌ mixin 包内有未列入配置的类（会触发 IllegalClassLoadError）:', sorted(extra_mixin))
            ok = False
        else:
            print('  ✅ mixin 包内类全部已列入配置')
        # 储物数据必须走文件仓库，不能从物品 NBT 直接读写
        pgs = pkg + 'storage/PagedPickaxeStorage.java'
        if os.path.exists(pgs):
            s = open(pgs).read()
            if 'ItemDataHolder.get().tag(pickaxe)' in s or 'ItemDataHolder.get().editableTag(pickaxe)' in s:
                print('  ❌ PagedPickaxeStorage 仍在直接读写物品 NBT（储物数据应走 store(pickaxe) 文件仓库）')
                ok = False
            else:
                print('  ✅ 储物数据统一走文件仓库')
        # 丢出回收不能手写 -2/-1 容器号包（1.21.1 会把 -1 当背包格导致客户端越界退出）
        pdm = pkg + 'mixin/PlayerDropMixin.java'
        if os.path.exists(pdm):
            s = open(pdm).read()
            if 'ClientboundContainerSetSlotPacket' in s and 'broadcastFullState' not in s:
                print('  ❌ PlayerDropMixin 仍手写容器包，未使用 broadcastFullState()')
                ok = False
            else:
                print('  ✅ 丢出回收使用原版整份状态同步')
        # 1.21.4 的 ToolMaterial 附魔值必须为正（Enchantable 组件不接受 0）
        if '1.21.4' in port:
            lt = pkg + 'item/LoliTier.java'
            if os.path.exists(lt):
                s = open(lt).read()
                m = re.search(r'new\s+ToolMaterial\s*\(([^;]*?)\)\s*;', s, re.S)
                if m:
                    args = [a.strip() for a in m.group(1).split(',')]
                    # 第 5 个参数是 enchantmentValue
                    if len(args) >= 5 and re.fullmatch(r'0+', args[4]):
                        print('  ❌ LoliTier 的 ToolMaterial 附魔值为 0（1.21.4 Enchantable 要求正数，会启动崩溃）')
                        ok = False
                    else:
                        print('  ✅ ToolMaterial 附魔值为正数')
        # 1.21.4 的 Item 构造器要求 Properties 已 setId，且 AddonItem 不能自建无 id 的 Properties
        if '1.21.4' in port:
            ai = pkg + 'item/AddonItem.java'
            if os.path.exists(ai):
                s = open(ai).read()
                if 'super(new Item.Properties()' in s or 'AddonItem(UpgradeType type, Item.Properties props)' not in s:
                    print('  ❌ 1.21.4 的 AddonItem 未接收已 setId 的 Properties（会触发 Item id not set）')
                    ok = False
                else:
                    print('  ✅ AddonItem 使用外部传入的 Properties')
            if 'fabric-1.21.4' in port:
                mi = pkg + 'registry/ModItems.java'
                if os.path.exists(mi):
                    s = open(mi).read()
                    mb = pkg + 'registry/ModBlocks.java'
                    sb = open(mb).read() if os.path.exists(mb) else ''
                    if 'setId(' not in s or 'setId(' not in sb:
                        print('  ❌ Fabric 1.21.4 的 ModItems/ModBlocks 未给 Item.Properties 设置注册 id（会触发 Item id not set）')
                        ok = False
                    else:
                        print('  ✅ Fabric 1.21.4 物品已设置注册 id')
        # 1.21.4 的配方 ingredient 必须是字符串 id / #tag，1.21.1 及以下必须是 {"item":...} 对象。
        # 用错格式会让所有配方解析失败、一个都不显示（严重 bug）。
        import json as _json
        recipe_dir = None
        for cand in ('data/lolipickaxe/recipe', 'data/lolipickaxe/recipes'):
            if os.path.isdir(port + '/src/main/resources/' + cand):
                recipe_dir = port + '/src/main/resources/' + cand
                break
        if recipe_dir:
            bad_fmt = []
            for f in os.listdir(recipe_dir):
                if not f.endswith('.json'): continue
                j = _json.load(open(os.path.join(recipe_dir, f)))
                for v in list((j.get('key') or {}).values()) + list(j.get('ingredients') or []):
                    if '1.21.4' in port:
                        # 1.21.4：字符串格式
                        if isinstance(v, dict): bad_fmt.append(f)
                    else:
                        # 1.21.1 及以下 / 1.20.x / 1.16.5：对象格式
                        if isinstance(v, str): bad_fmt.append(f)
            if bad_fmt:
                print('  ❌ 配方 ingredient 格式错误（1.21.4 须字符串，其余须对象）:', sorted(set(bad_fmt)))
                ok = False
            else:
                print('  ✅ 配方 ingredient 格式正确')

        # 1.21.4 的自定义配方（special recipe）必须继承 CustomRecipe，且 JSON 必须带 category 字段。
        # 1.21.4 移除了 SimpleCraftingRecipeSerializer，改用 CustomRecipe.Serializer；
        # 只 implements CraftingRecipe + JSON 缺 category 会让配方全部失效（材料只有一级、无法升级、无法合成氪金萝莉）。
        if '1.21.4' in port:
            mr = pkg + 'recipe/ModRecipes.java'
            if os.path.exists(mr):
                s = open(mr).read()
                bad_cls = []
                for cls in ('SmallLoliUpgradeRecipe', 'LoliPickaxeUpgradeRecipe', 'SuperpositionRecipe'):
                    if not re.search(r'class\s+' + cls + r'\s+extends\s+CustomRecipe', s):
                        bad_cls.append(cls)
                if bad_cls:
                    print('  ❌ 1.21.4 自定义配方未继承 CustomRecipe:', bad_cls)
                    ok = False
                else:
                    print('  ✅ 1.21.4 自定义配方继承 CustomRecipe')
            rd = None
            for cand in ('data/lolipickaxe/recipe', 'data/lolipickaxe/recipes'):
                if os.path.isdir(port + '/src/main/resources/' + cand):
                    rd = port + '/src/main/resources/' + cand
                    break
            if rd:
                import json as _json2
                no_cat = []
                for f in ('small_loli_pickaxe_up', 'loli_pickaxe', 'loli_superposition', 'storage_link'):
                    p = os.path.join(rd, f + '.json')
                    if os.path.exists(p) and 'category' not in _json2.load(open(p)):
                        no_cat.append(f)
                if no_cat:
                    print('  ❌ 1.21.4 自定义配方 JSON 缺少 category:', no_cat)
                    ok = False
                else:
                    print('  ✅ 1.21.4 自定义配方 JSON 带 category')

        # 所有界面都必须覆盖 renderBackground，避免 1.21 默认实现的模糊/遮罩盖住内容
        missing_bg = []
        client_dir = pkg + 'client'
        for dp, _, fs in os.walk(client_dir):
            for f in fs:
                if not f.endswith('.java'): continue
                s = open(os.path.join(dp, f)).read()
                if re.search(r'class\s+\w+.*extends\s+(Screen|AbstractContainerScreen|LegacyScreen|LegacyDualListScreen)\b', s):
                    # 每个类单独检查（简化：同一文件里每个 Screen 子类都应有 renderBackground）
                    classes = re.findall(r'class\s+(\w+)[^{]*extends\s+(?:Screen|AbstractContainerScreen|LegacyScreen|LegacyDualListScreen)[^{]*\{', s)
                    for cname in classes:
                        # 取该类到下一个 class 之间的代码
                        m = re.search(r'class\s+' + re.escape(cname) + r'[^{]*\{(.*?)(?=\n\s*(?:public\s+|private\s+|static\s+|abstract\s+)?class\s+|\Z)', s, re.S)
                        body = m.group(1) if m else ''
                        if 'renderBackground(' not in body and cname not in ('LockedScreen',):
                            # 若父类已覆盖（LegacyScreen / LegacyDualListScreen），可继承
                            parent = re.search(r'class\s+' + re.escape(cname) + r'[^{]*extends\s+(\w+)', s)
                            pname = parent.group(1) if parent else ''
                            if pname in ('LegacyScreen', 'LegacyDualListScreen'):
                                continue
                            missing_bg.append(f + ':' + cname)
        if missing_bg:
            print('  ❌ 未覆盖 renderBackground 的界面:', missing_bg)
            ok = False
        else:
            print('  ✅ 所有界面均覆盖 renderBackground')

    # 6 本次修复回归：创造栏绑定 / 丢出召回 / 白板挖掘 / Fabric 死亡不掉落 / Curios 诅咒免疫
    print('\n[6] 创造栏绑定 / 召回 / 白板挖掘 / 死亡不掉落 / Curios 诅咒免疫')
    bad6 = []
    facp = pkg + 'core/Factorial.java'
    facs = open(facp).read() if os.path.exists(facp) else ''
    if 'if (stack.getItem() instanceof LoliPickaxeItem) return;' in facs:
        bad6.append('Factorial 仍跳过氪金萝莉制作者绑定')
    lp = pkg + 'item/LoliPickaxeItem.java'
    lps = open(lp).read() if os.path.exists(lp) else ''
    if 'Factorial.claim' not in lps:
        bad6.append('氪金萝莉 inventoryTick 未绑定制作者')
    crp = pkg + 'event/CreatorRecallEvents.java'
    if os.path.exists(crp):
        crs = open(crp).read()
        if 'onItemJoin' in crs and 'HIGHEST' not in crs:
            bad6.append('CreatorRecallEvents.onItemJoin 未设最高优先级')
    if 'fabric-' in port:
        lmp = pkg + 'event/LegacyMiningEvents.java'
        lms = open(lmp).read() if os.path.exists(lmp) else ''
        if 'PlayerBlockBreakEvents.BEFORE' in lms and ('UpgradeType.IRON' not in lms or 'Factorial.level' not in lms):
            bad6.append('Fabric BEFORE 未按铁升级/阶乘门槛放行普通方块')
        pmp = pkg + 'mixin/PlayerMixin.java'
        pms = open(pmp).read() if os.path.exists(pmp) else ''
        if 'DropCapture.DROPS' not in pms:
            bad6.append('Fabric Player.drop 未捕获死亡掉落')
        dgp = pkg + 'event/DropGuardEvents.java'
        dgs = open(dgp).read() if os.path.exists(dgp) else ''
        if 'Factorial.level(stack) >= 4' not in dgs:
            bad6.append('Fabric 死亡不掉落门槛不是 >=4')
    if 'platforms/forge-1.20.1' in port:
        cdp = pkg + 'curios/CuriosDirect.java'
        cds = open(cdp).read() if os.path.exists(cdp) else ''
        if 'CurioUnequipEvent' not in cds:
            bad6.append('Curios 未处理 CurioUnequipEvent（绑定诅咒免疫无效）')
        mjp = port.rstrip('/') + '/src/main/resources/lolipickaxe.mixins.json'
        if os.path.exists(mjp) and 'CuriosArmorSlotMixin' not in open(mjp).read():
            bad6.append('Curios 盔甲槽 Mixin 未注册')
        cm = pkg + 'mixin/CuriosArmorSlotMixin.java'
        if not os.path.exists(cm):
            bad6.append('缺少 CuriosArmorSlotMixin')
    # 所有平台：Mixin 注入失败不得致命（默认 require 必须为 0）
    mjp = port.rstrip('/') + '/src/main/resources/lolipickaxe.mixins.json'
    if os.path.exists(mjp) and '"defaultRequire": 0' not in open(mjp).read():
        bad6.append('mixin defaultRequire 不是 0（注入失败会崩溃）')
    if 'platforms/forge-1.20.1' in port:
        cmp = pkg + 'mixin/CuriosArmorSlotMixin.java'
        if os.path.exists(cmp):
            cms = open(cmp).read()
            if 'm_8010_' not in cms or 'remap = false' not in cms or 'require = 0' not in cms:
                bad6.append('CuriosArmorSlotMixin 未使用 SRG 名/remap=false/require=0')
    # 可选模组（Curios/JEI/Mekanism/ProjectE）不得写成硬前置
    fmp = port.rstrip('/') + '/src/main/resources/fabric.mod.json'
    if os.path.exists(fmp):
        try:
            import json as _j6
            fj = _j6.load(open(fmp))
            for dep in ('curios', 'jei', 'mekanism', 'projecte'):
                if dep in fj.get('depends', {}):
                    bad6.append(f'fabric.mod.json 把可选模组 {dep} 列为硬依赖')
        except Exception:
            pass
    for tp in (port.rstrip('/') + '/src/main/resources/META-INF/mods.toml',
               port.rstrip('/') + '/src/main/resources/META-INF/neoforge.mods.toml'):
        if os.path.exists(tp):
            import re as _re6
            ts = open(tp).read()
            for block in ts.split('[[dependencies.lolipickaxe]]')[1:]:
                if 'mandatory=true' in block or 'type="required"' in block:
                    m = _re6.search(r'modId\s*=\s*"([^"]+)"', block)
                    if m and m.group(1) in ('curios', 'jei', 'mekanism', 'projecte'):
                        bad6.append(f'{os.path.basename(tp)} 把可选模组 {m.group(1)} 列为硬依赖')

    if bad6:
        print('  ❌ ' + '；'.join(bad6))
        ok = False
    else:
        print('  ✅ 创造栏绑定/召回/白板挖掘/死亡不掉落/Curios诅咒免疫 检查通过')

    # 7 需求门槛：无限能量（储物室格/能力）与瞬间挖掘
    print('\n[7] 需求门槛：无限能量 / 瞬间挖掘')
    bad7 = []
    mp = pkg + 'menu/LoliPickaxeMenu.java'
    ms = open(mp).read() if os.path.exists(mp) else ''
    if 'energyUnlocked' not in ms or 'FACTORIAL.maxLevel' not in ms:
        bad7.append('储物室能量∞FE格未按阶乘满级门槛显示')
    mng = pkg + 'event/MiningEvents.java'
    mns = open(mng).read() if os.path.exists(mng) else ''
    if 'UpgradeType.IRON' not in mns or 'Factorial.level(stack) <= 0' not in mns:
        bad7.append('瞬间挖掘未要求铁升级/阶乘集合')
    if 'fabric-' in port:
        lm = pkg + 'event/LegacyMiningEvents.java'
        lms = open(lm).read() if os.path.exists(lm) else ''
        if 'UpgradeType.IRON' not in lms:
            bad7.append('Fabric BEFORE 未按铁/阶乘门槛放行普通方块')
    ie = pkg + 'compat/InfiniteEnergy.java'
    ies = open(ie).read() if os.path.exists(ie) else ''
    if 'LazyOptional' in ies and 'if (!active())' not in ies:
        bad7.append('Forge 无限能量能力在未达阶乘4时仍暴露')
    if 'RegisterCapabilitiesEvent' in ies and 'return null;' not in ies:
        bad7.append('NeoForge 无限能量能力在未达阶乘4时仍暴露')
    if 'fabric-1.20.1' in port:
        fp = pkg + 'fabric/FabricItemCapabilities.java'
        fps = open(fp).read() if os.path.exists(fp) else ''
        if 'Factorial.level(stack) < 4' not in fps:
            bad7.append('Fabric 1.20.1 无限能量未按阶乘4门槛')
    ien = pkg + 'event/InfiniteEnergyEvents.java'
    if os.path.exists(ien):
        iens = open(ien).read()
        if 'SmallLoliPickaxeItem' not in iens or 'Factorial.level(stack) >= 4' not in iens:
            bad7.append('无限能量充能未要求阶乘4')
    if bad7:
        print('  ❌ ' + '；'.join(bad7))
        ok = False
    else:
        print('  ✅ 无限能量格/能力与瞬间挖掘门槛检查通过')

    # 8 指定平台修复：1.21.x 注册表存盘、掉落物补回、删除容器检测、附魔数据包化
    print('\n[8] 指定平台修复：注册表存盘 / 掉落物补回 / 删除容器检测 / 附魔数据包化')
    bad8 = []
    port_n = port.rstrip('/')
    modern = ('platforms/fabric-1.21.1', 'platforms/fabric-1.21.4', 'platforms/forge-1.21.1',
              'platforms/neoforge-1.21.1', 'platforms/neoforge-1.21.4')
    if port_n in modern:
        reg = pkg + 'api/Registries121.java'
        regs = open(reg).read() if os.path.exists(reg) else ''
        if 'volatile' not in regs or 'public static void set(' not in regs:
            bad8.append('Registries121 未改为动态注册表访问')
        srv_rel = 'platform/FabricEvents.java' if 'fabric-' in port_n else 'LoliPickaxe.java'
        srv = pkg + srv_rel
        srvs = open(srv).read() if os.path.exists(srv) else ''
        if 'Registries121.set(' not in srvs:
            bad8.append('服务端未注入完整注册表（附魔存盘会失败）')
        cli_rel = 'client/LoliPickaxeClient.java' if 'fabric-' in port_n else 'client/ClientFlightSync.java'
        cli = pkg + cli_rel
        clis = open(cli).read() if os.path.exists(cli) else ''
        if 'Registries121.set(' not in clis:
            bad8.append('客户端未注入完整注册表')
        us = pkg + 'storage/UltimateStorage.java'
        uss = open(us).read() if os.path.exists(us) else ''
        if 'public static boolean save(' not in uss or 'if (!save(id, container))' not in uss:
            bad8.append('UltimateStorage 保存失败仍谎报成功（会丢物品）')
        dg = pkg + 'event/DropGuardEvents.java'
        dgs = open(dg).read() if os.path.exists(dg) else ''
        la = pkg + 'combat/LoliArbiter.java'
        las = open(la).read() if os.path.exists(la) else ''
        if 'restoreDropped' not in dgs or 'restoreDropped' not in las:
            bad8.append('掉落物补回仍因 contains 检查删掉同款地上的萝莉')
        if 'neoforge' in port_n:
            import glob as _glob
            for jf in _glob.glob(pkg + '**/*.java', recursive=True):
                js = open(jf, encoding='utf-8').read()
                if '@EventBusSubscriber' in js and '@SubscribeEvent' not in js:
                    bad8.append('@EventBusSubscriber 类没有任何 @SubscribeEvent：' + os.path.basename(jf))
        if port_n == 'platforms/forge-1.21.1':
            co = pkg + 'client/ClientOutlineEvents.java'
            cos = open(co).read() if os.path.exists(co) else ''
            if 'pose.last().pose().mul(event.getPoseStack())' in cos:
                bad8.append('Forge 1.21.1 描边重复应用相机旋转（event.getPoseStack() 与 RenderSystem modelview 叠加）')
            if 'getGameTimeDeltaPartialTick' not in cos:
                bad8.append('Forge 1.21.1 描边未用游戏时间 partialTick 做玩家位置插值')
        if port_n in ('platforms/forge-1.21.1', 'platforms/neoforge-1.21.1'):
            me = pkg + 'registry/ModEnchantments.java'
            mes = open(me).read() if os.path.exists(me) else ''
            if 'DeferredRegister' in mes or 'ENCHANTMENTS' in mes:
                bad8.append('附魔仍用代码 DeferredRegister 注册（1.21.1 启动会崩）')
            lps = open(pkg + 'LoliPickaxe.java').read() if os.path.exists(pkg + 'LoliPickaxe.java') else ''
            if 'ModEnchantments.ENCHANTMENTS' in lps:
                bad8.append('LoliPickaxe 仍注册 ModEnchantments.ENCHANTMENTS')
    if port_n in ('platforms/fabric-1.21.1', 'platforms/fabric-1.21.4', 'platforms/forge-1.16.5',
                  'platforms/forge-1.21.1', 'platforms/neoforge-1.21.1', 'platforms/neoforge-1.21.4'):
        cr = pkg + 'event/CreatorRecallEvents.java'
        crs = open(cr).read() if os.path.exists(cr) else ''
        for token in ('onChunkLoad', 'scanPendingChunks', 'SCANNED_CHUNKS', 'PENDING_CHUNKS', 'onLevelUnload'):
            if token in crs:
                bad8.append('仍保留容器检测 ' + token)
        if 'fabric-' in port_n:
            fe = pkg + 'platform/FabricEvents.java'
            fes = open(fe).read() if os.path.exists(fe) else ''
            if 'ServerChunkEvents.CHUNK_LOAD' in fes or 'onChunkLoad' in fes:
                bad8.append('FabricEvents 仍注册区块容器检测')
        if port_n == 'platforms/forge-1.16.5':
            us = pkg + 'storage/UltimateStorage.java'
            uss = open(us).read() if os.path.exists(us) else ''
            if 'public static boolean save(' not in uss or 'if (!save(id, container))' not in uss:
                bad8.append('1.16.5 UltimateStorage 保存失败仍谎报成功')
            dg = pkg + 'event/DropGuardEvents.java'
            dgs = open(dg).read() if os.path.exists(dg) else ''
            la = pkg + 'combat/LoliArbiter.java'
            las = open(la).read() if os.path.exists(la) else ''
            if 'restoreDropped' not in dgs or 'restoreDropped' not in las:
                bad8.append('1.16.5 掉落物补回仍因 contains 检查删掉同款地上的萝莉')
    if bad8:
        print('  ❌ ' + '；'.join(bad8))
        ok = False
    else:
        print('  ✅ 指定平台修复检查通过')

    # 9 开源协议与原作者署名（GPL-3.0 + Is_GK）
    print('\n[9] 开源协议与原作者署名')
    bad9 = []
    if not os.path.exists('LICENSE'):
        bad9.append('仓库根目录缺少 LICENSE')
    if not os.path.exists(port.rstrip('/') + '/src/main/resources/LICENSE'):
        bad9.append('jar 资源中缺少 LICENSE')
    if not os.path.exists(port.rstrip('/') + '/src/main/resources/NOTICE'):
        bad9.append('jar 资源中缺少 NOTICE')
    if not os.path.exists(port.rstrip('/') + '/src/main/resources/META-INF/mods.toml') and not os.path.exists(port.rstrip('/') + '/src/main/resources/META-INF/neoforge.mods.toml'):
        fm = port.rstrip('/') + '/src/main/resources/fabric.mod.json'
        fms = open(fm).read() if os.path.exists(fm) else ''
        if '"license": "GPL-3.0"' not in fms:
            bad9.append('fabric.mod.json license 不是 GPL-3.0')
        if 'Is_GK' not in fms:
            bad9.append('fabric.mod.json 缺少原作者 Is_GK 署名')
    else:
        tm = port.rstrip('/') + '/src/main/resources/META-INF/mods.toml'
        if not os.path.exists(tm):
            tm = port.rstrip('/') + '/src/main/resources/META-INF/neoforge.mods.toml'
        tms = open(tm).read() if os.path.exists(tm) else ''
        if 'license="GPL-3.0"' not in tms:
            bad9.append('mods.toml license 不是 GPL-3.0')
        if 'Is_GK' not in tms:
            bad9.append('mods.toml 缺少原作者 Is_GK 署名')
    if bad9:
        print('  ❌ ' + '；'.join(bad9))
        ok = False
    else:
        print('  ✅ GPL-3.0 协议与原作者 Is_GK 署名检查通过')

    # 10 本次同步回归检查（原版描述/未完成物品/炸弹/存储伤害/阶乘介绍/完全体攻击）
    print('\n[10] 本次同步回归检查')
    bad10 = []
    jpkg = port.rstrip('/') + '/src/main/java/com/anotherstar/lolipickaxe/'
    def readj(rel):
        fp = jpkg + rel
        return open(fp).read() if os.path.exists(fp) else ''
    alljava = []
    for dp, _, fs in os.walk(port.rstrip('/') + '/src/main/java'):
        for fn in fs:
            if fn.endswith('.java'):
                alljava.append(os.path.join(dp, fn))
    alljava_text = '\n'.join(open(fp).read() for fp in alljava)
    for tok in ('PasswordWorkbench', 'password_workbench', 'passwordEnabled', 'passwordValue', 'MAGIC_KEY', 'magic_key'):
        if tok in alljava_text:
            bad10.append('仍残留未完成物品引用 ' + tok)
    if 'ModNetwork.sendClientEffect' not in readj('block/SafeEffectTntBlock.java') or 'Protection.isUltimateHolder' not in readj('block/SafeEffectTntBlock.java'):
        bad10.append('炸弹未下发效果或未检查氪金萝莉持有者')
    ds = readj('combat/DamageStore.java')
    if ('HITS_PER_TICK' not in ds and 'for (int hit = 0; hit < 20' not in ds) or 'TAG_NORMAL' not in ds:
        bad10.append('存储伤害未实现可配置/降低后的每 tick 结算或普通伤害')
    td = readj('combat/TrueDamage.java')
    if 'ForcedLootDrop.forceDropAndSkipDeathAnim' not in td or 'DamageStore.submit(attacker, target, normal, truth, false)' not in td:
        bad10.append('完全体攻击修复或普通+真实存储未同步')
    sp = readj('item/SmallLoliPickaxeItem.java')
    if 'smallLoliPickaxe.factorial.' in sp or 'Factorial.attackBig' not in sp:
        bad10.append('阶乘集合介绍未改成增幅后数值/仍保留长串')
    ce = readj('client/ClientEffects.java')
    if 'Protection.isUltimateHolder' not in ce or 'exitGame' not in ce:
        bad10.append('客户端效果未检查持有者或未实现退出')
    if 'loliPickaxe.thorns' not in readj('item/LoliPickaxeItem.java'):
        bad10.append('氪金萝莉物品描述未同步原版反伤条目')
    for fn in ('zh_cn.json', 'en_us.json'):
        fp = port.rstrip('/') + '/src/main/resources/assets/lolipickaxe/lang/' + fn
        txt = open(fp).read() if os.path.exists(fp) else ''
        if 'smallLoliPickaxe.factorial.' in txt:
            bad10.append(fn + ' 仍保留阶乘长串介绍')
        if 'item.loliCard.name' not in txt:
            bad10.append(fn + ' 缺少原版物品描述')
    # 11 攻击/防御加强回归
    print('\n[11] 攻击/防御加强回归检查')
    bad11 = []
    ex = readj('combat/Execution.java')
    for tok in ('forceCustomHealthAccessors', 'prepareTargetForKill', 'forceRemoveFromLevel'):
        if tok not in ex:
            bad11.append('Execution 缺少 ' + tok)
    td2 = readj('combat/TrueDamage.java')
    if 'forceRemoveFromLevel' not in td2 or 'prepareTargetForKill' not in td2:
        bad11.append('TrueDamage 未接入完全体/致死兜底')
    ar = readj('combat/LoliArbiter.java')
    if 'LoliEntity.isInternalRemoval()' not in ar:
        bad11.append('LoliEntity 外部移除未拦截')
    le = readj('entity/LoliEntity.java')
    if 'removeInternally' not in le or 'boolean isAlive()' not in le:
        bad11.append('LoliEntity 内部移除/存活保护缺失')
    if bad11:
        print('  ❌ ' + '；'.join(bad11))
        ok = False
    else:
        print('  ✅ 攻击/防御加强检查通过')

    if bad10:
        print('  ❌ ' + '；'.join(bad10))
        ok = False
    else:
        print('  ✅ 原版描述/未完成物品/炸弹/存储伤害/阶乘介绍/完全体攻击检查通过')

    print('\n' + ('=' * 40))
    print('结论:', '✅ 通过' if ok else '❌ 未通过，需同步')
    return 0 if ok else 1

if __name__ == '__main__':
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else 'platforms/fabric-1.21.1'))
