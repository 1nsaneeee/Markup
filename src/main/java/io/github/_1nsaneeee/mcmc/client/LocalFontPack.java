package io.github._1nsaneeee.mcmc.client;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** A client-only resource pack containing at most one explicitly selected local font. */
public final class LocalFontPack extends AbstractPackResources {
    private static final String NS = "markup_local";
    public static final ResourceLocation FONT_ID = ResourceLocation.fromNamespaceAndPath(NS, "custom");
    private static final ResourceLocation DEFINITION = ResourceLocation.fromNamespaceAndPath(NS, "font/custom.json");
    private static final ResourceLocation FONT_FILE = ResourceLocation.fromNamespaceAndPath(NS, "font/local.ttf");
    private static final int MAX_BYTES = 32 * 1024 * 1024;
    private static final String PREFIX = "local:";
    private final byte[] font;
    private final byte[] definition;

    LocalFontPack(PackLocationInfo location, Path root) {
        super(location);
        this.font = loadFont(root);
        String ttf = font == null ? "" : """
                {"type":"ttf","file":"markup_local:local.ttf","size":9,"oversample":2},
                """;
        this.definition = ("{\"providers\":[" + ttf
                + "{\"type\":\"reference\",\"id\":\"minecraft:default\"}]}").getBytes(StandardCharsets.UTF_8);
    }

    public static boolean isLocalSelection(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    static Path selectedFile(Path dir, String selection) {
        if (!isLocalSelection(selection)) return null;
        String name = selection.substring(PREFIX.length());
        if (!name.toLowerCase(Locale.ROOT).endsWith(".ttf") || name.length() <= 4
                || name.chars().anyMatch(c -> c < 32 || "\\/:*?\"<>|".indexOf(c) >= 0)) {
            return null;
        }
        try {
            return dir.resolve(name);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static byte[] loadFont(Path root) {
        try {
            Path cfg = root.resolve("client.json");
            String value = Files.isRegularFile(cfg) ? Files.readString(cfg) : "";
            String selection = McmcClientConfig.parseJson(value).defaultFont();
            if (!isLocalSelection(selection)) return null;
            Path dir = root.resolve("fonts");
            Path file = selectedFile(dir, selection);
            if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS) || file == null
                    || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > MAX_BYTES) {
                McmcMod.LOGGER.warn("Markup could not load the selected local .ttf; using the Minecraft font.");
                return null;
            }
            try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                byte[] bytes = in.readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES || bytes.length < 12
                        || bytes[0] != 0 || bytes[1] != 1 || bytes[2] != 0 || bytes[3] != 0) {
                    McmcMod.LOGGER.warn("Markup local font is not a supported TrueType file; using the Minecraft font.");
                    return null;
                }
                return bytes;
            }
        } catch (IOException | RuntimeException ex) {
            McmcMod.LOGGER.warn("Markup could not read the selected local font; using the Minecraft font.", ex);
            return null;
        }
    }

    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        Path root = FMLPaths.CONFIGDIR.get().resolve(McmcMod.MOD_ID);
        Component title = Component.literal("Markup: local font");
        var location = new PackLocationInfo("markup_local_font", title, PackSource.BUILT_IN, Optional.empty());
        var metadata = new Pack.Metadata(title, PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of(), true);
        var selection = new PackSelectionConfig(true, Pack.Position.TOP, true);
        event.addRepositorySource(consumer -> consumer.accept(new Pack(location, new Pack.ResourcesSupplier() {
            @Override public PackResources openPrimary(PackLocationInfo info) {
                return new LocalFontPack(info, root);
            }
            @Override public PackResources openFull(PackLocationInfo info, Pack.Metadata ignored) {
                return openPrimary(info);
            }
        }, metadata, selection)));
    }

    @Override public IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        if (type != PackType.CLIENT_RESOURCES) return null;
        if (id.equals(DEFINITION)) return () -> new ByteArrayInputStream(definition);
        if (id.equals(FONT_FILE) && font != null) return () -> new ByteArrayInputStream(font);
        return null;
    }

    @Override public void listResources(PackType type, String namespace, String path, ResourceOutput out) {
        if (type != PackType.CLIENT_RESOURCES || !NS.equals(namespace)) return;
        String prefix = path.isEmpty() ? "" : path + "/";
        if (DEFINITION.getPath().startsWith(prefix)) out.accept(DEFINITION, getResource(type, DEFINITION));
        if (font != null && FONT_FILE.getPath().startsWith(prefix)) out.accept(FONT_FILE, getResource(type, FONT_FILE));
    }

    @Override public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? Set.of(NS) : Set.of();
    }

    @Override public void close() {}
}
