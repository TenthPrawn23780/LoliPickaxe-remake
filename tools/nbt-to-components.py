#!/usr/bin/env python3
"""把 1.20.1 的 ItemStack NBT 入口机械替换成 ItemData 抽象调用（1.21.x 移植用）。"""
import os, re, sys

root = sys.argv[1] if len(sys.argv) > 1 else None
if not root or not os.path.isdir(root):
    print('用法: python3 nbt-to-components.py <源码目录>'); sys.exit(1)

VARS = r'(?:stack|item|pickaxe|held|weapon|result|input|output|bag|card|tool|source|target|cur|original|prototype)'
patterns = [
    (re.compile(rf'\b({VARS})\.getOrCreateTag\(\)'), r'com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(\1)'),
    (re.compile(rf'\b({VARS})\.getTag\(\)'), r'com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(\1)'),
    (re.compile(rf'\b({VARS})\.setTag\(([^;]+?)\)'), r'com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(\1, \2)'),
    (re.compile(rf'\b({VARS})\.hasTag\(\)'), r'com.anotherstar.lolipickaxe.api.ItemDataHolder.get().hasTag(\1)'),
]
changed = 0
for dirpath, _, files in os.walk(root):
    for name in files:
        if not name.endswith('.java'): continue
        path = os.path.join(dirpath, name)
        s = open(path).read(); old = s
        for pat, repl in patterns:
            s = pat.sub(repl, s)
        if s != old:
            open(path, 'w').write(s); changed += 1
            print('改:', os.path.relpath(path, root))
print('共改动', changed, '个文件')
