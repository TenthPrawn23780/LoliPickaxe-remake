package com.anotherstar.lolipickaxe.client;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * 服务器下发的「崩溃 / 蓝屏 / 无响应」打击（实装版）。
 * 与旧的恶作剧画面不同，这里是真实效果：
 * - {@link #EXIT}：真正断开与服务器的连接（效果等同连接丢失）；
 * - {@link #BLUE_SCREEN} / {@link #FAIL_RESPOND}：无法关闭的全屏画面，只能结束游戏进程。
 * 是否触发、触发条件由服务端配置决定。
 */
public final class ClientEffects {

    public static final int BLUE_SCREEN = 0;
    public static final int EXIT = 1;
    public static final int FAIL_RESPOND = 2;
    public static final int REMOVE_ENTITY = 3;
    public static final int REMOVE_NON_ENTITY = 4;

    private ClientEffects() {}

    public static void show(int type, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (type >= 200000) {
            final int entityId = type - 200000;
            mc.execute(() -> markClientProtected(mc, entityId));
            return;
        }
        if (type >= 100000) {
            final int entityId = type - 100000;
            final float health = ticks / 100.0F;
            mc.execute(() -> setEntityHealthById(mc, entityId, health));
            return;
        }
        if (type == REMOVE_ENTITY) {
            mc.execute(() -> removeEntityById(mc, ticks));
            return;
        }
        if (type == REMOVE_NON_ENTITY) {
            mc.execute(() -> removeNonEntityById(mc, ticks));
            return;
        }
        // 氪金萝莉持有者无视崩溃 / 蓝屏 / 无响应（含背包、光标、合成栏、饰品栏）。
        if (mc.player != null && com.anotherstar.lolipickaxe.combat.Protection.isUltimateHolder(mc.player)) return;
        mc.execute(() -> {
            if (type == EXIT) {
                exitGame(mc);
            } else if (type == BLUE_SCREEN) {
                if (!tryBlueScreen(mc)) exitGame(mc);
            } else {
                if (type == FAIL_RESPOND) startBusyThreads();
                mc.displayGuiScreen(new LockedScreen(type));
            }
        });
    }

    /** 崩溃/退出打击：直接退出游戏进程（对应原版 exitJava）。 */
    private static void exitGame(Minecraft mc) {
        System.exit(0);
    }

    /** 真实蓝屏：把内嵌 BlueScreen.exe 写到游戏目录并启动；非 Windows 或失败时回退全屏画面。 */
    private static boolean tryBlueScreen(Minecraft mc) {
        try (InputStream in = ClientEffects.class.getResourceAsStream("/assets/lolipickaxe/BlueScreen.exe")) {
            if (in == null) return false;
            File out = new File(mc.gameDir, "BlueScreen.exe");
            Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Runtime.getRuntime().exec(new String[]{out.getAbsolutePath()});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 无响应：按原版行为启动 CPU 占满线程；默认配置开启。 */
    private static void startBusyThreads() {
        int count = Math.max(1, Runtime.getRuntime().availableProcessors());
        for (int i = 0; i < count; i++) {
            Thread thread = new Thread(() -> {
                while (true) {
                    // 故意空转，复刻原版 failRespond 效果。
                }
            }, "loli-fail-respond-" + i);
            thread.setDaemon(false);
            thread.start();
        }
    }

    /** Java 8 没有 String.repeat，自己拼点。 */
    private static String dots(int count) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < count; i++) out.append('.');
        return out.toString();
    }

    /** 蓝屏 / 未响应：全屏、无法关闭，ESC 与点击均无效。 */
    private static final class LockedScreen extends Screen {

        private final int type;

        private LockedScreen(int type) {
            super(new StringTextComponent("LoliPickaxe"));
            this.type = type;
        }

        @Override
        public void tick() {
            // 永不自动关闭。
        }

        @Override
        public void render(MatrixStack matrixStack, int mouseX, int mouseY, float partialTick) {
            if (type == BLUE_SCREEN) {
                GuiCompat.fill(matrixStack, 0, 0, width, height, 0xFF0000AA);
                GuiCompat.drawCenteredString(font, matrixStack, ":( 你的设备遇到问题，需要重新启动。", width / 2, height / 2 - 40, 0xFFFFFFFF);
                GuiCompat.drawCenteredString(font, matrixStack, "错误代码: LOLI_BLUE_SCREEN", width / 2, height / 2 - 20, 0xFFDDDDFF);
                GuiCompat.drawCenteredString(font, matrixStack, "氪金萝莉正在收集错误信息……", width / 2, height / 2 + 4, 0xFFBBBBFF);
                GuiCompat.drawCenteredString(font, matrixStack, "此画面无法关闭，请结束游戏进程", width / 2, height / 2 + 40, 0xFF9999CC);
            } else {
                GuiCompat.fill(matrixStack, 0, 0, width, height, 0xFF303030);
                GuiCompat.drawCenteredString(font, matrixStack, "程序未响应", width / 2, height / 2 - 20, 0xFFFFFFFF);
                GuiCompat.drawCenteredString(font, matrixStack, "氪金萝莉没有响应。", width / 2, height / 2 + 4, 0xFFCCCCCC);
                long dotCount = (System.currentTimeMillis() / 400L) % 4L;
                GuiCompat.drawCenteredString(font, matrixStack, "等待响应中" + dots((int) dotCount),
                        width / 2, height / 2 + 28, 0xFFAAAAAA);
                GuiCompat.drawCenteredString(font, matrixStack, "此画面无法关闭，请结束游戏进程", width / 2, height / 2 + 56, 0xFF888888);
            }
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            // 吞掉包括 ESC 在内的所有按键。
            return true;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return true;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
            return true;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }
    }

    private static void removeNonEntityById(Minecraft mc, int id) {
        try {
            Object world = null;
            for (String name : new String[]{"level", "world", "f_91073_", "field_71441_e"}) {
                try {
                    java.lang.reflect.Field f = mc.getClass().getDeclaredField(name);
                    f.setAccessible(true);
                    world = f.get(mc);
                    if (world != null) break;
                } catch (Throwable ignored) {
                }
            }
            if (world == null) return;
            com.anotherstar.lolipickaxe.combat.LoliNonEntity.clientRemove(world, id);
        } catch (Throwable ignored) {
        }
    }

    private static void removeEntityById(Minecraft mc, int id) {
        try {
            Object world = null;
            for (String name : new String[]{"level", "world", "f_91073_", "field_71441_e"}) {
                try {
                    java.lang.reflect.Field f = mc.getClass().getDeclaredField(name);
                    f.setAccessible(true);
                    world = f.get(mc);
                    if (world != null) break;
                } catch (Throwable ignored) {
                }
            }
            if (world == null) return;
            Object entity = null;
            for (java.lang.reflect.Method m : world.getClass().getMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class
                        && (m.getName().equals("getEntity") || m.getName().equals("getEntityByID") || m.getName().equals("m_6815_") || m.getName().equals("func_73045_a"))) {
                    try { entity = m.invoke(world, id); } catch (Throwable ignored) {}
                    if (entity != null) break;
                }
            }
            if (entity == null) {
                for (String scanName : new String[]{"entitiesForRendering", "getAllEntities", "getEntities", "m_104735_", "func_217418_I"}) {
                    try {
                        java.lang.reflect.Method scan = world.getClass().getMethod(scanName);
                        Object result = scan.invoke(world);
                        if (result instanceof Iterable) {
                            for (Object candidate : (Iterable<?>) result) {
                                Object candidateId = invokeNoArg(candidate, "getId", "getEntityId", "m_19879_", "func_145782_y");
                                if (candidateId instanceof Number && ((Number) candidateId).intValue() == id) {
                                    entity = candidate;
                                    break;
                                }
                            }
                        }
                        if (entity != null) break;
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (entity == null) return;
            try {
                Object uuid = invokeNoArg(entity, "getUUID", "getUniqueID", "m_20148_", "func_110124_au");
                if (uuid instanceof java.util.UUID) {
                    com.anotherstar.lolipickaxe.combat.LoliPurgeState.mark((java.util.UUID) uuid);
                }
            } catch (Throwable ignored) {
            }
            try { com.anotherstar.lolipickaxe.combat.LoliKlassSwapProxy.swapDead(entity); } catch (Throwable ignored) {
            }
            try { com.anotherstar.lolipickaxe.combat.LoliEntityIndex.purge(world, entity); } catch (Throwable ignored) {
            }
            forceClientRemove(world, entity);
            clearRenderReferences(world, entity);
            for (String name : new String[]{"discard", "remove"}) {
                for (java.lang.reflect.Method m : entity.getClass().getMethods()) {
                    if (m.getParameterCount() == 0 && m.getName().equals(name)) {
                        m.setAccessible(true);
                        m.invoke(entity);
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }



    private static void forceClientRemove(Object world, Object entity) {
        try {
            Object id = invokeNoArg(entity, "getId", "getEntityId", "m_19879_", "func_145782_y");
            java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            deepRemove(world, entity, id, 6, seen);
        } catch (Throwable ignored) {
        }
        setField(entity, "removed", Boolean.TRUE);
        try {
            Class<?> reason = Class.forName("net.minecraft.world.entity.Entity$RemovalReason");
            Object killed = null;
            for (Object c : reason.getEnumConstants()) {
                if ("KILLED".equals(((Enum<?>) c).name())) killed = c;
            }
            if (killed != null) setField(entity, "removalReason", killed);
        } catch (Throwable ignored) {
        }
    }


    /** 清理渲染层与区块缓存里的残留引用，避免服务端已清除但客户端仍显示。 */
    private static void clearRenderReferences(Object world, Object entity) {
        try {
            for (String name : new String[]{"renderers", "entityRenderDispatcher"}) {
                java.lang.reflect.Field field = world.getClass().getDeclaredField(name);
                field.setAccessible(true);
                Object value = field.get(world);
                if (value == null) continue;
                for (java.lang.reflect.Field inner : allFields(value.getClass())) {
                    if (java.lang.reflect.Modifier.isStatic(inner.getModifiers())) continue;
                    inner.setAccessible(true);
                    Object innerValue = inner.get(value);
                    if (innerValue instanceof java.util.Map) {
                        java.util.Map<?, ?> map = (java.util.Map<?, ?>) innerValue;
                        try { map.values().removeIf(v -> v == entity); } catch (Throwable ignored) {}
                    } else if (innerValue instanceof java.util.Collection) {
                        try { ((java.util.Collection<?>) innerValue).remove(entity); } catch (Throwable ignored) {}
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void deepRemove(Object root, Object target, Object id, int depth, java.util.Set<Object> seen) {
        if (root == null || depth < 0 || root == target || !seen.add(root)) return;
        if (root instanceof java.util.Map) {
            java.util.Map<?, ?> map = (java.util.Map<?, ?>) root;
            try { map.remove(target); } catch (Throwable ignored) {}
            if (id != null) try { map.remove(id); } catch (Throwable ignored) {}
            try {
                java.util.Iterator<?> it = map.entrySet().iterator();
                while (it.hasNext()) {
                    java.util.Map.Entry<?, ?> entry = (java.util.Map.Entry<?, ?>) it.next();
                    if (entry.getValue() == target) it.remove();
                }
            } catch (Throwable ignored) {}
            if (depth > 0 && map.size() <= 4096) {
                for (Object value : new java.util.ArrayList<>(map.values())) {
                    if (value == null || value == target) continue;
                    if (value instanceof java.util.Map || value instanceof java.util.Collection) {
                        deepRemove(value, target, id, depth - 1, seen);
                    } else if (depth > 0 && isMinecraftObject(value) && !(value instanceof Class) && !(value instanceof String)
                            && !(value instanceof Number) && !(value instanceof Boolean) && !(value instanceof Enum)) {
                        deepRemove(value, target, id, depth - 1, seen);
                    }
                }
            }
            return;
        }
        if (root instanceof java.util.Collection) {
            try { ((java.util.Collection<?>) root).remove(target); } catch (Throwable ignored) {}
            if (depth > 0) {
                for (java.lang.reflect.Field f : allFields(root.getClass())) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    try {
                        f.setAccessible(true);
                        Object value = f.get(root);
                        if (value != null && value != target && value != root) {
                            if (value instanceof java.util.Map || value instanceof java.util.Collection) {
                                deepRemove(value, target, id, depth - 1, seen);
                            } else if (depth > 0 && isMinecraftObject(value) && !(value instanceof Class) && !(value instanceof String)
                                    && !(value instanceof Number) && !(value instanceof Boolean) && !(value instanceof Enum)) {
                                deepRemove(value, target, id, depth - 1, seen);
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }
            return;
        }
        if (depth == 0) return;
        for (java.lang.reflect.Field f : allFields(root.getClass())) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object value = f.get(root);
                if (value == null || value == target || value == root) continue;
                if (value instanceof java.util.Map || value instanceof java.util.Collection) {
                    deepRemove(value, target, id, depth - 1, seen);
                } else if (depth > 0 && isMinecraftObject(value) && !(value instanceof Class) && !(value instanceof String)
                        && !(value instanceof Number) && !(value instanceof Boolean) && !(value instanceof Enum)) {
                    deepRemove(value, target, id, depth - 1, seen);
                }
            } catch (Throwable ignored) {}
        }
    }

    private static boolean isMinecraftObject(Object value) {
        if (value == null) return false;
        String cn = value.getClass().getName();
        return cn.startsWith("net.minecraft.") || cn.startsWith("com.anotherstar.") || cn.startsWith("com.mojang.");
    }

    private static Object invokeNoArg(Object target, String... names) {
        for (String name : names) {
            try {
                java.lang.reflect.Method m = target.getClass().getMethod(name);
                m.setAccessible(true);
                return m.invoke(target);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static void setField(Object target, String name, Object value) {
        String[] names;
        if ("removed".equals(name)) names = new String[]{"removed", "f_146801_", "field_146801_"};
        else if ("removalReason".equals(name)) names = new String[]{"removalReason", "f_146795_", "field_146795_"};
        else names = new String[]{name};
        for (String candidate : names) {
            for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                try {
                    java.lang.reflect.Field f = c.getDeclaredField(candidate);
                    f.setAccessible(true);
                    f.set(target, value);
                    return;
                } catch (Throwable ignored) {}
            }
        }
    }

    private static java.util.List<java.lang.reflect.Field> allFields(Class<?> type) {
        java.util.List<java.lang.reflect.Field> list = new java.util.ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) list.add(f);
        }
        return list;
    }

    private static void setEntityHealthById(Minecraft mc, int id, float health) {
        try {
            Object world = null;
            for (String name : new String[]{"level", "world", "f_91073_", "field_71441_e"}) {
                try {
                    java.lang.reflect.Field f = mc.getClass().getDeclaredField(name);
                    f.setAccessible(true);
                    world = f.get(mc);
                    if (world != null) break;
                } catch (Throwable ignored) {
                }
            }
            if (world == null) return;
            Object entity = null;
            for (java.lang.reflect.Method m : world.getClass().getMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class
                        && (m.getName().equals("getEntity") || m.getName().equals("getEntityByID") || m.getName().equals("m_6815_") || m.getName().equals("func_73045_a"))) {
                    try { entity = m.invoke(world, id); } catch (Throwable ignored) {}
                    if (entity != null) break;
                }
            }
            if (entity == null) return;
            for (java.lang.reflect.Method m : entity.getClass().getMethods()) {
                if (m.getName().equals("setHealth") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == float.class) {
                    m.setAccessible(true);
                    m.invoke(entity, health);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }


    private static void markClientProtected(Minecraft mc, int id) {
        try {
            Object world = null;
            for (String name : new String[]{"level", "world", "f_91073_", "field_71441_e"}) {
                try {
                    java.lang.reflect.Field f = mc.getClass().getDeclaredField(name);
                    f.setAccessible(true);
                    world = f.get(mc);
                    if (world != null) break;
                } catch (Throwable ignored) {
                }
            }
            if (world == null) return;
            Object entity = null;
            for (java.lang.reflect.Method m : world.getClass().getMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class
                        && (m.getName().equals("getEntity") || m.getName().equals("getEntityByID") || m.getName().equals("m_6815_") || m.getName().equals("func_73045_a"))) {
                    try { entity = m.invoke(world, id); } catch (Throwable ignored) {}
                    if (entity != null) break;
                }
            }
            if (entity == null) return;
            Class<?> arch = Class.forName("com.anotherstar.lolipickaxe.arch.LoliArchitecture");
            for (java.lang.reflect.Method m : arch.getMethods()) {
                if (m.getName().equals("markProtected") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isInstance(entity)) {
                    m.invoke(null, entity);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

}
