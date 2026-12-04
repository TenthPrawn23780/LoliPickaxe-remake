#!/usr/bin/env bash
# 一键构建 Forge + Fabric 两个模块。
# 依赖：JDK 17；Gradle 8.6+（优先使用仓库内 gradlew，其次使用 PATH 中的 gradle）。
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA="$JAVA_HOME/bin/java"
else
  JAVA="java"
fi
"$JAVA" -version

if [ -x "./loli-fabric/gradlew" ] && [ -f "./loli-fabric/gradle/wrapper/gradle-wrapper.jar" ]; then
  GRADLE="./loli-fabric/gradlew"
else
  GRADLE="${GRADLE:-gradle}"
fi

echo "==> Fabric"
"$GRADLE" -p loli-fabric build --no-daemon --console=plain

echo "==> Forge"
"$GRADLE" -p loli-build build --no-daemon --console=plain

echo "==> 产物"
find loli-fabric/build/libs loli-build/build/libs -maxdepth 1 -name '*.jar' -print 2>/dev/null || true
