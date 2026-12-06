#!/usr/bin/env python3
"""
⚠️ 实验性工具，当前版本有缺陷（只替换 record 声明行，未处理类体），
   --apply 会产生语法错误，请勿使用。仅用作盘点清单。

把简单 record 转成 Java 8 兼容的 final 类（1.16.5 移植用）。
只处理单行 record，复杂 record 会报告出来交人工处理。

用法: python3 java8-record-convert.py <源码目录> [--apply]
默认只报告；加 --apply 才写文件。
"""
import os,re,sys
root=sys.argv[1] if len(sys.argv)>1 else None
apply='--apply' in sys.argv
if not root or not os.path.isdir(root):
    print('用法: python3 java8-record-convert.py <源码目录> [--apply]'); sys.exit(1)

pat=re.compile(r'^(\s*)(?:public |private |protected )?record\s+(\w+)(?:<[^>]+>)?\s*\(([^)]*)\)\s*\{', re.M)
converted=[]; complex_records=[]
for dp,_,fs in os.walk(root):
    for fn in fs:
        if not fn.endswith('.java'): continue
        p=os.path.join(dp,fn); s=open(p).read()
        def repl(m):
            indent,name,fields=m.group(1),m.group(2),m.group(3)
            parts=[x.strip() for x in fields.split(',') if x.strip()]
            # 只处理简单 "Type name" 形式
            parsed=[]
            for x in parts:
                mm=re.match(r'^([\w<>\[\],.?\s]+?)\s+(\w+)$',x)
                if not mm: complex_records.append(f'{p}: {name} 字段 {x}'); return m.group(0)
                parsed.append((mm.group(1).strip(),mm.group(2)))
            lines=[f'{indent}public static final class {name} {{']
            for typ,nm in parsed: lines.append(f'{indent}    public final {typ} {nm};')
            lines.append(f'{indent}    public {name}('+', '.join(f'{t} {n}' for t,n in parsed)+') {')
            for _,nm in parsed: lines.append(f'{indent}        this.{nm} = {nm};')
            lines.append(f'{indent}    }}')
            # 为所有字段生成 getter（record 的 x() 语义）
            for typ,nm in parsed:
                lines.append(f'{indent}    public {typ} {nm}() {{ return {nm}; }}')
            lines.append(f'{indent}    public boolean equals(Object o) {{')
            lines.append(f'{indent}        if (this == o) return true;')
            lines.append(f'{indent}        if (o == null || getClass() != o.getClass()) return false;')
            lines.append(f'{indent}        {name} other = ({name}) o;')
            lines.append(f'{indent}        return '+ ' && '.join(f'java.util.Objects.equals({n}, other.{n})' for _,n in parsed)+';')
            lines.append(f'{indent}    }}')
            lines.append(f'{indent}    @Override public int hashCode() {{')
            lines.append(f'{indent}        return java.util.Objects.hash('+', '.join(n for _,n in parsed)+');')
            lines.append(f'{indent}    }}')
            lines.append(f'{indent}    @Override public String toString() {{')
            parts2 = ' + '.join('"'+n+'=" + '+n for _,n in parsed)
            lines.append(f'{indent}        return "{name}{{" + {parts2} + "}}";')
            lines.append(f'{indent}    }}')
            lines.append(f'{indent}}}')
            return '\n'.join(lines)
        new=pat.sub(repl,s)
        if new!=s:
            converted.append(p)
            if apply: open(p,'w').write(new)
print('可转换文件',len(converted))
for p in converted[:20]: print(' ',os.path.relpath(p,root))
print('复杂 record',len(complex_records))
for x in complex_records[:10]: print(' ',x)
