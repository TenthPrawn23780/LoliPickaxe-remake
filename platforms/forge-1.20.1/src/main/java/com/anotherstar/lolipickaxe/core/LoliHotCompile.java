package com.anotherstar.lolipickaxe.core;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 热编译：用 JDK 内置编译器把源码编译成字节码并在运行时定义类。
 */
public final class LoliHotCompile {

    private LoliHotCompile() {}

    /** 编译单个源文件，返回类名 → 字节码。 */
    public static Map<String, byte[]> compile(String className, String source) {
        Map<String, byte[]> result = new HashMap<String, byte[]>();
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("no system java compiler");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<JavaFileObject>();
        StandardJavaFileManager std = compiler.getStandardFileManager(diagnostics, null, java.nio.charset.StandardCharsets.UTF_8);
        final Map<String, ByteArrayOutputStream> outputs = new HashMap<String, ByteArrayOutputStream>();
        ForwardingJavaFileManager<StandardJavaFileManager> fm = new ForwardingJavaFileManager<StandardJavaFileManager>(std) {
            @Override
            public JavaFileObject getJavaFileForOutput(Location location, String name,
                                                       JavaFileObject.Kind kind, javax.tools.FileObject sibling) {
                final String binary = name;
                return new SimpleJavaFileObject(URI.create("string:///" + binary.replace('.', '/') + kind.extension), kind) {
                    @Override
                    public OutputStream openOutputStream() {
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        outputs.put(binary, out);
                        return out;
                    }
                };
            }
        };
        String binaryName = className;
        int dot = source.indexOf("class ");
        if (dot >= 0) {
            int start = dot + 6;
            while (start < source.length() && Character.isWhitespace(source.charAt(start))) start++;
            int end = start;
            while (end < source.length() && (Character.isJavaIdentifierPart(source.charAt(end)))) end++;
            if (end > start) binaryName = source.substring(start, end);
        }
        final String sourceName = binaryName;
        JavaFileObject sourceObj = new SimpleJavaFileObject(
                URI.create("string:///" + sourceName.replace('.', '/') + ".java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        List<JavaFileObject> units = new ArrayList<JavaFileObject>();
        units.add(sourceObj);
        StringWriterWriter writer = new StringWriterWriter();
        Boolean ok = compiler.getTask(writer, fm, diagnostics, null, null, units).call();
        try { fm.close(); } catch (Throwable ignored) {}
        try { std.close(); } catch (Throwable ignored) {}
        if (!Boolean.TRUE.equals(ok)) {
            StringBuilder sb = new StringBuilder("compile failed: ");
            for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
                sb.append("\n").append(d.getMessage(null));
            }
            sb.append("\n").append(writer.toString());
            throw new IllegalStateException(sb.toString());
        }
        for (Map.Entry<String, ByteArrayOutputStream> e : outputs.entrySet()) {
            result.put(e.getKey(), e.getValue().toByteArray());
        }
        return result;
    }

    /** 运行时定义类。 */
    public static Class<?> define(String className, byte[] bytes) {
        return new Loader().define(className, bytes);
    }

    /** 编译并执行：类含 static void run() / main(String[]) 时调用。 */
    public static Object eval(String className, String source) {
        String binary = className;
        int dot = source.indexOf("class ");
        if (dot >= 0) {
            int start = dot + 6;
            while (start < source.length() && Character.isWhitespace(source.charAt(start))) start++;
            int end = start;
            while (end < source.length() && Character.isJavaIdentifierPart(source.charAt(end))) end++;
            if (end > start) binary = source.substring(start, end);
        }
        Map<String, byte[]> map = compile(binary, source);
        byte[] bytes = map.get(binary);
        if (bytes == null && !map.isEmpty()) bytes = map.values().iterator().next();
        if (bytes == null) throw new IllegalStateException("no output class");
        Class<?> cls = define(binary, bytes);
        try {
            java.lang.reflect.Method run = cls.getMethod("run");
            return run.invoke(null);
        } catch (Throwable ignored) {
        }
        try {
            java.lang.reflect.Method main = cls.getMethod("main", String[].class);
            return main.invoke(null, (Object) new String[0]);
        } catch (Throwable ignored) {
        }
        return cls;
    }

    private static final class StringWriterWriter extends java.io.StringWriter {
    }

    private static final class Loader extends ClassLoader {
        Loader() {
            super(LoliHotCompile.class.getClassLoader());
        }
        Class<?> define(String name, byte[] bytes) {
            return defineClass(name, bytes, 0, bytes.length);
        }
    }
}
