package com.anotherstar.lolipickaxe.nativemixin;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 自研 NativeMixin 引擎：不依赖外部 Mixin，直接基于 ASM 注入。
 *
 * <p>支持 {@code @LoliMixin} + {@code @LoliInject}（HEAD / RETURN）。</p>
 */
public final class LoliNativeMixinEngine {

    private LoliNativeMixinEngine() {}

    private static final class Entry {
        final Class<?> mixinClass;
        final Method handler;
        final String[] methods;
        final String desc;
        final String at;
        Entry(Class<?> mixinClass, Method handler, String[] methods, String desc, String at) {
            this.mixinClass = mixinClass;
            this.handler = handler;
            this.methods = methods;
            this.desc = desc;
            this.at = at;
        }
    }

    private static final Map<String, List<Entry>> REGISTRY = new ConcurrentHashMap<String, List<Entry>>();
    private static volatile boolean demoRegistered;

    public static void register(Class<?> mixinClass) {
        if (mixinClass == null) return;
        LoliMixin mixin = mixinClass.getAnnotation(LoliMixin.class);
        if (mixin == null) return;
        for (Method m : mixinClass.getDeclaredMethods()) {
            LoliInject inject = m.getAnnotation(LoliInject.class);
            if (inject == null) continue;
            Entry e = new Entry(mixinClass, m, inject.methods(), inject.desc(), inject.at());
            for (String target : mixin.targets()) {
                REGISTRY.computeIfAbsent(target, k -> new ArrayList<Entry>()).add(e);
            }
        }
    }

    private static void ensureDemo() {
        if (demoRegistered) return;
        demoRegistered = true;
        try {
            register(Class.forName("com.anotherstar.lolipickaxe.nativemixin.LoliNativeDemoMixin"));
        } catch (Throwable ignored) {
        }
    }

