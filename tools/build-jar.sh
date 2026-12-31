#!/usr/bin/env bash
# 唯一构建入口：只构建 Forge 1.20.1 的 mod jar，并输出到 dist/。
# 本地与 GitHub Actions 共用这一份脚本。
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
FORGE_DIR="$ROOT/platforms/forge-1.20.1"
JEI_JAR="$FORGE_DIR/libs/jei-1.20.1-forge-15.75.0.243.jar"
JEI_URL="https://maven.blamejared.com/mezz/jei/jei-1.20.1-forge/15.75.0.243/jei-1.20.1-forge-15.75.0.243.jar"
OUT_DIR="$ROOT/dist"

echo "==> JDK"
if ! java -version 2>&1 | grep -q 'version "17'; then
  echo "需要 JDK 17（当前 java 不是 17）。设置 JAVA_HOME 后重试。" >&2
  java -version >&2 || true
  exit 1
fi
java -version

echo "==> Gradle"
if command -v gradle >/dev/null 2>&1; then
  GRADLE="$(command -v gradle)"
elif [ -x "$FORGE_DIR/gradlew" ] && [ -f "$FORGE_DIR/gradle/wrapper/gradle-wrapper.jar" ]; then
  GRADLE="$FORGE_DIR/gradlew"
else
  echo "找不到 Gradle。请安装 Gradle 8.8，或补全 platforms/forge-1.20.1/gradle/wrapper/gradle-wrapper.jar 后使用 ./gradlew。" >&2
  exit 1
fi
"$GRADLE" --version | sed -n '1,6p'

echo "==> 编译期依赖 JEI"
if [ ! -f "$JEI_JAR" ]; then
  mkdir -p "$(dirname "$JEI_JAR")"
  curl -fsSL --retry 4 --retry-delay 3 -o "$JEI_JAR" "$JEI_URL"
fi

echo "==> 构建 Forge"
"$GRADLE" -p "$FORGE_DIR" clean build --no-daemon --console=plain

echo "==> 收集产物"
mkdir -p "$OUT_DIR"
JAR="$(find "$FORGE_DIR/build/libs" -maxdepth 1 -name '*.jar' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | head -n 1)"
if [ -z "$JAR" ]; then
  echo "没有找到构建产物" >&2
  exit 1
fi
TARGET="$OUT_DIR/$(basename "$JAR")"
cp -f "$JAR" "$TARGET"
echo "jar: $TARGET"
ls -lh "$TARGET"
if command -v sha256sum >/dev/null 2>&1; then sha256sum "$TARGET"; fi
