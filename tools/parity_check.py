#!/usr/bin/env python3
"""对比 Forge / Fabric 两版的业务类、语言键与资源清单，输出差异。"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BUILD = os.path.join(ROOT, 'platforms/forge-1.20.1', 'src', 'main')
FABRIC = os.path.join(ROOT, 'loli-fabric', 'src', 'main')


def files(base, suffix=None):
    out = set()
    for root, _, names in os.walk(base):
        for name in names:
            if suffix and not name.endswith(suffix):
                continue
            out.add(os.path.relpath(os.path.join(root, name), base))
    return out


def lang_keys(path):
    try:
        with open(path, encoding='utf-8') as handle:
            data = handle.read()
        return {line.split('=', 1)[0].strip() for line in data.splitlines()
                if '=' in line and not line.lstrip().startswith('#')}
    except OSError:
        return set()


def main():
    problems = 0
    build_java = {p for p in files(os.path.join(BUILD, 'java'), '.java')}
    fabric_java = {p for p in files(os.path.join(FABRIC, 'java'), '.java')}
    missing = build_java - fabric_java
    if missing:
        problems += 1
        print('Fabric 缺少业务类:')
        for path in sorted(missing):
            print('  -', path)

    build_res = files(os.path.join(BUILD, 'resources'))
    fabric_res = files(os.path.join(FABRIC, 'resources'))
    missing_res = build_res - fabric_res
    if missing_res:
        problems += 1
        print('Fabric 缺少资源:')
        for path in sorted(missing_res):
            print('  -', path)

    for name in ('zh_cn.json', 'en_us.json'):
        key = os.path.join('assets', 'lolipickaxe', 'lang', name)
        left = lang_keys(os.path.join(BUILD, 'resources', key))
        right = lang_keys(os.path.join(FABRIC, 'resources', key))
        gap = left - right
        if gap:
            problems += 1
            print(f'{name} 缺少语言键: {len(gap)}')
            for item in sorted(gap)[:20]:
                print('  -', item)

    print('OK' if problems == 0 else f'{problems} 处差异')
    return 1 if problems else 0


if __name__ == '__main__':
    sys.exit(main())
