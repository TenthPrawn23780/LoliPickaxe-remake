package com.anotherstar.lolipickaxe.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** 对任意 LivingEntity/Player 子类统一注入保护/判死钩子；不按模组名或类名选择目标。 */
final class LoliUniversalPatcher {
    private static final String HOOKS = "com/anotherstar/lolipickaxe/core/LoliTransformHooks";
    private static final Set<String> BASES = new HashSet<String>(Arrays.asList(
            "net/minecraft/world/entity/Entity",
            "net/minecraft/world/entity/LivingEntity",
            "net/minecraft/world/entity/player/Player",
            "net/minecraft/server/level/ServerPlayer",
            "net/minecraft/client/player/LocalPlayer",
            "net/minecraft/client/player/RemotePlayer",
            "net/minecraft/world/entity/Mob",
            "net/minecraft/world/entity/PathfinderMob"));
    private LoliUniversalPatcher() {}

    /** 累计成功转换的类数：用于确认 ASM 层是否真的在运行。 */
    private static final java.util.concurrent.atomic.AtomicLong TRANSFORMED =
            new java.util.concurrent.atomic.AtomicLong();

    public static long transformedCount() {
        return TRANSFORMED.get();
    }

    public static byte[] patch(byte[] bytes) {
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, ClassReader.SKIP_DEBUG);
            if (!patch(node)) return null;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 对已解析的类节点执行通用注入；返回是否发生了修改。 */
    public static boolean patch(ClassNode node) {
        try {
            // 自研 NativeMixin 引擎（不依赖外部 Mixin）
            try { com.anotherstar.lolipickaxe.nativemixin.LoliNativeMixinEngine.apply(node); } catch (Throwable ignored) {}
            // 运行时守卫：JDK 敏感入口
            // 渲染守卫：隐藏已判死实体 / 强制渲染受保护实体
            if (patchRenderGuards(node)) return true;
            // 同步数据层：SynchedEntityData / EntityDataManager 单独处理。
            if (isSynchedData(node)) return patchSynchedData(node);
            if ("net/minecraft/network/syncher/SynchedEntityData$DataItem".equals(node.name)
                    || "net/minecraft/network/datasync/EntityDataManager$DataEntry".equals(node.name)) {
                return patchDataItemGuard(node);
            }
            if (!isCandidate(node)) return false;
            boolean changed = false;
            if (("net/minecraft/server/level/ServerLevel".equals(node.name)
                    || "net/minecraft/server/world/ServerWorld".equals(node.name))) {
                for (MethodNode m : node.methods) {
                    if (!"tick".equals(m.name)) continue;
                    InsnList insns = new InsnList();
                    insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "serverTickGuard",
                            "(Ljava/lang/Object;)V", false));
                    m.instructions.insert(insns);
                    changed = true;
                }
            }
            for (MethodNode m : node.methods) {
                if ("()F".equals(m.desc) && isAny(m.name, "getHealth", "m_21223_")) {
                    wrapReturns(m, Opcodes.FRETURN, "finalizeHealth", "(Ljava/lang/Object;F)F"); changed = true;
                } else if ("()F".equals(m.desc) && isAny(m.name, "getMaxHealth", "m_21233_")) {
                    wrapReturns(m, Opcodes.FRETURN, "finalizeMaxHealth", "(Ljava/lang/Object;F)F"); changed = true;
                } else if ("()Z".equals(m.desc) && isAny(m.name, "isAlive", "m_6084_")) {
                    wrapReturns(m, Opcodes.IRETURN, "finalizeAlive", "(Ljava/lang/Object;Z)Z"); changed = true;
                } else if ("()Z".equals(m.desc) && isAny(m.name, "isDeadOrDying", "m_21224_")) {
                    wrapReturns(m, Opcodes.IRETURN, "finalizeDead", "(Ljava/lang/Object;Z)Z"); changed = true;
                } else if ("()Z".equals(m.desc) && isAny(m.name, "isRemoved", "m_213877_")) {
                    wrapReturns(m, Opcodes.IRETURN, "finalizeRemoved", "(Ljava/lang/Object;Z)Z"); changed = true;
                } else if ("(Lnet/minecraft/world/damagesource/DamageSource;)Z".equals(m.desc)
                        && isAny(m.name, "isInvulnerableTo", "m_6673_")) {
                    wrapReturns(m, Opcodes.IRETURN, "finalizeInvulnerable", "(Ljava/lang/Object;Z)Z"); changed = true;
                } else if ("(F)V".equals(m.desc) && isAny(m.name, "setHealth", "m_21153_")) {
                    injectSetHealth(m); changed = true;
                } else if ("(F)V".equals(m.desc) && isAny(m.name, "setAbsorptionAmount", "m_7910_")) {
                    injectAbsorptionGuard(m); changed = true;
                } else if ("(Lnet/minecraft/world/damagesource/DamageSource;F)Z".equals(m.desc)
                        && isAny(m.name, "hurt", "m_6469_")) {
                    injectDamageSanitize(m); injectHurtBlock(m); changed = true;
                } else if ("(Lnet/minecraft/world/damagesource/DamageSource;)V".equals(m.desc)
                        && isAny(m.name, "die", "m_6667_")) {
                    injectVoidGuard(m, "allowDie"); changed = true;
                } else if ("(Lnet/minecraft/world/entity/Entity$RemovalReason;)V".equals(m.desc)
                        && isAny(m.name, "remove", "setRemoved", "m_142687_", "m_142467_")) {
                    injectVoidGuard(m, "allowRemove"); changed = true;
                } else if ("()Z".equals(m.desc) && isAny(m.name, "isInvulnerable")) {
                    wrapReturns(m, Opcodes.IRETURN, "finalizeInvulnerable", "(Ljava/lang/Object;Z)Z"); changed = true;
                } else if ("()Z".equals(m.desc) && isAny(m.name, "canUpdate")) {
                    wrapReturns(m, Opcodes.IRETURN, "finalizeCanUpdate", "(Ljava/lang/Object;Z)Z"); changed = true;
                } else if ("()Z".equals(m.desc) && isAny(m.name, "isImmuneToFire", "fireImmune")) {
                    wrapReturns(m, Opcodes.IRETURN, "finalizeFireImmune", "(Ljava/lang/Object;Z)Z"); changed = true;
                } else if ("(Lnet/minecraft/world/damagesource/DamageSource;F)V".equals(m.desc)
                        && isAny(m.name, "actuallyHurt", "m_6475_")) {
                    injectVoidGuard(m, "allowDie"); changed = true;
                } else if ("()V".equals(m.desc) && isAny(m.name, "tickDeath")) {
                    injectVoidGuard(m, "allowDie"); changed = true;
                }
            }
            if (changed) TRANSFORMED.incrementAndGet();
            return changed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isAny(String value, String... names) {
        for (String n : names) if (n.equals(value)) return true;
        return false;
    }

