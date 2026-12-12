package io.github._1nsaneeee.mcmc.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Client-side configuration loaded from {@code config/markup/client.json}.
 * Defaults to secure offline-only operation: local images under {@code config/markup/images/}
 * are always enabled, while remote {@code https://} images are opt-in with host allowlisting
 * and anti-SSRF private/loopback IP blocking.
 */
public record McmcClientConfig(
        boolean allowRemoteImages,
        List<String> allowedImageHosts,
        int maxImageBytes,
        boolean showQuickstartHint,
        String defaultTheme,
        String defaultFont,
        boolean livePreview
) {
    public static final int DEFAULT_MAX_IMAGE_BYTES = 4 * 1024 * 1024; // 4 MiB
    public static final int MAX_ALLOWED_IMAGE_BYTES = 16 * 1024 * 1024; // 16 MiB hard cap
    public static final McmcClientConfig DEFAULT = new McmcClientConfig(false, List.of(), DEFAULT_MAX_IMAGE_BYTES, true);

    private static volatile McmcClientConfig active = DEFAULT;

    public McmcClientConfig(boolean allowRemoteImages, List<String> allowedImageHosts, int maxImageBytes) {
        this(allowRemoteImages, allowedImageHosts, maxImageBytes, true);
    }

    public McmcClientConfig(boolean allowRemoteImages, List<String> allowedImageHosts, int maxImageBytes,
                            boolean showQuickstartHint) {
        this(allowRemoteImages, allowedImageHosts, maxImageBytes, showQuickstartHint, null, "minecraft:default");
    }

    public McmcClientConfig(boolean allowRemoteImages, List<String> allowedImageHosts, int maxImageBytes,
                            boolean showQuickstartHint, String defaultTheme, String defaultFont) {
        this(allowRemoteImages, allowedImageHosts, maxImageBytes, showQuickstartHint, defaultTheme, defaultFont, false);
    }

    public McmcClientConfig {
        defaultTheme = defaultTheme == null || defaultTheme.isBlank() ? null : defaultTheme.strip();
        defaultFont = defaultFont == null || defaultFont.isBlank() ? "minecraft:default" : defaultFont.strip();
        allowedImageHosts = allowedImageHosts == null ? List.of() : List.copyOf(allowedImageHosts);
        maxImageBytes = Math.max(64 * 1024, Math.min(MAX_ALLOWED_IMAGE_BYTES, maxImageBytes <= 0 ? DEFAULT_MAX_IMAGE_BYTES : maxImageBytes));
    }

    public static McmcClientConfig active() {
        return active;
    }

    public static void setActive(McmcClientConfig config) {
        active = config == null ? DEFAULT : config;
    }

    public static McmcClientConfig parseJson(String json) {
        if (json == null || json.isBlank()) {
            return DEFAULT;
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                return DEFAULT;
            }
            JsonObject obj = root.getAsJsonObject();
            boolean allowRemote = optBoolean(obj, "allowRemoteImages", false);
            int maxBytes = optInt(obj, "maxImageBytes", DEFAULT_MAX_IMAGE_BYTES);
            boolean showQuickstart = optBoolean(obj, "showQuickstartHint", true);
            List<String> hosts = new ArrayList<>();
            if (obj.has("allowedImageHosts") && obj.get("allowedImageHosts").isJsonArray()) {
                JsonArray arr = obj.getAsJsonArray("allowedImageHosts");
                for (JsonElement el : arr) {
                    if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
                        String h = el.getAsString().trim().toLowerCase(Locale.ROOT);
                        if (!h.isEmpty()) {
                            hosts.add(h);
                        }
                    }
                }
            }
            return new McmcClientConfig(allowRemote, hosts, maxBytes, showQuickstart,
                    optString(obj, "defaultTheme"), optString(obj, "defaultFont"), optBoolean(obj, "livePreview", false));
        } catch (JsonSyntaxException ex) {
            return DEFAULT;
        }
    }

    /**
     * Validates that a remote image URL is {@code https://}, enabled by config, matches
     * {@code allowedImageHosts}, and does not target localhost / literal private IPs.
     */
    public boolean isRemoteImageUrlAllowed(String rawUrl) {
        if (!allowRemoteImages || rawUrl == null || rawUrl.isBlank()) {
            return false;
        }
        URI uri;
        try {
            uri = new URI(rawUrl.trim());
        } catch (URISyntaxException ex) {
            return false;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            return false;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return false;
        }
        String normHost = host.trim().toLowerCase(Locale.ROOT);
        if (isDisallowedHostLiteral(normHost)) {
            return false;
        }
        return matchesHostAllowlist(normHost);
    }

    private boolean matchesHostAllowlist(String host) {
        if (allowedImageHosts.isEmpty()) {
            return false;
        }
        for (String pattern : allowedImageHosts) {
            if ("*".equals(pattern)) {
                return true;
            }
            if (pattern.startsWith("*.")) {
                String suffix = pattern.substring(1); // ".example.com"
                if (host.endsWith(suffix) && host.length() > suffix.length()) {
                    return true;
                }
            } else if (host.equals(pattern)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isDisallowedHostLiteral(String host) {
        if (host == null || host.isBlank()) {
            return true;
        }
        String h = host.toLowerCase(Locale.ROOT);
        if (h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local")
                || h.equals("0.0.0.0") || h.equals("::1") || h.equals("[::1]")) {
            return true;
        }
        // Quick literal IPv4 check (private / loopback / link-local / CGNAT)
        if (h.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            String[] parts = h.split("\\.");
            try {
                int a = Integer.parseInt(parts[0]);
                int b = Integer.parseInt(parts[1]);
                if (a == 10 || a == 127 || a == 0) {
                    return true;
                }
                if (a == 169 && b == 254) {
                    return true;
                }
                if (a == 172 && b >= 16 && b <= 31) {
                    return true;
                }
                if (a == 192 && b == 168) {
                    return true;
                }
                if (a == 100 && b >= 64 && b <= 127) {
                    return true;
                }
            } catch (NumberFormatException ignored) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPrivateOrLocalAddress(InetAddress addr) {
        return addr == null
                || addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress();
    }

    private static String optString(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString() ? el.getAsString() : null;
    }

    private static boolean optBoolean(JsonObject obj, String key, boolean fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean())
                ? el.getAsBoolean()
                : fallback;
    }

    private static int optInt(JsonObject obj, String key, int fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber())
                ? el.getAsInt()
                : fallback;
    }
}
