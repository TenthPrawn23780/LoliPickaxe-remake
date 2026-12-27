package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.item.LoliCardAlbumItem;
import com.anotherstar.lolipickaxe.item.LoliCardItem;
import com.anotherstar.lolipickaxe.item.LoliCards;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;


import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;

/** 萝莉卡 / 卡册的图片查看界面。 */
public final class LoliCardScreens {

    private LoliCardScreens() {}

    public static void openCard(ItemStack stack) {
        Minecraft.getInstance().setScreen(new CardScreen(stack));
    }

    public static void openAlbum(ItemStack stack) {
        Minecraft.getInstance().setScreen(new AlbumScreen(stack));
    }

    private static final Map<String, int[]> SIZE_CACHE = new HashMap<>();
    /** 卡图纹理位置按 id 缓存，避免渲染时反复拼接 "lolicards/<id>.png"。 */
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();
    private static final Set<String> REGISTERED = new HashSet<>();
    private static final Set<String> REMOTE_READY = ConcurrentHashMap.newKeySet();
    private static final Set<String> REMOTE_LOADING = ConcurrentHashMap.newKeySet();
    /** 下载失败过的 id：不再每帧重试，避免无限开线程拖垮游戏。 */
    private static final Set<String> REMOTE_FAILED = ConcurrentHashMap.newKeySet();
    private static final Map<String, int[]> REMOTE_SIZE = new ConcurrentHashMap<>();
    /** 远端图片尺寸未知时的默认值；避免每帧 new int[]。 */
    private static final int[] DEFAULT_REMOTE_SIZE = {1024, 1024};
    /** 加载中提示只建一次。 */
    private static final Component LOADING_LABEL = Component.translatable("gui.lolipickaxe.card_loading");

    /** 与 LoliCards.texture 相同，但结果缓存，渲染阶段不再新建 ResourceLocation。 */
    private static ResourceLocation texture(String id) {
        return TEXTURES.computeIfAbsent(id, LoliCards::texture);
    }

    private static void ensureTexture(String id) {
        if (LoliCards.isRemote(id)) {
            requestRemote(id);
            return;
        }
        if (!REGISTERED.add(id)) return;
        ResourceLocation rl = texture(id);
        Minecraft.getInstance().getTextureManager().register(rl, new SimpleTexture(rl));
    }

    private static void requestRemote(String id) {
        if (REMOTE_READY.contains(id) || REMOTE_FAILED.contains(id) || !REMOTE_LOADING.add(id)) return;
        CompletableFuture.runAsync(() -> {
            try {
                // 卡图不内置：沿用已有下载缓存，不删除玩家已经下载的卡图。
                Path cacheDir = com.anotherstar.lolipickaxe.api.PlatformHolder.get().configDir()
                        .resolve("LoliPickaxe-remake").resolve("card_cache");
                Path cache = cacheDir.resolve(id + ".png");
                Path legacyCache = com.anotherstar.lolipickaxe.api.PlatformHolder.get().gameDir()
                        .resolve("lolipickaxe_card_cache").resolve(id + ".png");
                byte[] bytes;
                if (Files.isRegularFile(cache)) {
                    bytes = Files.readAllBytes(cache);
                } else if (Files.isRegularFile(legacyCache)) {
                    bytes = Files.readAllBytes(legacyCache);
                    Files.createDirectories(cacheDir);
                    Files.write(cache, bytes);
                } else {
                    bytes = download(id);
                    if (bytes == null) { REMOTE_FAILED.add(id); REMOTE_LOADING.remove(id); return; }
                    Files.createDirectories(cacheDir);
                    Files.write(cache, bytes);
                }
                byte[] data = bytes;
                Minecraft.getInstance().execute(() -> {
                    try {
                        NativeImage image = NativeImage.read(new ByteArrayInputStream(data));
                        int width = image.getWidth();
                        int height = image.getHeight();
                        // 不主动 close：DynamicTexture 持有这张图，由纹理管理器负责释放。
                        DynamicTexture texture = new DynamicTexture(image);
                        texture.upload();
                        Minecraft.getInstance().getTextureManager().register(LoliCards.texture(id), texture);
                        REMOTE_SIZE.put(id, new int[]{width, height});
                        REMOTE_READY.add(id);
                    } catch (Throwable ignored) {
                        REMOTE_FAILED.add(id);
                    } finally {
                        REMOTE_LOADING.remove(id);
                    }
                });
            } catch (Throwable ignored) {
                REMOTE_FAILED.add(id);
                REMOTE_LOADING.remove(id);
            }
        });
    }