    /** 对目标类应用所有已注册的 NativeMixin。 */
    public static boolean apply(ClassNode node) {
        if (node == null || node.name == null) return false;
        ensureDemo();
        List<Entry> entries = REGISTRY.get(node.name);
        if (entries == null || entries.isEmpty()) return false;
        boolean changed = false;
        for (MethodNode m : node.methods) {
            for (Entry e : entries) {
                if (!matches(m, e)) continue;
                if ("HEAD".equalsIgnoreCase(e.at)) {
                    injectHead(m, e);
                    changed = true;
                } else if ("RETURN".equalsIgnoreCase(e.at)) {
                    injectReturn(m, e);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static boolean matches(MethodNode m, Entry e) {
        if (e.desc != null && !e.desc.isEmpty() && !e.desc.equals(m.desc)) return false;
        for (String name : e.methods) {
            if (name.equals(m.name)) return true;
        }
        return false;
    }

    private static void injectHead(MethodNode m, Entry e) {
        InsnList insns = new InsnList();
        LabelNode ok = new LabelNode();
        insns.add(new LdcInsnNode(e.handler.getName()));
        insns.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insns.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "com/anotherstar/lolipickaxe/nativemixin/LoliNativeMixinEngine",
                "dispatchHead", "(Ljava/lang/String;Ljava/lang/Object;)Z", false));
        insns.add(new JumpInsnNode(Opcodes.IFEQ, ok));
        pushDefaultReturn(insns, Type.getReturnType(m.desc));
        insns.add(ok);
        m.instructions.insert(insns);
    }

    private static void injectReturn(MethodNode m, Entry e) {
        Type ret = Type.getReturnType(m.desc);
        if (ret.getSort() == Type.VOID) {
            for (AbstractInsnNode insn : m.instructions.toArray()) {
                if (insn.getOpcode() != Opcodes.RETURN) continue;
                InsnList list = new InsnList();
                list.add(new LdcInsnNode(e.handler.getName()));
                list.add(new VarInsnNode(Opcodes.ALOAD, 0));
                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "com/anotherstar/lolipickaxe/nativemixin/LoliNativeMixinEngine",
                        "dispatchReturnV", "(Ljava/lang/String;Ljava/lang/Object;)V", false));
                m.instructions.insertBefore(insn, list);
            }
            return;
        }
        for (AbstractInsnNode insn : m.instructions.toArray()) {
            if (insn.getOpcode() != ret.getOpcode(Opcodes.IRETURN)) continue;
            int local = m.maxLocals;
            m.maxLocals += 2;
            InsnList list = new InsnList();
            storeReturn(list, ret, local);
            list.add(new LdcInsnNode(e.handler.getName()));
            list.add(new VarInsnNode(Opcodes.ALOAD, 0));
            loadReturnAsDoubleOrObject(list, ret, local);
            if (ret.getSort() == Type.FLOAT || ret.getSort() == Type.INT
                    || ret.getSort() == Type.BOOLEAN || ret.getSort() == Type.SHORT
                    || ret.getSort() == Type.BYTE || ret.getSort() == Type.CHAR
                    || ret.getSort() == Type.DOUBLE) {
                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "com/anotherstar/lolipickaxe/nativemixin/LoliNativeMixinEngine",
                        "dispatchReturnD", "(Ljava/lang/String;Ljava/lang/Object;D)D", false));
                convertFromDouble(list, ret);
            } else if (ret.getSort() == Type.LONG) {
                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "com/anotherstar/lolipickaxe/nativemixin/LoliNativeMixinEngine",
                        "dispatchReturnJ", "(Ljava/lang/String;Ljava/lang/Object;J)J", false));
            } else {
                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "com/anotherstar/lolipickaxe/nativemixin/LoliNativeMixinEngine",
                        "dispatchReturnO", "(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false));
                if (ret.getSort() == Type.OBJECT || ret.getSort() == Type.ARRAY) {
                    list.add(new org.objectweb.asm.tree.TypeInsnNode(Opcodes.CHECKCAST, ret.getInternalName()));
                }
            }
            m.instructions.insertBefore(insn, list);
        }
    }

    private static void pushDefaultReturn(InsnList insns, Type ret) {
        switch (ret.getSort()) {
            case Type.VOID: insns.add(new InsnNode(Opcodes.RETURN)); break;
            case Type.BOOLEAN: case Type.INT: case Type.SHORT: case Type.BYTE: case Type.CHAR:
                insns.add(new InsnNode(Opcodes.ICONST_0)); insns.add(new InsnNode(Opcodes.IRETURN)); break;
            case Type.LONG: insns.add(new InsnNode(Opcodes.LCONST_0)); insns.add(new InsnNode(Opcodes.LRETURN)); break;
            case Type.FLOAT: insns.add(new InsnNode(Opcodes.FCONST_0)); insns.add(new InsnNode(Opcodes.FRETURN)); break;
            case Type.DOUBLE: insns.add(new InsnNode(Opcodes.DCONST_0)); insns.add(new InsnNode(Opcodes.DRETURN)); break;
            default: insns.add(new InsnNode(Opcodes.ACONST_NULL)); insns.add(new InsnNode(Opcodes.ARETURN)); break;
        }
    }

    private static void storeReturn(InsnList list, Type ret, int local) {
        switch (ret.getSort()) {
            case Type.BOOLEAN: case Type.INT: case Type.SHORT: case Type.BYTE: case Type.CHAR:
                list.add(new VarInsnNode(Opcodes.ISTORE, local)); break;
            case Type.LONG: list.add(new VarInsnNode(Opcodes.LSTORE, local)); break;
            case Type.FLOAT: list.add(new VarInsnNode(Opcodes.FSTORE, local)); break;
            case Type.DOUBLE: list.add(new VarInsnNode(Opcodes.DSTORE, local)); break;
            default: list.add(new VarInsnNode(Opcodes.ASTORE, local)); break;
        }
    }

    private static void loadReturnAsDoubleOrObject(InsnList list, Type ret, int local) {
        switch (ret.getSort()) {
            case Type.BOOLEAN: case Type.INT: case Type.SHORT: case Type.BYTE: case Type.CHAR:
                list.add(new VarInsnNode(Opcodes.ILOAD, local));
                list.add(new InsnNode(Opcodes.I2D)); break;
            case Type.LONG:
                list.add(new VarInsnNode(Opcodes.LLOAD, local)); break;
            case Type.FLOAT:
                list.add(new VarInsnNode(Opcodes.FLOAD, local));
                list.add(new InsnNode(Opcodes.F2D)); break;
            case Type.DOUBLE:
                list.add(new VarInsnNode(Opcodes.DLOAD, local)); break;
            default:
                list.add(new VarInsnNode(Opcodes.ALOAD, local)); break;
        }
    }

    private static void convertFromDouble(InsnList list, Type ret) {
        switch (ret.getSort()) {
            case Type.BOOLEAN: case Type.INT: case Type.SHORT: case Type.BYTE: case Type.CHAR:
                list.add(new InsnNode(Opcodes.D2I)); break;
            case Type.FLOAT:
                list.add(new InsnNode(Opcodes.D2F)); break;
            default:
                break;
        }
    }

    /* ---------------- 运行时调度 ---------------- */

    private static Object findHandler(String name) {
        ensureDemo();
        for (List<Entry> list : REGISTRY.values()) {
            for (Entry e : list) {
                if (e.handler.getName().equals(name)) return e;
            }
        }
        return null;
    }

    public static boolean dispatchHead(String handler, Object target) {
        Entry e = (Entry) findHandler(handler);
        if (e == null) return false;
        try {
            CallbackInfo ci = new CallbackInfo();
            Class<?>[] params = e.handler.getParameterTypes();
            if (params.length == 2) {
                e.handler.invoke(null, target, ci);
            } else {
                e.handler.invoke(null, target);
            }
            return ci.isCancelled();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void dispatchReturnV(String handler, Object target) {
        Entry e = (Entry) findHandler(handler);
        if (e == null) return;
        try {
            e.handler.invoke(null, target);
        } catch (Throwable ignored) {
        }
    }

    public static double dispatchReturnD(String handler, Object target, double value) {
        Entry e = (Entry) findHandler(handler);
        if (e == null) return value;
        try {
            Class<?>[] params = e.handler.getParameterTypes();
            Object r;
            if (params.length >= 2 && params[params.length - 1] == double.class) {
                r = e.handler.invoke(null, target, Double.valueOf(value));
            } else {
                r = e.handler.invoke(null, target, Double.valueOf(value));
            }
            return r instanceof Number ? ((Number) r).doubleValue() : value;
        } catch (Throwable ignored) {
            return value;
        }
    }

    public static long dispatchReturnJ(String handler, Object target, long value) {
        Entry e = (Entry) findHandler(handler);
        if (e == null) return value;
        try {
            Object r = e.handler.invoke(null, target, Long.valueOf(value));
            return r instanceof Number ? ((Number) r).longValue() : value;
        } catch (Throwable ignored) {
            return value;
        }
    }

    public static Object dispatchReturnO(String handler, Object target, Object value) {
        Entry e = (Entry) findHandler(handler);
        if (e == null) return value;
        try {
            return e.handler.invoke(null, target, value);
        } catch (Throwable ignored) {
            return value;
        }
    }
}
