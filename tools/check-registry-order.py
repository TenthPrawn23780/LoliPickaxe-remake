#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""检查「注册期跨注册表取值」的时序地雷。

Forge / NeoForge 的 Register<T> 事件是按**注册表被创建的顺序**触发的，而这个顺序
取决于原版类的静态初始化顺序，并不可靠：
  - Registry.SOUND_EVENT 由 SoundEvents 类初始化时创建，可能晚于 Registry.ITEM
    → 在物品的 register lambda 里调用 ModSounds.X.get() 会抛
      NullPointerException: Registry Object not present: <id>（1.16.5-1.0.5 实测崩溃）

本脚本扫描所有移植工程，找出「在 register(...) 的 lambda 里调用 Xxx.YYY.get()」的地方，
并排除已知安全的上下文（运行期 lambda、客户端初始化、注册完成后的代码）。

用法：python3 ports/tools/check-registry-order.py
退出码 0 = 无风险；1 = 发现风险。
"""
import glob
import os
import re
import sys

PORTS = [
    'forge-1.16.5', 'forge-1.21.1', 'neoforge-1.21.1', 'neoforge-1.21.4',
    'fabric-1.20.1', 'fabric-1.21.1', 'fabric-1.21.4',
]

# 只认「DeferredRegister / Reg 的 register(...)」——它们才在注册事件里跑 lambda。
# 形如 FabricDefaultAttributeRegistry.register(...) / MenuScreens.register(...) 的
# API 调用不在注册事件内，不会踩这个坑。
REGISTER = re.compile(
    r'\b(?:ITEMS|BLOCKS|BLOCK_ITEMS|SOUNDS|ENTITIES|BLOCK_ENTITIES|MENUS|SERIALIZERS'
    r'|ENCHANTMENTS|CREATIVE_TABS|PARTICLES|FLUIDS|EFFECTS|PAINTINGS|BIOMES|FEATURES'
    r'|CONTAINERS|TILE_ENTITIES|RECIPE_SERIALIZERS|DAMAGE_TYPES|ATTRIBUTES)'
    r'\s*\.\s*register\s*\(')
# 注册期取值：Xxx.SOME_CONST.get()
RISK = re.compile(r'\b([A-Z]\w+)\.([A-Z][A-Z0-9_]*)\s*\.\s*get\(\)')

# 这些 lambda 是运行期才执行的（创造栏显示、客户端界面注册等），不算时序风险
SAFE_FILES = {
    'ModCreativeTabs.java',   # displayItems 在打开创造栏时才跑
    'ClientEvents.java',      # 客户端初始化，注册已完成
    'LoliPickaxeClient.java',
}

# 已论证安全的具体位置（文件 + 取值），不要随意扩充。
SAFE_SITES = {
    # 方块注册表（Registry.BLOCK）由 Blocks 类初始化时创建，
    # 而 Registry.BLOCK_ENTITY_TYPE 由 TileEntityType 类初始化时创建；
    # TileEntityType 的静态初始化引用了 Blocks，所以 BLOCK 必然先于 BLOCK_ENTITY_TYPE。
    ('ModBlockEntities.java', 'ModBlocks.STORAGE_LINK.get()'): 'BLOCK 注册表必然先于 BLOCK_ENTITY_TYPE',
}
# 这些是模组入口在 bootstrap 之后调用，注册已完成
SAFE_CALLSITE = ('onInitialize', 'onInitializeClient', 'ClientModInitializer')


def brace_body(src, open_idx):
    """从 '(' 开始找到配对的 ')'，返回中间内容。"""
    depth = 0
    for j in range(open_idx, len(src)):
        if src[j] == '(':
            depth += 1
        elif src[j] == ')':
            depth -= 1
            if depth == 0:
                return src[open_idx:j]
    return src[open_idx:]


def scan(port):
    findings = []
    root = f'ports/{port}/src/main/java'
    if not os.path.isdir(root):
        return findings
    for path in glob.glob(root + '/**/*.java', recursive=True):
        name = os.path.basename(path)
        if name in SAFE_FILES:
            continue
        src = open(path, errors='ignore').read()
        for m in REGISTER.finditer(src):
            i = src.find('(', m.start())
            body = brace_body(src, i)
            for r in RISK.finditer(body):
                key = (name, r.group(0))
                if key in SAFE_SITES:
                    continue
                findings.append((name, r.group(0), src[:m.start()].count('\n') + 1))
    return findings


def main():
    bad = 0
    for port in PORTS:
        hits = scan(port)
        if hits:
            bad += len(hits)
            print(f'❌ {port}')
            for f, g, line in hits:
                print(f'    {f}:{line}  {g}')
        else:
            print(f'✅ {port}')
    if bad:
        print(f'\n发现 {bad} 处注册期跨注册表取值，可能抛 "Registry Object not present"。')
        print('修法：把目标对象提前构造成实例（不依赖注册表），注册时复用同一实例；')
        print('      或在物品构造器里用 Supplier 延迟解析。')
        return 1
    print('\n未发现注册期跨注册表取值风险。')
    return 0


if __name__ == '__main__':
    sys.exit(main())
