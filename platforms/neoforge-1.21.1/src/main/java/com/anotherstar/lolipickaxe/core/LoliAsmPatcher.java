package com.anotherstar.lolipickaxe.core;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** 只改写原版 Entity/LivingEntity 的通用保护钩子；不按模组名、不引用其他模组类。 */
final class LoliAsmPatcher {
    private static final String HOOKS = "com/anotherstar/lolipickaxe/core/LoliTransformHooks";

    private LoliAsmPatcher() {}

    static boolean patch(ClassNode node) {
        boolean entity = "net/minecraft/world/entity/Entity".equals(node.name);
        boolean living = "net/minecraft/world/entity/LivingEntity".equals(node.name);
        boolean lookup = "net/minecraft/world/level/entity/EntityLookup".equals(node.name);
        boolean section = "net/minecraft/world/level/entity/EntitySection".equals(node.name);
        if (!entity && !living && !lookup && !section) return false;
        boolean changed = false;
        for (MethodNode m : node.methods) {
            if (entity && "(Lnet/minecraft/world/entity/Entity$RemovalReason;)V".equals(m.desc)
                    && isAny(m.name, "remove", "setRemoved", "m_142687_", "m_142467_")) {
                injectVoidGuard(m, "allowRemove", "(Ljava/lang/Object;)Z", false);
                changed = true;
            }
            if (living && "()F".equals(m.desc) && isAny(m.name, "getHealth", "m_21223_")) {
                injectCondemnedHealth(m);
                changed = true;
            }
            if (living && "()F".equals(m.desc) && isAny(m.name, "getMaxHealth", "m_21233_")) {
                wrapFloatReturns(m, "finalizeMaxHealth");
                changed = true;
            }
            if (living && "(F)V".equals(m.desc) && isAny(m.name, "setHealth", "m_21153_")) {
                injectSetHealth(m);
                changed = true;
            }
            if (living && "(Lnet/minecraft/world/damagesource/DamageSource;)V".equals(m.desc)
                    && isAny(m.name, "die", "m_6667_")) {
                injectVoidGuard(m, "allowDie", "(Ljava/lang/Object;)Z", false);
                changed = true;
            }
            if ((entity || living) && "(Lnet/minecraft/world/damagesource/DamageSource;)Z".equals(m.desc)
                    && isAny(m.name, "isInvulnerableTo", "m_6673_")) {
                injectInvulnerable(m, false);
                changed = true;
            }
            if ((entity || living) && "()Z".equals(m.desc)
                    && isAny(m.name, "isInvulnerable", "m_132674_", "m_20147_")) {
                injectInvulnerable(m, true);
                changed = true;
            }
            if (lookup && "(Lnet/minecraft/world/level/entity/EntityAccess;)V".equals(m.desc)
                    && isAny(m.name, "remove", "m_156822_")) {
                injectRemoveFromCollection(m, false);
                changed = true;
            }
            if (section && "(Lnet/minecraft/world/level/entity/EntityAccess;)Z".equals(m.desc)
                    && isAny(m.name, "remove", "m_188355_")) {
                injectRemoveFromCollection(m, true);
                changed = true;
            }
            if ((entity || living) && "()Z".equals(m.desc)
                    && isAny(m.name, "isAlive", "m_6084_")) {
                injectLifeState(m, true);
                changed = true;
            }
            if (living && "()Z".equals(m.desc)
                    && isAny(m.name, "isDeadOrDying", "m_21224_")) {
                injectLifeState(m, false);
                changed = true;
            }
            if ((entity || living) && "()Z".equals(m.desc)
                    && isAny(m.name, "isRemoved", "m_213877_")) {
                injectLifeState(m, false);
                changed = true;
            }
        }
        return changed;
    }

    private static boolean isAny(String value, String... names) {
        for (String n : names) if (n.equals(value)) return true;
        return false;
    }

    private static void injectVoidGuard(MethodNode m, String hook, String desc, boolean passFloat) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hook, desc, false));
        insns.add(new JumpInsnNode(Opcodes.IFNE, ok));
        insns.add(new InsnNode(Opcodes.RETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectRemoveFromCollection(MethodNode m, boolean returnsBoolean) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 1));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "allowRemove",
                "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFNE, ok));
        if (returnsBoolean) {
            insns.add(new InsnNode(Opcodes.ICONST_0));
            insns.add(new InsnNode(Opcodes.IRETURN));
        } else {
            insns.add(new InsnNode(Opcodes.RETURN));
        }
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void wrapFloatReturns(MethodNode m, String hookName) {
        int local = m.maxLocals;
        m.maxLocals += 1;
        for (AbstractInsnNode insn : m.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.FRETURN) continue;
            InsnList list = new InsnList();
            list.add(new VarInsnNode(Opcodes.FSTORE, local));
            list.add(new VarInsnNode(Opcodes.ALOAD, 0));
            list.add(new VarInsnNode(Opcodes.FLOAD, local));
            list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hookName, "(Ljava/lang/Object;F)F", false));
            list.add(new InsnNode(Opcodes.FRETURN));
            m.instructions.insertBefore(insn, list);
            m.instructions.remove(insn);
        }
    }

    private static void injectCondemnedHealth(MethodNode m) {
        InsnList insns = new InsnList();
        LabelNode notProtected = new LabelNode();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isProtected",
                "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, notProtected));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxHealth",
                "(Ljava/lang/Object;)F", false));
        insns.add(new InsnNode(Opcodes.FRETURN));
        insns.add(notProtected);
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isCondemned",
                "(Ljava/lang/Object;)Z", false));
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
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isCondemned",
                "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, notCondemned));
        insns.add(new InsnNode(alive ? Opcodes.ICONST_0 : Opcodes.ICONST_1));
        insns.add(new InsnNode(Opcodes.IRETURN));
        insns.add(notCondemned);
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isProtected",
                "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
        insns.add(new InsnNode(alive ? Opcodes.ICONST_1 : Opcodes.ICONST_0));
        insns.add(new InsnNode(Opcodes.IRETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectProtectedReturn(MethodNode m, boolean value) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isProtected",
                "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
        insns.add(new InsnNode(value ? Opcodes.ICONST_1 : Opcodes.ICONST_0));
        insns.add(new InsnNode(Opcodes.IRETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectInvulnerable(MethodNode m, boolean noArg) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isProtected",
                "(Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
        insns.add(new InsnNode(Opcodes.ICONST_1));
        insns.add(new InsnNode(Opcodes.IRETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectSetHealth(MethodNode m) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new VarInsnNode(Opcodes.FLOAD, 1));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "allowSetHealth",
                "(Ljava/lang/Object;F)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFNE, ok));
        insns.add(new InsnNode(Opcodes.RETURN));
        insns.add(ok);
        m.instructions.insert(insns);
    }
}
