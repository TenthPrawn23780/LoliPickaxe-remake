#!/bin/sh
# LoliPickaxe-remake 一键构建（Termux / MT 管理器终端通用）
# 第 3 行改成你自己手机上 arm64 JDK 的实际位置
export JAVA_HOME=${JAVA_HOME:-$HOME/jdk17}
export PATH=$JAVA_HOME/bin:$PATH
export GRADLE_USER_HOME=${GRADLE_USER_HOME:-$HOME/.gradle}
export TMPDIR=${TMPDIR:-$HOME/tmp}
mkdir -p "$GRADLE_USER_HOME" "$TMPDIR"

if [ -f "build.gradle" ] && grep -q "LoliPickaxe" settings.gradle 2>/dev/null; then
    :
elif [ -f "LoliPickaxe-remake/build.gradle" ]; then
    cd LoliPickaxe-remake || exit 1
else
    echo "找不到 LoliPickaxe-remake 工程目录，请把脚本放在工程根目录再运行"; exit 1
fi

echo "== JAVA_HOME=$JAVA_HOME"
java -version || { echo "JDK 不可用，检查 JAVA_HOME（必须是 aarch64/arm64 版 JDK 17）"; exit 1; }

# 首次构建必须联网拉 Forge/Minecraft/Gradle 依赖（--offline 会让首次构建直接失败）；
# 成功构建过一次后会自动带 --offline，也可手动传 --offline 强制离线
MODE="$1"
if [ "$MODE" != "--offline" ] && [ -f "$GRADLE_USER_HOME/offline-ready" ]; then
    MODE="--offline"
    echo "== 已有依赖缓存，默认离线构建（想重新联网拉依赖就传 --refresh）"
fi
if [ "$MODE" = "--refresh" ]; then MODE=""; fi

run() { sh gradlew clean build --no-daemon --no-watch-fs -Djava.io.tmpdir="$TMPDIR" "$@" 2>&1 | tee build.log; return ${PIPESTATUS[0]:-$?}; }

if [ "$MODE" = "--offline" ]; then
    run --offline
else
    run
fi
code=$?
if [ "$code" = "0" ]; then
    touch "$GRADLE_USER_HOME/offline-ready"
    echo "产物："; ls -l build/libs/ 2>/dev/null
    echo "把不带 -sources 的 jar 放进 .minecraft/versions/1.20.1/mods/"
else
    echo "构建失败，看 build.log 最后 30 行： tail -n 30 build.log"
fi
echo "===== 结束，退出码 $code ====="