    /** 从 GitHub 仓库按需下载大卡图；raw 失败时走加速镜像/ jsDelivr。 */
    private static byte[] download(String id) {
        String path = "cardimages/" + id + ".png";
        String repo = "https://raw.githubusercontent.com/TenthPrawn23780/LoliPickaxe-remake/main/";
        String[] urls = {
                repo + path,
                "https://gh-proxy.com/" + repo + path,
                "https://cdn.jsdelivr.net/gh/TenthPrawn23780/LoliPickaxe-remake@main/" + path
        };
        for (String url : urls) {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "LoliPickaxe-remake");
                if (connection.getResponseCode() != 200) continue;
                try (InputStream in = connection.getInputStream()) {
                    return in.readAllBytes();
                }
            } catch (Throwable ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
        }
        return null;
    }

    static int[] size(String id) {
        if (LoliCards.isRemote(id)) {
            requestRemote(id);
            return REMOTE_SIZE.getOrDefault(id, DEFAULT_REMOTE_SIZE);
        }
        return SIZE_CACHE.computeIfAbsent(id, key -> {
            ResourceLocation rl = texture(key);
            try {
                var resource = Minecraft.getInstance().getResourceManager().getResource(rl);
                if (resource.isEmpty()) return new int[]{256, 256};
                try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
                    return new int[]{image.getWidth(), image.getHeight()};
                }
            } catch (Exception e) {
                return new int[]{256, 256};
            }
        });
    }

    static void drawFit(GuiGraphics graphics, String id, int screenW, int screenH,
                        float zoom, int panX, int panY) {
        if (LoliCards.isRemote(id) && !REMOTE_READY.contains(id)) {
            ensureTexture(id);
            graphics.drawCenteredString(Minecraft.getInstance().font, LOADING_LABEL,
                    screenW / 2, screenH / 2, 0xFFFFFFFF);
            return;
        }
        int[] size = size(id);
        float fit = Math.min(screenW * 0.88F / size[0], screenH * 0.78F / size[1]);
        float scale = fit * zoom;
        int w = Math.max(1, (int) (size[0] * scale));
        int h = Math.max(1, (int) (size[1] * scale));
        int x = screenW / 2 - w / 2 + panX;
        int y = (int) (screenH * 0.46F) - h / 2 + panY;
        ensureTexture(id);
        // 目标尺寸 w×h，UV 从 0,0 取完整原图 size[0]×size[1]，再按纹理尺寸缩放。
        graphics.blit(texture(id), x, y, w, h, 0.0F, 0.0F, size[0], size[1], size[0], size[1]);
    }

    static final class CardScreen extends Screen {

        private final ItemStack stack;
        private String id;
        private LoliCards.Card card;

        CardScreen(ItemStack stack) {
            super(stack.getHoverName());
            this.stack = stack;
        }

        @Override
        public void init() {
            id = LoliCardItem.picture(stack);
            if (id.isEmpty()) {
                List<LoliCards.Card> cards = LoliCards.cards();
                id = cards.get(new Random().nextInt(cards.size())).id();
                net.minecraft.nbt.CompoundTag cardTag =
                        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
                cardTag.putString("picture", id);
                com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, cardTag);
            }
            card = LoliCards.byId(id);
            addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                    .bounds(width / 2 - 50, height - 32, 100, 20).build());
        }

            /** 背景由 render() 里统一绘制；覆盖掉原版实现，避免 1.21 的世界模糊/暗色遮罩盖住内容。 */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

@Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // 1.21 的 renderBackground 会模糊世界，改用纯色底保证内容清晰。
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
            graphics.fill(0, 0, width, height, 0xCC000000);
            drawFit(graphics, id, width, height, 1.0F, 0, 0);
            graphics.drawCenteredString(font, card.display(), width / 2, 12, 0xFFFFFFFF);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override public boolean isPauseScreen() { return false; }
    }

    static final class AlbumScreen extends Screen {

        private final ItemStack stack;
        private final List<LoliCards.Card> cards;
        /** 卡册分组在构造时读一次，渲染时不再反复读 NBT / 构建分组列表。 */
        private final String group;
        private int index;
        private float zoom = 1.0F;
        private int panX, panY;
        private boolean dragging;
        private int lastMouseX, lastMouseY;
        /** 顶部“分组 序号/总数”文案缓存，索引或分组变化时重建。 */
        private String headerText = "";
        private int headerIndex = -1;
        private String headerGroup;

        AlbumScreen(ItemStack stack) {
            super(stack.getHoverName());
            this.stack = stack;
            this.group = LoliCardAlbumItem.group(stack);
            this.cards = LoliCards.groupCards(group);
        }

        @Override
        public void init() {
            if (cards.isEmpty()) {
                onClose();
                return;
            }
            addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1))
                    .bounds(width / 2 - 90, height - 32, 30, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1))
                    .bounds(width / 2 + 60, height - 32, 30, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                    .bounds(width / 2 - 24, height - 32, 48, 20).build());
        }

        private void turn(int delta) {
            index = Math.floorMod(index + delta, cards.size());
            zoom = 1.0F;
            panX = 0;
            panY = 0;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double delta) {
            zoom = Math.max(0.5F, Math.min(5.0F, zoom + (float) delta * 0.15F));
            return true;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (super.mouseClicked(mouseX, mouseY, button)) return true;
            dragging = true;
            lastMouseX = (int) mouseX;
            lastMouseY = (int) mouseY;
            return true;
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            if (dragging) {
                panX += (int) mouseX - lastMouseX;
                panY += (int) mouseY - lastMouseY;
                lastMouseX = (int) mouseX;
                lastMouseY = (int) mouseY;
                return true;
            }
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            dragging = false;
            return super.mouseReleased(mouseX, mouseY, button);
        }

            /** 背景由 render() 里统一绘制；覆盖掉原版实现，避免 1.21 的世界模糊/暗色遮罩盖住内容。 */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

@Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // 1.21 的 renderBackground 会模糊世界，改用纯色底保证内容清晰。
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
            graphics.fill(0, 0, width, height, 0xCC000000);
            if (cards.isEmpty()) return;
            LoliCards.Card card = cards.get(index);
            drawFit(graphics, card.id(), width, height, zoom, panX, panY);
            if (headerIndex != index || !group.equals(headerGroup)) {
                headerIndex = index;
                headerGroup = group;
                headerText = group + "  " + (index + 1) + "/" + cards.size();
            }
            graphics.drawCenteredString(font, headerText, width / 2, 12, 0xFFFFFFFF);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override public boolean isPauseScreen() { return false; }
    }
}
