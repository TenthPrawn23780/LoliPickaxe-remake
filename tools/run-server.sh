#!/usr/bin/env bash
# 启动开发服务器（首次运行会生成 eula.txt，需要把 eula=false 改为 true）。
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE="${GRADLE:-gradle}"
case "${1:-fabric}" in
  fabric) "$GRADLE" -p loli-fabric runServer --no-daemon --console=plain ;;
  forge)  "$GRADLE" -p platforms/forge-1.20.1  runServer --no-daemon --console=plain ;;
  *) echo "用法: $0 [fabric|forge]"; exit 1 ;;
esac
