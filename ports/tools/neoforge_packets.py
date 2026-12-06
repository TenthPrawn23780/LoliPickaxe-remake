#!/usr/bin/env python3
"""把 Forge 风格的包类重写成 NeoForge 1.21.1 CustomPacketPayload。

- 每包增加 TYPE = CustomPacketPayload.Type（id = lolipickaxe:<snake_case>）
- 每包增加 STREAM_CODEC = StreamCodec.of(encode, decode)，内部复用原 FriendlyByteBuf 逻辑
- handle(PacketContext) 完全保留（战斗/业务逻辑一行不改）
"""
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[1] / "neoforge-1.21.1/src/main/java/com/anotherstar/lolipickaxe/network/packets"

# 注册顺序 == PACKET-IDS.md 的 id（0..32）
PACKET_ORDER = [
    "OpenPickaxeMenuPacket", "OpenBlacklistMenuPacket", "ChangePagePacket", "SetPagePacket",
    "SetLinkFacePacket", "SetSearchPacket", "MineFluidPacket", "FluidCountsPacket",
    "UnbindLinkPacket", "SpecialEntriesPacket", "MoveSpecialPacket", "PrioritizeSpecialPacket",
    "SpecialClickPacket", "StorageDeltaPacket", "SpecialDeltaPacket", "UltimateAttackPacket",
    "SpaceFoldingPacket", "UpdatePasswordPacket", "SetPotionsPacket", "UpdateCardUrlPacket",
    "UpdateLoliSettingsPacket", "UpdateEnchantmentsPacket", "KillFacingPacket",
    "ForceEntityCleanupPacket", "RefreshHeldItemPacket", "SetSmallLoliConfigPacket",
    "SetGlobalConfigPacket", "ClientEffectPacket", "StorageCountsPacket", "FlightSyncPacket",
    "LeftAreaAttackPacket", "ClearAllLolisPacket", "OpenUltimateStoragePacket",
]

# 方向：C->S = playToServer；S->C = playToClient
TO_SERVER = {
    "OpenPickaxeMenuPacket", "OpenBlacklistMenuPacket", "ChangePagePacket", "SetPagePacket",
    "SetLinkFacePacket", "SetSearchPacket", "MineFluidPacket", "UnbindLinkPacket",
    "MoveSpecialPacket", "PrioritizeSpecialPacket", "SpecialClickPacket", "UltimateAttackPacket",
    "UpdateLoliSettingsPacket", "UpdateEnchantmentsPacket", "KillFacingPacket",
    "ForceEntityCleanupPacket", "SetSmallLoliConfigPacket", "SetGlobalConfigPacket",
    "FlightSyncPacket", "LeftAreaAttackPacket", "ClearAllLolisPacket", "OpenUltimateStoragePacket",
}


def snake(name):
    s = re.sub(r'(?<!^)(?=[A-Z])', '_', name).lower()
    return s


def rewrite(text: str, cls: str) -> str:
    # 1) FriendlyByteBuf import -> 保留（codec 仍用 FriendlyByteBuf 编码逻辑）
    if "import net.minecraft.network.FriendlyByteBuf;" in text:
        text = text.replace(
            "import net.minecraft.network.FriendlyByteBuf;",
            "import net.minecraft.network.FriendlyByteBuf;\n"
            "import net.minecraft.network.RegistryFriendlyByteBuf;\n"
            "import net.minecraft.network.codec.StreamCodec;\n"
            "import net.minecraft.network.protocol.common.custom.CustomPacketPayload;\n"
            "import net.minecraft.resources.ResourceLocation;\n"
            "import com.anotherstar.lolipickaxe.api.Constants;",
        )
    # 2) 类声明 implements CustomPacketPayload
    text = text.replace(
        f"public final class {cls} {{",
        f"public final class {cls} implements CustomPacketPayload {{",
        1,
    )
    # 3) 在类的第一个成员前插入 TYPE + STREAM_CODEC + type()
    # 找到 "public final class ... {" 后的位置
    marker = f"public final class {cls} implements CustomPacketPayload {{\n"
    idx = text.index(marker) + len(marker)
    payload_id = snake(cls).replace("_packet", "")
    injection = (
        "\n"
        f"    /** 包 id：{cls}（见 PACKET-IDS.md）。 */\n"
        f"    public static final CustomPacketPayload.Type<{cls}> TYPE =\n"
        f"            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, \"{payload_id}\"));\n"
        "\n"
        f"    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */\n"
        f"    public static final StreamCodec<RegistryFriendlyByteBuf, {cls}> STREAM_CODEC =\n"
        f"            StreamCodec.of({cls}::encode, {cls}::decode);\n"
        "\n"
        "    @Override\n"
        "    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {\n"
        "        return TYPE;\n"
        "    }\n"
        "\n"
        f"    private static {cls} decode(RegistryFriendlyByteBuf buf) {{ return new {cls}(buf); }}\n"
    )
    text = text[:idx] + injection + text[idx:]

    # 4) encode 需要 static：StreamCodec.of 的编码器签名 (B, T) -> void，实例方法引用即可
    #    保持原 encode 实例方法不变，用 lambda 包装（已用方法引用 cls::encode 对实例方法有效）。
    return text


def main():
    changed = 0
    for cls in PACKET_ORDER:
        path = ROOT / f"{cls}.java"
        if not path.exists():
            print(f"MISSING {cls}")
            continue
        text = path.read_text(encoding="utf-8")
        path.write_text(rewrite(text, cls), encoding="utf-8")
        changed += 1
    print(f"rewrote {changed} packets")


if __name__ == "__main__":
    main()
