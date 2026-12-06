#!/usr/bin/env python3
"""第二轮：NeoForge 1.21.1 中 API 改名/移除的针对性修正。"""
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1] / "neoforge-1.21.1/src/main/java"

# 精确短名/代码级替换（顺序敏感）
FIXES = [
    # 注册表键：MENU_TYPES -> MENU（NeoForge Registries 用单数）
    ("Registries.MENU_TYPES", "Registries.MENU"),
    # Event.Result 在 NeoForge bus 中不存在：MobEffectEvent.Applicable.Result.DO_NOT_APPLY
    ("import net.neoforged.neoforge.eventbus.api.Event;\n", ""),
    ("net.neoforged.neoforge.eventbus.api.Event.Result.DO_NOT_APPLY",
     "net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY"),
    # @EventBusSubscriber 注解 import：之前是 net.minecraftforge.fml.common.Mod
    ("import net.neoforged.fml.common.Mod;\n", "import net.neoforged.fml.common.EventBusSubscriber;\n"),
    # DistExecutor 在 NeoForge 不存在：改成 Environment 判断（客户端类只在客户端加载）
    ("import net.neoforged.neoforge.fml.DistExecutor;\n", ""),
    ("import net.neoforged.api.distmarker.Dist;\n", ""),
    ("            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,\n"
     "                    () -> () -> com.anotherstar.lolipickaxe.client.LoliCardScreens.openCard(stack));",
     "            // NeoForge 1.21.1：客户端调用直接执行（本类在专用服务端不会触达 isClientSide 分支）。\n"
     "            com.anotherstar.lolipickaxe.client.LoliCardScreens.openCard(stack);"),
    ("            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,\n"
     "                    () -> () -> com.anotherstar.lolipickaxe.client.ClientKeybinds.openOnlineCardConfig(stack));",
     "            com.anotherstar.lolipickaxe.client.ClientKeybinds.openOnlineCardConfig(stack);"),
    ("            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,\n"
     "                    () -> () -> com.anotherstar.lolipickaxe.client.LoliCardScreens.openAlbum(stack));",
     "            com.anotherstar.lolipickaxe.client.LoliCardScreens.openAlbum(stack);"),
    # 能力短名（import 已换成 Capabilities，但使用点还残留 ForgeCapabilities.X）
    ("ForgeCapabilities.ITEM_HANDLER", "Capabilities.ItemHandler.BLOCK"),
    ("ForgeCapabilities.FLUID_HANDLER_ITEM", "Capabilities.FluidHandler.ITEM"),
    ("ForgeCapabilities.FLUID_HANDLER", "Capabilities.FluidHandler.BLOCK"),
    ("ForgeCapabilities.ENERGY", "Capabilities.EnergyStorage.ITEM"),
    # 旧能力 API：BlockEntity.getCapability(Capability, Direction) 在 1.21 改为
    # level.getCapability(Capability, pos, state, blockEntity, direction)
    ("neighbor.getCapability(Capabilities.ItemHandler.BLOCK, side)",
     "neighbor.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, neighbor.getBlockPos(),"
     " neighbor.getBlockState(), neighbor, side)"),
    ("neighbor.getCapability(Capabilities.FluidHandler.BLOCK, side)",
     "neighbor.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, neighbor.getBlockPos(),"
     " neighbor.getBlockState(), neighbor, side)"),
    ("neighbor.getCapability(Capabilities.EnergyStorage.BLOCK, side)",
     "neighbor.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, neighbor.getBlockPos(),"
     " neighbor.getBlockState(), neighbor, side)"),
    # ItemStack.getCapability(Capability<? super ItemStack, C>) 在 1.21 改为
    # ItemStack.getCapability(ItemCapability<T, C>)
    ("stack.getCapability(Capabilities.EnergyStorage.ITEM)",
     "stack.getCapability(Capabilities.EnergyStorage.ITEM, null)"),
    # 注释清理
    ("Forge 的 IForgeEntity.revive()", "NeoForge 的 IEntityExtension.revive()"),
]


def main():
    changed = 0
    for path in ROOT.rglob("*.java"):
        text = original = path.read_text(encoding="utf-8")
        for old, new in FIXES:
            text = text.replace(old, new)
        if text != original:
            path.write_text(text, encoding="utf-8")
            changed += 1
    print(f"changed {changed} java files")


if __name__ == "__main__":
    main()
