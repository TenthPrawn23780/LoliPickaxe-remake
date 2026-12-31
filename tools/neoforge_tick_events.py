#!/usr/bin/env python3
"""NeoForge 1.21.1：TickEvent 已被拆成独立事件类且用 Pre/Post 代替 Phase。"""
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1] / "neoforge-1.21.1/src/main/java/com/anotherstar/lolipickaxe/event"

# 每文件的类型替换
TYPE_MAP = {
    "TickEvent.ServerTickEvent": "ServerTickEvent.Post",
    "TickEvent.PlayerTickEvent": "PlayerTickEvent.Post",
    "TickEvent.LevelTickEvent": "LevelTickEvent.Post",
}

IMPORTS = {
    "import net.neoforged.neoforge.event.TickEvent;\n":
        "import net.neoforged.neoforge.event.tick.ServerTickEvent;\n"
        "import net.neoforged.neoforge.event.tick.PlayerTickEvent;\n"
        "import net.neoforged.neoforge.event.tick.LevelTickEvent;\n",
}

PHASE_LINES = [
    "        if (event.phase != TickEvent.Phase.END) return;\n",
    "        if (event.phase != TickEvent.Phase.START) return;\n",
]


def main():
    changed = 0
    for path in ROOT.rglob("*.java"):
        text = original = path.read_text(encoding="utf-8")
        if "TickEvent" not in text:
            continue
        for old, new in IMPORTS.items():
            text = text.replace(old, new)
        for old, new in TYPE_MAP.items():
            text = text.replace(old, new)
        for line in PHASE_LINES:
            text = text.replace(line, "")
        if text != original:
            path.write_text(text, encoding="utf-8")
            changed += 1
    print(f"changed {changed} event files")


if __name__ == "__main__":
    main()
