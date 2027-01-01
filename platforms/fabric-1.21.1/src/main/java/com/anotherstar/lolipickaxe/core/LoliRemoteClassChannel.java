package com.anotherstar.lolipickaxe.core;

import com.anotherstar.lolipickaxe.api.PlatformHolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

/**
 * 远程类替换 / 命令通道：读取配置目录下的命令文件并执行。
 *
 * <p>命令文件 {@code loli-remote.txt} 每行一条：</p>
 * <ul>
 *   <li>{@code eval <base64源码>} — 编译并运行（调用 static run()）；</li>
 *   <li>{@code replace <类名> <base64源码>} — 编译并替换已加载类；</li>
 *   <li>{@code status} — 输出当前状态。</li>
 * </ul>
 */
public final class LoliRemoteClassChannel {

    private LoliRemoteClassChannel() {}

    private static final String FILE = "loli-remote.txt";
    private static volatile int tickCounter;
    private static volatile String lastMessage = "";

    /** 每 20 tick 检查一次命令文件。 */
    public static void tick() {
        if (++tickCounter < 20) return;
        tickCounter = 0;
        try {
            Path dir = PlatformHolder.get().configDir();
            if (dir == null) return;
            Path file = dir.resolve(FILE);
            if (!Files.exists(file)) return;
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            try { Files.deleteIfExists(file); } catch (Throwable ignored) {}
            for (String line : lines) {
                if (line == null || line.trim().isEmpty()) continue;
                handle(line.trim());
            }
        } catch (Throwable ignored) {
        }
    }

    private static void handle(String line) {
        try {
            if (line.equals("status")) {
                lastMessage = "loli-remote: ok";
                return;
            }
            if (line.startsWith("eval ")) {
                String src = decode(line.substring(5).trim());
                Object r = LoliHotCompile.eval("LoliRemoteEval", src);
                lastMessage = "eval ok: " + r;
                return;
            }
            if (line.startsWith("replace ")) {
                String rest = line.substring(8).trim();
                int sp = rest.indexOf(' ');
                if (sp <= 0) { lastMessage = "replace: bad args"; return; }
                String className = rest.substring(0, sp).trim();
                String src = decode(rest.substring(sp + 1).trim());
                boolean ok = LoliMethodPatcher.replaceSource(className, src);
                lastMessage = "replace " + className + ": " + ok;
                return;
            }
            lastMessage = "unknown command";
        } catch (Throwable t) {
            lastMessage = "error: " + t;
        }
    }

    public static String lastMessage() {
        return lastMessage;
    }

    private static String decode(String b64) {
        return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
    }
}
