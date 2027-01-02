package com.anotherstar.lolipickaxe.core;

import cpw.mods.modlauncher.serviceapi.ILaunchPluginService;
import org.objectweb.asm.Type;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

import java.util.EnumSet;

/** 通用自定义转换器服务：在 ModLauncher 加载阶段直接改写原版 Entity/LivingEntity，不依赖 Mixin 服务。 */
public final class LoliTransformerService implements ILaunchPluginService {
    private static final String ENTITY = "net.minecraft.world.entity.Entity";
    private static final String LIVING = "net.minecraft.world.entity.LivingEntity";
    private static final String LOOKUP = "net.minecraft.world.level.entity.EntityLookup";
    private static final String SECTION = "net.minecraft.world.level.entity.EntitySection";

    @Override
    public String name() {
        return "lolipickaxe_custom_transformer";
    }

    @Override
    public EnumSet<Phase> handlesClass(Type classType, boolean isEmpty) {
        String n = classType.getClassName();
        if (ENTITY.equals(n) || LIVING.equals(n) || LOOKUP.equals(n) || SECTION.equals(n)
                || "net.minecraft.network.syncher.SynchedEntityData".equals(n)
                || "net.minecraft.network.datasync.EntityDataManager".equals(n)
                || "net.minecraft.world.entity.player.Player".equals(n)
                || "net.minecraft.server.level.ServerPlayer".equals(n)
                || "net.minecraft.client.player.LocalPlayer".equals(n)
                || "net.minecraft.entity.player.PlayerEntity".equals(n)
                || "net.minecraft.entity.player.ServerPlayerEntity".equals(n)
                || "net.minecraft.client.entity.player.ClientPlayerEntity".equals(n)
                || "net.minecraft.server.world.ServerWorld".equals(n)
                || "net.minecraft.client.renderer.entity.EntityRenderDispatcher".equals(n)
                || "net.minecraft.client.renderer.entity.EntityRendererManager".equals(n)
                || "net.minecraft.client.renderer.entity.EntityRenderer".equals(n)) {
            return EnumSet.of(Phase.BEFORE);
        }
        return EnumSet.noneOf(Phase.class);
    }

    public static final java.util.concurrent.atomic.AtomicLong TRANSFORMED_COUNT =
            new java.util.concurrent.atomic.AtomicLong();

    private static final java.util.Set<String> TRANSFORMED_NAMES =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public boolean processClass(Phase phase, ClassNode classNode, Type classType) {
        if (phase != Phase.BEFORE) return false;
        boolean changed = LoliAsmPatcher.patch(classNode);
        if (changed) {
            try {
                if (TRANSFORMED_NAMES.add(classType.getClassName())) {
                    com.anotherstar.lolipickaxe.combat.LoliLog.info("transformService", "class=" + classType.getClassName());
                }
            } catch (Throwable ignored) {
            }
        }
        return changed;
    }

    public static byte[] transformBytes(String className, byte[] bytes) {
        try {
            // 字节码自保护：本模组关键类被外部改动时恢复原始字节。
            byte[] guarded = com.anotherstar.lolipickaxe.combat.LoliSelfProtect.guard(
                    className == null ? null : className.replace('.', '/'), bytes);
            if (guarded != null) return guarded;
            // 运行时类替换：注册的替换字节码优先
            byte[] replaced = com.anotherstar.lolipickaxe.core.LoliMethodPatcher.apply(
                    className == null ? null : className.replace('.', '/'), bytes);
            if (replaced != null) return replaced;
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            // 基类走专用注入，其余实体/玩家子类走通用注入。
            if (!LoliAsmPatcher.patch(node) && !LoliUniversalPatcher.patch(node)) return null;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            TRANSFORMED_COUNT.incrementAndGet();
            try {
                if (TRANSFORMED_NAMES.add(className)) {
                    com.anotherstar.lolipickaxe.combat.LoliLog.info("transform", "class=" + className);
                }
            } catch (Throwable ignored) {
            }
            return writer.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }

}
