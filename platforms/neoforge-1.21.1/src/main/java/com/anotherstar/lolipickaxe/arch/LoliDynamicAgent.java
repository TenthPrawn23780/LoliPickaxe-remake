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
 * 不改启动参数的动态 Java Agent attach：JNA 调 JNI_GetCreatedJavaVMs + Agent_OnAttach。
 * 失败时静默回退纯 Java；不加载外部 native 文件。
 */
public final class LoliDynamicAgent {
    private static final AtomicBoolean TRIED = new AtomicBoolean(false);
    private static volatile boolean attached;

    private LoliDynamicAgent() {}

    public static boolean isAttached() {
        return attached;
    }

    public static synchronized boolean attach() {
        if (attached) return true;
        if (!TRIED.compareAndSet(false, true)) return attached;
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
            for (int i = 0; i < 30; i++) {
                try {
                    Class<?> bridge = Class.forName("com.anotherstar.lolipickaxe.arch.LoliAgentBridge", true,
                            ClassLoader.getSystemClassLoader());
                    Field field = bridge.getField("instrumentation");
                    if (field.get(null) != null) {
                        attached = true;
                        return true;
                    }
                } catch (Throwable ignored) {
                }
                Thread.sleep(100L);
            }
        } catch (Throwable ignored) {
        }
        return attached;
    }

    private static Path createAgentJar() throws Exception {
        Path file = Files.createTempFile("lolipickaxe-agent", ".jar");
        file.toFile().deleteOnExit();
        Manifest manifest = new Manifest();
        Attributes attributes = manifest.getMainAttributes();
        attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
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
