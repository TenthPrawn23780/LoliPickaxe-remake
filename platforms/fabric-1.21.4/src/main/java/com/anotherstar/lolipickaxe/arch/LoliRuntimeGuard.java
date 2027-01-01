package com.anotherstar.lolipickaxe.arch;

import java.util.Locale;

/**
 * 运行时守卫：阻止外部模组通过 System.exit/halt 退出进程、外部 attach、
 * 以及加载非白名单原生库。
 *
 * <p>依据的是「调用来源」这一通用条件：来自游戏本体/Forge/JDK/本模组的调用放行，
 * 其余来源的敏感调用被拒绝。不识别任何模组身份。</p>
 */
public final class LoliRuntimeGuard {

    private LoliRuntimeGuard() {}

    private static final String[] DLL_WHITELIST = {
            "lwjgl", "glfw", "openal", "jemalloc", "freetype", "stb", "java", "jvm", "awt", "net", "nio",
            "zip", "sunec", "j2pkcs11", "management", "instrument", "attach", "jdwp", "dt_socket", "dt_shmem",
            "prefs", "verify", "jsound", "fontmanager", "jawt", "kernel32", "user32", "gdi32", "opengl32",
            "win32u", "ntdll", "advapi32", "shell32", "ole32", "comdlg32", "version", "ucrtbase", "msvcrt",
            "comctl32", "imm32", "secur32", "crypt32", "netapi32", "userenv", "ws2_32", "iphlpapi", "psapi",
            "dbghelp", "dbgeng", "rpcrt4", "oleaut32", "hid", "setupapi", "d3d", "dxgi", "d3dcompiler",
            "dwmapi", "uxtheme", "winmm", "gdiplus", "bcrypt", "ncrypt", "cryptbase", "cfgmgr32", "powrprof",
            "propsys", "shlwapi", "wintrust", "mswsock", "wldap32", "sspicli", "samcli", "netutils", "wkscli",
            "srvcli", "logoncli", "dsrole", "activeds", "adsldpc", "credui", "mpr", "ntasn1", "ntdsapi",
            "samlib", "schannel", "sechost", "msvfw32", "avifil32", "avicap32", "msacm32", "wininet", "winhttp",
            "urlmon", "cryptnet", "cryptsp", "d3d11", "dxva2", "d3d9", "glu32", "msimg32", "lz32", "winspool",
            "odbc32", "oledlg", "d3d12", "vulkan", "gl", "egl", "gles"
    };

    /** 是否阻止这次退出调用。 */
    public static boolean shouldBlockExit(int code) {
        try {
            if (!fromForeignMod()) return false;
            // 外部模组的退出请求：拒绝
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 是否阻止这次 attach 调用。 */
    public static boolean shouldBlockAttach() {
        try {
            return fromForeignMod();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 是否允许加载该原生库。 */
    public static boolean allowLibrary(String name) {
        if (name == null || name.isEmpty()) return true;
        String lower = name.toLowerCase(Locale.ROOT);
        for (String k : DLL_WHITELIST) {
            if (lower.contains(k)) return true;
        }
        try {
            if (!fromForeignMod()) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * 判断调用栈里第一个非 JDK 帧是否来自外部模组。
     * 游戏本体、Forge、JDK、本模组 → false；其它 → true。
     */
    private static boolean fromForeignMod() {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        for (StackTraceElement e : stack) {
            String cn = e.getClassName();
            if (cn.startsWith("java.lang.Thread") || cn.startsWith("java.lang.System")
                    || cn.startsWith("java.lang.Runtime") || cn.startsWith("java.lang.ClassLoader")
                    || cn.startsWith("com.anotherstar.lolipickaxe.arch.LoliRuntimeGuard")) {
                continue;
            }
            if (cn.startsWith("net.minecraft.") || cn.startsWith("net.minecraftforge.")
                    || cn.startsWith("cpw.mods.") || cn.startsWith("com.anotherstar.lolipickaxe.")
                    || cn.startsWith("java.") || cn.startsWith("javax.")
                    || cn.startsWith("sun.") || cn.startsWith("jdk.") || cn.startsWith("com.sun.")) {
                return false;
            }
            return true;
        }
        return false;
    }
}
