#!/usr/bin/env python3
"""Forge 1.21.1 -> NeoForge 1.21.1 机械包名替换（仅作用于 neoforge-1.21.1/src/main/java）。

注意：com.anotherstar.lolipickaxe.* 自有包名与类名保持原样；只替换外部依赖引用。
"""
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1] / "neoforge-1.21.1/src/main/java"

# 顺序敏感：先替换更长/更具体的类，再替换通用包前缀，避免误伤。
# net.minecraftforge.X -> net.neoforged.Y 的映射
REPLACEMENTS = [
    # ---- eventbus / fml 基础包 ----
    ("net.minecraftforge.eventbus.api.IEventBus", "net.neoforged.bus.api.IEventBus"),
    ("net.minecraftforge.eventbus.api.SubscribeEvent", "net.neoforged.bus.api.SubscribeEvent"),
    ("net.minecraftforge.eventbus.api.EventPriority", "net.neoforged.bus.api.EventPriority"),
    ("net.minecraftforge.eventbus.api.Event.Result.DENY", "net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY"),
    ("net.minecraftforge.eventbus.api.Event.Result", "net.neoforged.bus.api.Event"),
    # @Mod.EventBusSubscriber -> NeoForge 的注解（包 net.neoforged.fml.common）
    ("net.minecraftforge.fml.common.Mod.EventBusSubscriber", "net.neoforged.fml.common.EventBusSubscriber"),
    ("net.minecraftforge.fml.common.Mod", "net.neoforged.fml.common.Mod"),
    # fml 事件 / 生命周期
    ("net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent", "net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent"),
    ("net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent", "net.neoforged.fml.event.lifecycle.InterModEnqueueEvent"),
    ("net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext", "net.neoforged.fml.ModLoadingContext"),
    ("net.minecraftforge.fml.loading.FMLPaths", "net.neoforged.fml.loading.FMLPaths"),
    ("net.minecraftforge.fml.util.ObfuscationReflectionHelper", "net.neoforged.fml.util.ObfuscationReflectionHelper"),
    ("net.minecraftforge.fml.ModList", "net.neoforged.fml.ModList"),
    # ---- 注册 / 能力 ----
    ("net.minecraftforge.registries.DeferredRegister", "net.neoforged.neoforge.registries.DeferredRegister"),
    ("net.minecraftforge.registries.ForgeRegistries.MENU_TYPES", "net.minecraft.core.registries.Registries.MENU"),
    ("net.minecraftforge.registries.ForgeRegistries.RECIPE_SERIALIZERS", "net.minecraft.core.registries.Registries.RECIPE_SERIALIZER"),
    ("net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS", "net.minecraft.core.registries.Registries.SOUND_EVENT"),
    ("net.minecraftforge.registries.ForgeRegistries", "net.minecraft.core.registries.Registries"),
    ("net.minecraftforge.registries.RegistryObject", "net.neoforged.neoforge.registries.DeferredHolder"),
    ("net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER", "net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK"),
    ("net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER_ITEM", "net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM"),
    ("net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER", "net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK"),
    ("net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY", "net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM"),
    ("net.minecraftforge.common.capabilities.ForgeCapabilities", "net.neoforged.neoforge.capabilities.Capabilities"),
    ("net.minecraftforge.common.capabilities.ICapabilityProvider", "net.neoforged.neoforge.capabilities.ICapabilityProvider"),
    ("net.minecraftforge.common.extensions.IForgeMenuType", "net.neoforged.neoforge.common.extensions.IMenuTypeExtension"),
    ("net.minecraftforge.common.extensions.IForgeEntity", "net.neoforged.neoforge.common.extensions.IEntityExtension"),
    ("net.minecraftforge.common.ForgeSpawnEggItem", "net.neoforged.neoforge.common.DeferredSpawnEggItem"),
    ("net.minecraftforge.common.MinecraftForge.EVENT_BUS", "net.neoforged.neoforge.common.NeoForge.EVENT_BUS"),
    ("net.minecraftforge.common.MinecraftForge", "net.neoforged.neoforge.common.NeoForge"),
    # ---- 流体 / 物品 ----
    ("net.minecraftforge.fluids.capability.IFluidHandlerItem", "net.neoforged.neoforge.fluids.capability.IFluidHandlerItem"),
    ("net.minecraftforge.fluids.capability.IFluidHandler", "net.neoforged.neoforge.fluids.capability.IFluidHandler"),
    ("net.minecraftforge.fluids.FluidActionResult", "net.neoforged.neoforge.fluids.FluidActionResult"),
    ("net.minecraftforge.fluids.FluidStack", "net.neoforged.neoforge.fluids.FluidStack"),
    ("net.minecraftforge.fluids.FluidUtil", "net.neoforged.neoforge.fluids.FluidUtil"),
    ("net.minecraftforge.items.IItemHandler", "net.neoforged.neoforge.items.IItemHandler"),
    # ---- distmarker（NeoForge 用 net.neoforged.api.distmarker）----
    ("net.minecraftforge.api.distmarker.Dist", "net.neoforged.api.distmarker.Dist"),
    # ---- 事件包：net.minecraftforge.event.X -> net.neoforged.neoforge.event.X ----
    ("net.minecraftforge.event.", "net.neoforged.neoforge.event."),
    # ---- 网络：单独处理，见 rewrite_network.py；这里只兜底兜底残留 import ----
    ("net.minecraftforge.network.NetworkRegistry", "net.neoforged.neoforge.network.NetworkRegistry"),
    ("net.minecraftforge.network.SimpleChannel", "net.neoforged.neoforge.network.SimpleChannel"),
    ("net.minecraftforge.network.PacketDistributor", "net.neoforged.neoforge.network.PacketDistributor"),
    # 剩余 net.minecraftforge.* -> net.neoforged.neoforge.*（最后兜底）
    ("net.minecraftforge.", "net.neoforged.neoforge."),
]

# 代码中的短名调用替换（import 改了，但使用点也要改）
CODE_REPLACEMENTS = [
    ("MinecraftForge.EVENT_BUS", "NeoForge.EVENT_BUS"),
    ("FMLJavaModLoadingContext.get()", "ModLoadingContext.get()"),
    ("IForgeMenuType.create", "IMenuTypeExtension.create"),
    ("RegistryObject<", "DeferredHolder<"),
    ("RegistryObject ", "DeferredHolder "),
    ("ForgeRegistries.RECIPE_SERIALIZERS", "Registries.RECIPE_SERIALIZER"),
    ("ForgeRegistries.SOUND_EVENTS", "Registries.SOUND_EVENT"),
    ("ForgeRegistries", "Registries"),
    ("(net.neoforged.neoforge.common.extensions.IForgeEntity) player", "(net.neoforged.neoforge.common.extensions.IEntityExtension) player"),
    ("@Mod.EventBusSubscriber", "@EventBusSubscriber"),
    ("CapabilityTrigger", "CapabilityTrigger"),
]


def main():
    changed = 0
    for path in ROOT.rglob("*.java"):
        text = original = path.read_text(encoding="utf-8")
        for old, new in REPLACEMENTS:
            text = text.replace(old, new)
        for old, new in CODE_REPLACEMENTS:
            text = text.replace(old, new)
        if text != original:
            path.write_text(text, encoding="utf-8")
            changed += 1
    print(f"changed {changed} java files")


if __name__ == "__main__":
    main()
