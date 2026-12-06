#!/usr/bin/env python3
"""NeoForge 1.21.1 伤害事件改名/语义适配。

Forge 1.21.1 仍有 LivingAttackEvent/LivingHurtEvent；NeoForge 1.21.1 统一为
LivingIncomingDamageEvent（可取消、getSource/getAmount/setAmount/setInvulnerabilityTicks）
与 LivingDamageEvent.Post（不可取消，反射后伤害）。
为了保持 attack/defense 行为（可取消 + 修改伤害），统一映射到 LivingIncomingDamageEvent。
"""
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1] / "neoforge-1.21.1/src/main/java/com/anotherstar/lolipickaxe"

FIXES = [
    # 导入
    ("import net.neoforged.neoforge.event.entity.living.LivingAttackEvent;\n",
     "import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;\n"),
    ("import net.neoforged.neoforge.event.entity.living.LivingHurtEvent;\n",
     "import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;\n"),
    ("import net.neoforged.neoforge.event.entity.player.EntityItemPickupEvent;\n",
     "import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;\n"),
    # 完全限名
    ("net.neoforged.neoforge.event.entity.living.LivingAttackEvent",
     "net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent"),
    ("net.neoforged.neoforge.event.entity.living.LivingHurtEvent",
     "net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent"),
    ("EntityItemPickupEvent", "ItemEntityPickupEvent"),
    # LivingDamageEvent 处理：NeoForge 的 LivingDamageEvent 不可取消，
    # 绝对防御已经在 LivingIncomingDamageEvent 阶段拦截，这里退化为幂等守卫。
    ("public static void onDamage(LivingDamageEvent event) {\n"
     "        if (event.getEntity().level().isClientSide()) return;\n"
     "        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(event.getEntity())) return;\n"
     "        if (event.getEntity() instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);\n"
     "        event.setCanceled(true);\n"
     "        LoliCombat.keepAlive(event.getEntity());\n"
     "        resync(event.getEntity());\n"
     "    }",
     "public static void onDamage(LivingDamageEvent event) {\n"
     "        // NeoForge 的 LivingDamageEvent 不可取消；绝对防御已在 IncomingDamage 阶段拦截。\n"
     "        // 这里仅做兜底恢复标记，不改动伤害数值，避免与 Forge 版产生强度差异。\n"
     "        if (event.getEntity().level().isClientSide()) return;\n"
     "        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(event.getEntity())) return;\n"
     "        if (event.getEntity() instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);\n"
     "        LoliCombat.keepAlive(event.getEntity());\n"
     "        resync(event.getEntity());\n"
     "    }"),
]


def dedupe_imports(text):
    """同一 import 只保留一行。"""
    lines = text.splitlines(keepends=True)
    seen = set()
    out = []
    for line in lines:
        if line.startswith("import ") and line.endswith(";\n"):
            if line in seen:
                continue
            seen.add(line)
        out.append(line)
    return "".join(out)


def main():
    changed = 0
    for path in ROOT.rglob("*.java"):
        text = original = path.read_text(encoding="utf-8")
        for old, new in FIXES:
            text = text.replace(old, new)
        text = dedupe_imports(text)
        if text != original:
            path.write_text(text, encoding="utf-8")
            changed += 1
    print(f"changed {changed} files")


if __name__ == "__main__":
    main()