    private static void wrapReturns(MethodNode m, int returnOpcode, String hookName, String hookDesc) {
        int local = m.maxLocals;
        m.maxLocals += 1;
        for (org.objectweb.asm.tree.AbstractInsnNode insn : m.instructions.toArray()) {
            if (insn.getOpcode() != returnOpcode) continue;
            InsnList list = new InsnList();
            if (returnOpcode == Opcodes.FRETURN) {
                list.add(new VarInsnNode(Opcodes.FSTORE, local));
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(new VarInsnNode(Opcodes.FLOAD, local));
            } else {
                list.add(new VarInsnNode(Opcodes.ISTORE, local));
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(new VarInsnNode(Opcodes.ILOAD, local));
            }
            list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hookName, hookDesc, false));
            list.add(new InsnNode(returnOpcode));
            m.instructions.insertBefore(insn, list);
            m.instructions.remove(insn);
        }
    }

    /**
     * 判断这个类是否可能是实体/玩家子类。
     *
     * <p>依据的是「类里是否声明了实体相关方法」与「父类不是 Object」，
     * 属于通用技术条件，不识别任何模组身份。这样可以覆盖
     * 直接继承 LivingEntity 的第三方实体，以及运行期定义的隐藏类。</p>
     */
    private static boolean isCandidate(ClassNode node) {
        if (node == null) return false;
        if (BASES.contains(node.name) || BASES.contains(node.superName)) return true;
        return isEntityRelated(node);
    }

    /** 只对真正的 Minecraft 实体类及其子类注入，避免误伤 Netty 等第三方类。 */
    private static boolean isEntityRelated(ClassNode node) {
        String n = node.name;
        if (n != null && (n.startsWith("net/minecraft/world/entity/") || n.startsWith("net/minecraft/entity/"))) {
            return true;
        }
        String sup = node.superName;
        if (sup == null) return false;
        if (sup.startsWith("net/minecraft/world/entity/") || sup.startsWith("net/minecraft/entity/")) {
            return true;
        }
        try {
            Class<?> c = Class.forName(sup.replace('/', '.'), false, LoliUniversalPatcher.class.getClassLoader());
            for (Class<?> s = c; s != null; s = s.getSuperclass()) {
                String sn = s.getName();
                if ("net.minecraft.world.entity.Entity".equals(sn) || "net.minecraft.entity.Entity".equals(sn)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }


    private static void injectHealthState(MethodNode m) {
        InsnList insns = new InsnList();
        LabelNode notProtected = new LabelNode();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isProtected", "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, notProtected));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxHealth", "(Ljava/lang/Object;)F", false));
        insns.add(new InsnNode(Opcodes.FRETURN));
        insns.add(notProtected);
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isCondemned", "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
        insns.add(new InsnNode(Opcodes.FCONST_0));
        insns.add(new InsnNode(Opcodes.FRETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectLifeState(MethodNode m, boolean alive) {
        InsnList insns = new InsnList();
        LabelNode notCondemned = new LabelNode();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isCondemned", "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, notCondemned));
        insns.add(new InsnNode(alive ? Opcodes.ICONST_0 : Opcodes.ICONST_1));
        insns.add(new InsnNode(Opcodes.IRETURN));
        insns.add(notCondemned);
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isProtected", "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
        insns.add(new InsnNode(alive ? Opcodes.ICONST_1 : Opcodes.ICONST_0));
        insns.add(new InsnNode(Opcodes.IRETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectSetHealth(MethodNode m) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new VarInsnNode(Opcodes.FLOAD, 1));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "allowSetHealth", "(Ljava/lang/Object;F)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFNE, ok));
        insns.add(new InsnNode(Opcodes.RETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectVoidGuard(MethodNode m, String hook) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hook, "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFNE, ok));
        insns.add(new InsnNode(Opcodes.RETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    /** 同步数据容器类：SynchedEntityData（1.17+）与 EntityDataManager（1.16.5）。 */
    private static boolean isSynchedData(ClassNode node) {
        return "net/minecraft/network/syncher/SynchedEntityData".equals(node.name)
                || "net/minecraft/network/datasync/EntityDataManager".equals(node.name);
    }

    /**
     * 同步数据层：对 SynchedEntityData.get / set 注入钩子。
     *
     * <p>读取生命值时经 {@code fixSynchedGet} 修正（受保护 → 满血；已判死 → 0），
     * 写入生命值时经 {@code allowSynchedSet} 拦截（受保护实体不允许被写成 0）。
     * 这一层覆盖网络同步路径，目标重写 getHealth 也无法绕过。</p>
     */
    /** 直写 DataItem.value / set 时的最终守卫：受保护实体的血量不得偏离最大值。 */
    private static boolean patchDataItemGuard(ClassNode node) {
        boolean changed = false;
        for (MethodNode m : node.methods) {
            if ("(Ljava/lang/Object;)V".equals(m.desc) && isAny(m.name, "m_135397_", "setValue")) {
                InsnList insns = new InsnList();
                insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insns.add(new VarInsnNode(Opcodes.ALOAD, 1));
                insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "allowDataItemSet",
                        "(Ljava/lang/Object;Ljava/lang/Object;)Z", false));
                LabelNode ok = new LabelNode();
                insns.add(new JumpInsnNode(Opcodes.IFNE, ok));
                insns.add(new InsnNode(Opcodes.RETURN));
                insns.add(ok);
                m.instructions.insert(insns);
                changed = true;
            }
        }
        return changed;
    }

    private static boolean patchSynchedData(ClassNode node) {
        boolean changed = false;
        for (MethodNode m : node.methods) {
            if (m.desc == null) continue;
            boolean isGet = m.desc.startsWith("(Lnet/minecraft/network/")
                    && m.desc.endsWith(";)Ljava/lang/Object;");
            boolean isSet = m.desc.startsWith("(Lnet/minecraft/network/")
                    && m.desc.endsWith(";Ljava/lang/Object;)V");
            if (isGet) {
                wrapSynchedGet(m);
                changed = true;
            } else if (isSet) {
                injectSynchedSetGuard(m);
                changed = true;
            }
        }
        return changed;
    }

    private static void wrapSynchedGet(MethodNode m) {
        int local = m.maxLocals;
        m.maxLocals += 1;
        for (org.objectweb.asm.tree.AbstractInsnNode insn : m.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.ARETURN) continue;
            InsnList list = new InsnList();
            list.add(new VarInsnNode(Opcodes.ASTORE, local));
            list.add(new VarInsnNode(Opcodes.ALOAD, 0));
            list.add(new VarInsnNode(Opcodes.ALOAD, 1));
            list.add(new VarInsnNode(Opcodes.ALOAD, local));
            list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "fixSynchedGet",
                    "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false));
            list.add(new InsnNode(Opcodes.ARETURN));
            m.instructions.insertBefore(insn, list);
            m.instructions.remove(insn);
        }
    }

    private static void injectSynchedSetGuard(MethodNode m) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 1));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 2));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "allowSynchedSet",
                "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFNE, ok));
        insns.add(new InsnNode(Opcodes.RETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    /**
     * 运行时守卫：JDK 敏感入口（System.exit / Runtime.halt / attach / 加载原生库）。
     * 只拦截来自外部模组的调用，游戏本体/Forge/JDK/本模组照常放行。
     */
    /**
     * 渲染守卫：已判死实体不渲染；受保护实体强制渲染。
     */
    private static boolean patchRenderGuards(ClassNode node) {
        try {
            if (node == null || node.name == null) return false;
            boolean dispatcher = "net/minecraft/client/renderer/entity/EntityRenderDispatcher".equals(node.name)
                    || "net/minecraft/client/renderer/entity/EntityRendererManager".equals(node.name);
            boolean renderer = "net/minecraft/client/renderer/entity/EntityRenderer".equals(node.name);
            if (!dispatcher && !renderer) return false;
            boolean changed = false;
            for (MethodNode m : node.methods) {
                if (!"shouldRender".equals(m.name)) continue;
                if (m.desc == null || !m.desc.endsWith("Z")) continue;
                if (m.instructions == null) continue;
                InsnList insns = new InsnList();
                LabelNode ok = new LabelNode();
                insns.add(new VarInsnNode(Opcodes.ALOAD, 1));
                insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "com/anotherstar/lolipickaxe/combat/LoliRenderHooks",
                        dispatcher ? "shouldHideRender" : "forceRender", "(Ljava/lang/Object;)Z", false));
                insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
                insns.add(new InsnNode(dispatcher ? Opcodes.ICONST_0 : Opcodes.ICONST_1));
                insns.add(new InsnNode(Opcodes.IRETURN));
                insns.add(ok);
                m.instructions.insert(insns);
                changed = true;
            }
            return changed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void injectAbsorptionGuard(MethodNode m) {
        InsnList insns = new InsnList();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new VarInsnNode(Opcodes.FLOAD, 1));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "com/anotherstar/lolipickaxe/combat/LoliMathGuard", "clampAbsorptionFor",
                "(Ljava/lang/Object;F)F", false));
        insns.add(new VarInsnNode(Opcodes.FSTORE, 1));
        m.instructions.insert(insns);
    }

    private static void injectDamageSanitize(MethodNode m) {
        InsnList insns = new InsnList();
        insns.add(new VarInsnNode(Opcodes.FLOAD, 2));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "com/anotherstar/lolipickaxe/combat/LoliMathGuard", "sanitizeDamage",
                "(F)F", false));
        insns.add(new VarInsnNode(Opcodes.FSTORE, 2));
        m.instructions.insert(insns);
    }

    private static void injectHurtBlock(MethodNode m) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new VarInsnNode(Opcodes.FLOAD, 2));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "com/anotherstar/lolipickaxe/combat/LoliEntityGate", "blockHurt",
                "(Ljava/lang/Object;F)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
        insns.add(new InsnNode(Opcodes.ICONST_0));
        insns.add(new InsnNode(Opcodes.IRETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }
}
