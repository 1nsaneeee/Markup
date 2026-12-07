package io.github._1nsaneeee.mcmc.render;

import com.mojang.blaze3d.platform.NativeImage;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Loads and caches local ({@code config/markup/images/...}) and opt-in remote ({@code https://...})
 * images as Minecraft {@link DynamicTexture}s with automatic aspect-ratio measurement,
 * anti-SSRF validation, disk caching, and VRAM cleanup on {@code F3+T}.
 */
public final class McmcImageManager {
    public static final String LOCAL_PREFIX = "local:";
    private static final int MAX_DIMENSION = 2048;

    public enum State {
        READY,
        LOADING,
        FAILED
    }

    public record ResolvedTexture(State state, ResourceLocation textureId, int naturalWidth, int naturalHeight) {
        public static final ResolvedTexture LOADING = new ResolvedTexture(State.LOADING, null, 0, 0);
        public static final ResolvedTexture FAILED = new ResolvedTexture(State.FAILED, null, 0, 0);
    }

    private static final Map<String, ResolvedTexture> CACHE = new ConcurrentHashMap<>();
    private static final AtomicInteger TEXTURE_SEQ = new AtomicInteger(1);
    private static final AtomicInteger EPOCH = new AtomicInteger(0);
    private static final ExecutorService DOWNLOADER = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "markup-image-loader");
        t.setDaemon(true);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private McmcImageManager() {
    }

    public static boolean isLocalImageSpec(String spec) {
        if (spec == null || !spec.startsWith(LOCAL_PREFIX)) {
            return false;
        }
        String rel = spec.substring(LOCAL_PREFIX.length()).trim();
        if (rel.isEmpty() || rel.startsWith("/") || rel.startsWith("\\") || rel.contains("..") || rel.contains("\\")) {
            return false;
        }
        String lower = rel.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".png") && !lower.endsWith(".jpg") && !lower.endsWith(".jpeg")) {
            return false;
        }
        return rel.matches("[a-zA-Z0-9_./-]+");
    }

    public static boolean isRemoteImageSpec(String spec) {
        return spec != null && spec.startsWith("https://");
    }

    public static boolean isManagedSpec(String spec) {
        return isLocalImageSpec(spec) || isRemoteImageSpec(spec);
    }

    /**
     * Computes display height preserving natural aspect ratio when author omitted {@code height}.
     */
    public static int resolveAspectHeight(String spec, int targetWidth) {
        if (targetWidth <= 0) {
            return 16;
        }
        if (isManagedSpec(spec)) {
            ResolvedTexture res = resolveForRender(spec);
            if (res.state() == State.READY && res.naturalWidth() > 0 && res.naturalHeight() > 0) {
                return Math.max(1, Math.round(targetWidth * (res.naturalHeight() / (float) res.naturalWidth())));
            }
            if (isRemoteImageSpec(spec)) {
                return Math.max(16, Math.round(targetWidth * 9.0f / 16.0f));
            }
        }
        return targetWidth;
    }

    public static ResolvedTexture resolveForRender(String spec) {
        if (spec == null || spec.isBlank()) {
            return ResolvedTexture.FAILED;
        }
        ResolvedTexture existing = CACHE.get(spec);
        if (existing != null) {
            return existing;
        }
        if (isLocalImageSpec(spec)) {
            return loadLocalImage(spec);
        }
        if (isRemoteImageSpec(spec)) {
            return startRemoteDownload(spec);
        }
        return ResolvedTexture.FAILED;
    }

    public static void clearCache() {
        EPOCH.incrementAndGet();
        Map<String, ResolvedTexture> old = Map.copyOf(CACHE);
        CACHE.clear();
        Minecraft mc = safeMinecraft();
        if (mc == null) {
            return;
        }
        mc.execute(() -> {
            for (ResolvedTexture tex : old.values()) {
                if (tex.textureId() != null) {
                    mc.getTextureManager().release(tex.textureId());
                }
            }
        });
    }

    private static ResolvedTexture loadLocalImage(String spec) {
        Path imagesRoot = resolveImagesDir();
        if (imagesRoot == null) {
            return ResolvedTexture.FAILED;
        }
        String rel = spec.substring(LOCAL_PREFIX.length()).trim();
        Path file = imagesRoot.resolve(rel).normalize();
        if (!file.startsWith(imagesRoot) || !Files.isRegularFile(file)) {
            CACHE.put(spec, ResolvedTexture.FAILED);
            return ResolvedTexture.FAILED;
        }
        try {
            long size = Files.size(file);
            if (size <= 0 || size > McmcClientConfig.active().maxImageBytes()) {
                McmcMod.LOGGER.warn("Markup local image exceeds size limit ({} bytes): {}", size, file);
                CACHE.put(spec, ResolvedTexture.FAILED);
                return ResolvedTexture.FAILED;
            }
            byte[] bytes = Files.readAllBytes(file);
            NativeImage nativeImage = decodeToNativeImage(bytes, rel);
            if (nativeImage == null) {
                CACHE.put(spec, ResolvedTexture.FAILED);
                return ResolvedTexture.FAILED;
            }
            return registerTextureNow(spec, nativeImage);
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to load Markup local image {}: {}", file, ex.getMessage());
            CACHE.put(spec, ResolvedTexture.FAILED);
            return ResolvedTexture.FAILED;
        }
    }

    private static ResolvedTexture startRemoteDownload(String url) {
        McmcClientConfig cfg = McmcClientConfig.active();
        if (!cfg.isRemoteImageUrlAllowed(url)) {
            CACHE.put(url, ResolvedTexture.FAILED);
            return ResolvedTexture.FAILED;
        }
        if (CACHE.putIfAbsent(url, ResolvedTexture.LOADING) != null) {
            return CACHE.getOrDefault(url, ResolvedTexture.LOADING);
        }
        int startEpoch = EPOCH.get();
        int maxBytes = cfg.maxImageBytes();
        DOWNLOADER.submit(() -> downloadRemoteTask(url, startEpoch, maxBytes));
        return ResolvedTexture.LOADING;
    }

    private static void downloadRemoteTask(String url, int startEpoch, int maxBytes) {
        try {
            byte[] bytes = readDiskCache(url, maxBytes);
            if (bytes == null) {
                URI uri = URI.create(url);
                InetAddress[] resolved = InetAddress.getAllByName(uri.getHost());
                if (resolved.length == 0) {
                    markFailed(url, startEpoch);
                    return;
                }
                for (InetAddress addr : resolved) {
                    if (McmcClientConfig.isPrivateOrLocalAddress(addr)) {
                        McmcMod.LOGGER.warn("Blocked remote image resolving to private/local IP: {} -> {}", url, addr.getHostAddress());
                        markFailed(url, startEpoch);
                        return;
                    }
                }
                HttpRequest req = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(10))
                        .header("User-Agent", "Markup-Minecraft/0.1")
                        .GET()
                        .build();
                HttpResponse<InputStream> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    markFailed(url, startEpoch);
                    return;
                }
                bytes = readBounded(resp.body(), maxBytes);
                if (bytes == null) {
                    markFailed(url, startEpoch);
                    return;
                }
                writeDiskCache(url, bytes);
            }

            NativeImage img = decodeToNativeImage(bytes, url);
            if (img == null || EPOCH.get() != startEpoch) {
                if (img != null) {
                    img.close();
                }
                markFailed(url, startEpoch);
                return;
            }
            Minecraft mc = safeMinecraft();
            if (mc == null) {
                img.close();
                markFailed(url, startEpoch);
                return;
            }
            mc.execute(() -> {
                if (EPOCH.get() != startEpoch) {
                    img.close();
                    return;
                }
                registerTextureNow(url, img);
                ExternalContent.invalidate();
            });
        } catch (Exception ex) {
            McmcMod.LOGGER.warn("Failed to download Markup remote image {}: {}", url, ex.getMessage());
            markFailed(url, startEpoch);
        }
    }

    private static void markFailed(String key, int startEpoch) {
        if (EPOCH.get() == startEpoch) {
            CACHE.put(key, ResolvedTexture.FAILED);
            ExternalContent.invalidate();
        }
    }

    private static ResolvedTexture registerTextureNow(String spec, NativeImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        Minecraft mc = safeMinecraft();
        if (mc == null || !mc.isSameThread()) {
            img.close();
            ResolvedTexture headless = new ResolvedTexture(State.READY, null, w, h);
            CACHE.put(spec, headless);
            return headless;
        }
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(
                McmcMod.MOD_ID, "dynamic/img_" + TEXTURE_SEQ.getAndIncrement());
        DynamicTexture dyn = new DynamicTexture(img);
        mc.getTextureManager().register(rl, dyn);
        ResolvedTexture ready = new ResolvedTexture(State.READY, rl, w, h);
        CACHE.put(spec, ready);
        return ready;
    }

    private static NativeImage decodeToNativeImage(byte[] bytes, String hint) throws IOException {
        if (bytes == null || bytes.length < 8) {
            return null;
        }
        // PNG magic header: 89 50 4E 47 0D 0A 1A 0A
        boolean isPng = (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
        if (isPng) {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(bytes));
            if (img.getWidth() > MAX_DIMENSION || img.getHeight() > MAX_DIMENSION) {
                img.close();
                McmcMod.LOGGER.warn("Markup image exceeds {}x{} limit: {}", MAX_DIMENSION, MAX_DIMENSION, hint);
                return null;
            }
            return img;
        }
        // Fallback for JPEG / BMP / GIF first frame via Java ImageIO
        BufferedImage bi = ImageIO.read(new ByteArrayInputStream(bytes));
        if (bi == null || bi.getWidth() <= 0 || bi.getHeight() <= 0
                || bi.getWidth() > MAX_DIMENSION || bi.getHeight() > MAX_DIMENSION) {
            return null;
        }
        int w = bi.getWidth();
        int h = bi.getHeight();
        NativeImage img = new NativeImage(w, h, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = bi.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                // NativeImage uses ABGR byte order
                img.setPixelRGBA(x, y, (a << 24) | (b << 16) | (g << 8) | r);
            }
        }
        return img;
    }

    private static byte[] readBounded(InputStream in, int maxBytes) throws IOException {
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = stream.read(buf)) != -1) {
                total += n;
                if (total > maxBytes) {
                    return null;
                }
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static Path resolveImagesDir() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve(McmcMod.MOD_ID).resolve("images").normalize();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Path resolveDiskCacheFile(String url) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            String hex = HexFormat.of().formatHex(sha.digest(url.getBytes(StandardCharsets.UTF_8)));
            return FMLPaths.CONFIGDIR.get().resolve(McmcMod.MOD_ID).resolve(".image_cache").resolve(hex + ".img").normalize();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static byte[] readDiskCache(String url, int maxBytes) {
        Path cacheFile = resolveDiskCacheFile(url);
        if (cacheFile == null || !Files.isRegularFile(cacheFile)) {
            return null;
        }
        try {
            long size = Files.size(cacheFile);
            return size > 0 && size <= maxBytes ? Files.readAllBytes(cacheFile) : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    private static void writeDiskCache(String url, byte[] bytes) {
        Path cacheFile = resolveDiskCacheFile(url);
        if (cacheFile == null) {
            return;
        }
        try {
            Files.createDirectories(cacheFile.getParent());
            Files.write(cacheFile, bytes);
        } catch (IOException ignored) {
            // Disk cache is best-effort
        }
    }

    private static Minecraft safeMinecraft() {
        try {
            return Minecraft.getInstance();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
