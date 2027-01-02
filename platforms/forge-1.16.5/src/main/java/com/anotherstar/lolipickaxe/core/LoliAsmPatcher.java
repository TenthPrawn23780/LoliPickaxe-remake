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
        boolean entity = "net/minecraft/entity/Entity".equals(node.name);
        boolean living = "net/minecraft/entity/LivingEntity".equals(node.name);
        if (!entity && !living) return false;
        boolean changed = false;
        for (MethodNode m : node.methods) {
            if (entity && "()V".equals(m.desc) && "remove".equals(m.name)) {
                injectVoidGuard(m, "allowRemove");
                changed = true;
            }
            if (living && "()F".equals(m.desc) && "getHealth".equals(m.name)) {
                injectCondemnedHealth(m);
                changed = true;
            }
            if (living && "()F".equals(m.desc) && "getMaxHealth".equals(m.name)) {
                wrapFloatReturns(m, "finalizeMaxHealth");
                changed = true;
            }
            if ((entity || living) && "()Z".equals(m.desc) && "isAlive".equals(m.name)) {
                injectLifeState(m, true);
                changed = true;
            }
            if (living && "()Z".equals(m.desc) && ("isDeadOrDying".equals(m.name) || "isDead".equals(m.name))) {
                injectLifeState(m, false);
                changed = true;
            }
            if ((entity || living) && "()Z".equals(m.desc) && "isRemoved".equals(m.name)) {
                injectLifeState(m, false);
                changed = true;
            }
            if (living && "(F)V".equals(m.desc) && "setHealth".equals(m.name)) {
                injectSetHealth(m);
                changed = true;
            }
            if (living && "(Lnet/minecraft/util/DamageSource;)V".equals(m.desc)
                    && ("onDeath".equals(m.name) || "die".equals(m.name))) {
                injectVoidGuard(m, "allowDie");
                changed = true;
            }
            if ((entity || living) && "(Lnet/minecraft/util/DamageSource;)Z".equals(m.desc)
                    && ("isInvulnerableTo".equals(m.name) || "func_180431_b".equals(m.name))) {
                injectInvulnerable(m);
                changed = true;
            }
            if ((entity || living) && "()Z".equals(m.desc)
                    && ("isInvulnerable".equals(m.name) || "func_180431_b".equals(m.name))) {
                injectInvulnerable(m);
                changed = true;
            }
        }
        return changed;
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

    private static void injectInvulnerable(MethodNode m) {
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
