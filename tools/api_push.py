#!/usr/bin/env python3
"""
国内网络 git push 不通时的备用同步方式：用 GitHub Contents API 推送指定文件。
用法:
  python3 ports/tools/api_push.py <文件路径> [更多文件...]
  python3 ports/tools/api_push.py --all-changed   # 推送本地相对 origin/main 改动的所有文件

注意：API 推送会为每个文件创建独立 commit（SHA 与本地不同），
推完后建议 git fetch origin main 刷新远端引用；内容以远端为准。
"""
import json,urllib.request,base64,subprocess,sys,os

import os
TOKEN = os.environ.get('GITHUB_TOKEN', '')
REPO='TenthPrawn23780/LoliPickaxe-remake'

def api(path,method='GET',data=None):
    r=urllib.request.Request(f'https://api.github.com/repos/{REPO}/contents/{path}',
        data=json.dumps(data).encode() if data else None,method=method,
        headers={'Authorization':'Bearer '+TOKEN,'User-Agent':'x','Accept':'application/vnd.github+json'})
    return urllib.request.urlopen(r,timeout=60)

args=sys.argv[1:]
if '--all-changed' in args:
    files=subprocess.run(['git','diff','--name-only','origin/main..HEAD'],capture_output=True,text=True).stdout.split()
else:
    files=args
if not TOKEN:
    print('错误：请先设置环境变量 GITHUB_TOKEN'); sys.exit(1)
if not files:
    print(__doc__); sys.exit(1)

msg=subprocess.run(['git','log','-1','--format=%s'],capture_output=True,text=True).stdout.strip()
for f in files:
    if not os.path.isfile(f):
        print('SKIP（文件不存在）',f); continue
    try: sha=json.load(api(f)).get('sha')
    except Exception: sha=None
    data={'message':msg,'content':base64.b64encode(open(f,'rb').read()).decode()}
    if sha: data['sha']=sha
    try:
        api(f,'PUT',data); print('OK',f)
    except Exception as e:
        print('FAIL',f,e)
