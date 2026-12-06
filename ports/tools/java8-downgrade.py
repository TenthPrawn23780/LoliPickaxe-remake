#!/usr/bin/env python3
"""
把 Java 17 语法机械降级到 Java 8（1.16.5 移植用）。
只处理能安全自动转换的部分：
  - var x = ...  →  由调用方人工确认类型（本脚本只报告，不改）
  - switch 箭头  →  传统 case + break（复杂，本脚本只报告）
  - record      →  需人工改写（本脚本只报告）
本脚本是「盘点工具」，输出需要人工处理的清单，避免误改。

用法: python3 java8-downgrade.py <源码目录>
"""
import os,re,sys
root=sys.argv[1] if len(sys.argv)>1 else None
if not root or not os.path.isdir(root):
    print('用法: python3 java8-downgrade.py <源码目录>'); sys.exit(1)
items={'record':[], 'var':[], 'switch_arrow':[], 'text_block':[]}
for dp,_,fs in os.walk(root):
    for n in fs:
        if not n.endswith('.java'): continue
        p=os.path.join(dp,n)
        for i,line in enumerate(open(p),1):
            rel=os.path.relpath(p,root)
            if re.search(r'\brecord\s+\w+',line): items['record'].append((rel,i,line.strip()))
            if re.search(r'\bvar\s+\w+\s*=',line): items['var'].append((rel,i,line.strip()))
            if re.search(r'case\s+.*->',line): items['switch_arrow'].append((rel,i,line.strip()))
            if '"""' in line: items['text_block'].append((rel,i,line.strip()))
for k,v in items.items():
    print(f'=== {k}: {len(v)} 处 ===')
    for rel,i,line in v[:12]:
        print(f'  {rel}:{i}  {line[:90]}')
    if len(v)>12: print(f'  ... 还有 {len(v)-12} 处')
