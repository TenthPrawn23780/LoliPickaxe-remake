#!/usr/bin/env python3
"""
移植工程静态自检（不构建、不需要依赖）：
1. 检查类引用缺失：com.anotherstar.lolipickaxe.X 引用的类是否存在
2. 检查常见缺 import（List/Map/Set/UUID/CompoundTag/ItemStack）
3. 检查大括号平衡
4. 检查残留的 Forge import（对 Fabric 工程）

用法: python3 ports/tools/check-port.py <工程src/main/java目录> [--fabric]
"""
import os,re,sys
root=sys.argv[1] if len(sys.argv)>1 else None
fabric='--fabric' in sys.argv
if not root or not os.path.isdir(root):
    print('用法: python3 check-port.py <src/main/java目录> [--fabric]'); sys.exit(1)
base=os.path.join(root,'com/anotherstar/lolipickaxe') if os.path.isdir(os.path.join(root,'com/anotherstar/lolipickaxe')) else root
files=[]
for dp,_,fs in os.walk(base):
    for f in fs:
        if f.endswith('.java'): files.append(os.path.relpath(os.path.join(dp,f),base))
have={f.split('/')[-1][:-5] for f in files}
NOISE={'INSTANCE','MODID','LOGGER','BOOLEAN','STRING','INT','DOUBLE','Applicable','Card','Option','Type','Clone',
'DENY','LOWEST','HIGHEST','MAX','KILL_LOCK_TICKS','LOLI_AREA','TAG_RANGE','NETHER_STAR','QUARTZ','MAX_PAGE',
'FLUID','ENERGY','LeftClickBlock','PlayerRespawnEvent','RightClickItem','TYPE_COUNT','REDSTONE'}
issues=[]
for rel in files:
    s=open(os.path.join(base,rel)).read()
    # 类引用
    for m in re.finditer(r'com\.anotherstar\.lolipickaxe\.([\w.]+)',s):
        cls=m.group(1).split('.')[-1]
        if cls and cls not in have and cls[0].isupper() and cls not in NOISE:
            issues.append(f'{rel}: 引用缺失类 {cls}')
    # 缺 import
    for cls,imp in [('List','java.util.List'),('Map','java.util.Map'),('Set','java.util.Set'),
                    ('UUID','java.util.UUID'),('HashMap','java.util.HashMap'),
                    ('CompoundTag','net.minecraft.nbt.CompoundTag'),('ItemStack','net.minecraft.world.item.ItemStack')]:
        if re.search(r'<'+cls+r'\b|\b'+cls+r'\s+\w+\s*=',s) and f'import {imp};' not in s and imp not in s:
            issues.append(f'{rel}: 可能缺 import {imp}')
    # 大括号
    if s.count('{')!=s.count('}'):
        issues.append(f'{rel}: 大括号不平衡 {s.count("{")} vs {s.count("}")}')
    # Fabric 残留 Forge
    if fabric:
        for m in re.finditer(r'import (net\.minecraftforge\.[^;]+);',s):
            # 允许已知 shim 包
            if 'fluids.FluidStack' in m.group(1): continue
            issues.append(f'{rel}: Fabric 残留 Forge import {m.group(1)}')
for x in sorted(set(issues)): print(x)
print(f'检查 {len(files)} 个文件，发现 {len(set(issues))} 个问题')
