package com.anotherstar.lolipickaxe.arch;

import com.sun.jna.Function;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * 双入口 Java Agent：
 * <ol>
 *   <li>premain：启动参数 {@code -javaagent:mods/LoliPickaxe.jar} 时由 JVM 直接调用；</li>
 *   <li>agentmain：运行期自附着（{@code VirtualMachine.attach(自身 pid)} → {@code loadAgent}）。</li>
 * </ol>
 *
 * <p>自附着失败时回退到 JNA 直接调用 {@code Agent_OnAttach}；再失败则静默回退纯 Java。</p>
 */
public final class LoliDynamicAgent {
    private static final AtomicBoolean TRIED = new AtomicBoolean(false);
    private static volatile boolean attached;

    static {
        // 允许 Java 9+ 自附着（必须在 VirtualMachine 类加载前设置）。
        try {
            System.setProperty("jdk.attach.allowAttachSelf", "true");
        } catch (Throwable ignored) {
        }
    }

    private LoliDynamicAgent() {}

    public static boolean isAttached() {
        return attached;
    }

    public static synchronized boolean attach() {
        if (attached) return true;
        if (!TRIED.compareAndSet(false, true)) return attached;
        // 入口①：premain 已通过 -javaagent 注入 Instrumentation。
        try {
            if (instrumentation() != null) {
                attached = true;
                return true;
            }
        } catch (Throwable ignored) {
        }
        // 入口②：agentmain 自附着（VirtualMachine.attach 自己）。
        try {
            if (selfAttach()) {
                attached = true;
                return true;
            }
        } catch (Throwable ignored) {
        }
        // 入口③：JNA 直接调用 Agent_OnAttach。
        try {
            Function getVms = Function.getFunction("jvm", "JNI_GetCreatedJavaVMs");
            PointerByReference vmRef = new PointerByReference();
            IntByReference count = new IntByReference();
            int rc = getVms.invokeInt(new Object[]{vmRef, 1, count});
            if (rc != 0 || count.getValue() < 1) return false;
            Pointer vm = vmRef.getValue();
            Path agentJar = createAgentJar();
            Function attach = Function.getFunction("instrument", "Agent_OnAttach");
            int arc = attach.invokeInt(new Object[]{vm, agentJar.toString(), Pointer.NULL});
            if (arc != 0) return false;
            if (waitForBridge()) attached = true;
        } catch (Throwable ignored) {
        }
        return attached;
    }

    /** 自附着：通过 JDK 的 VirtualMachine API 加载自身 agent jar。 */
    private static boolean selfAttach() {
        try {
            String name = java.lang.management.ManagementFactory.getRuntimeMXBean().getName();
            int at = name.indexOf('@');
            String pid = at > 0 ? name.substring(0, at) : name;
            Path agentJar = createAgentJar();
            Class<?> vmClass = Class.forName("com.sun.tools.attach.VirtualMachine");
            Object vm = vmClass.getMethod("attach", String.class).invoke(null, pid);
            try {
                vmClass.getMethod("loadAgent", String.class).invoke(vm, agentJar.toString());
            } finally {
                try {
                    vmClass.getMethod("detach").invoke(vm);
                } catch (Throwable ignored) {
                }
            }
            return waitForBridge();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean waitForBridge() {
        for (int i = 0; i < 30; i++) {
            try {
                if (instrumentation() != null) return true;
            } catch (Throwable ignored) {
            }
            try {
                Thread.sleep(100L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    private static Path createAgentJar() throws Exception {
        Path file = Files.createTempFile("lolipickaxe-agent", ".jar");
        file.toFile().deleteOnExit();
        Manifest manifest = new Manifest();
        Attributes attributes = manifest.getMainAttributes();
        attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attributes.putValue("Premain-Class", "com.anotherstar.lolipickaxe.arch.LoliAgentBridge");
        attributes.putValue("Agent-Class", "com.anotherstar.lolipickaxe.arch.LoliAgentBridge");
        attributes.putValue("Can-Retransform-Classes", "true");
        attributes.putValue("Can-Redefine-Classes", "true");
        byte[] bytes = readResource("com/anotherstar/lolipickaxe/arch/LoliAgentBridge.class");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(file), manifest)) {
            JarEntry entry = new JarEntry("com/anotherstar/lolipickaxe/arch/LoliAgentBridge.class");
            out.putNextEntry(entry);
            out.write(bytes);
            out.closeEntry();
        }
        return file;
    }

    private static byte[] readResource(String name) throws Exception {
        InputStream in = LoliDynamicAgent.class.getClassLoader().getResourceAsStream(name);
        if (in == null) throw new IllegalStateException("missing resource " + name);
        try (InputStream input = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = input.read(buf)) >= 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    public static java.lang.instrument.Instrumentation instrumentation() {
        try {
            Class<?> bridge = Class.forName("com.anotherstar.lolipickaxe.arch.LoliAgentBridge", true,
                    ClassLoader.getSystemClassLoader());
            Field field = bridge.getField("instrumentation");
            Object value = field.get(null);
            if (value instanceof java.lang.instrument.Instrumentation) {
                return (java.lang.instrument.Instrumentation) value;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

}
