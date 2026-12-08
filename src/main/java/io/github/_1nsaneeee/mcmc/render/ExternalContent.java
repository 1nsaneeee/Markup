package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** A measured native component. Its drawer is selected at the same time as its dimensions. */
public record ExternalContent(int width, int height, Drawer drawer) {
    private static final Map<String, Provider> PROVIDERS = new ConcurrentHashMap<>(Map.of("recipe", RecipeRenderer::prepare));
    private static final AtomicInteger REVISION = new AtomicInteger();

    @FunctionalInterface
    public interface Provider {
        Optional<ExternalContent> prepare(String targetId, float scale, int maxWidth);
    }

    @FunctionalInterface
    public interface Drawer {
        void draw(GuiGraphicsExtractor graphics, Font font, DocumentTheme theme, int x, int y, List<RecipeRenderer.SlotHit> itemHits);
    }

    public static void register(String id, Provider provider) {
        if (PROVIDERS.putIfAbsent(id, provider) != null) {
            throw new IllegalArgumentException("External content provider already registered: " + id);
        }
        invalidate();
    }

    public static Optional<ExternalContent> prepare(String id, String target, float scale, int maxWidth) {
        Provider provider = PROVIDERS.get(id);
        if (provider == null) {
            return Optional.empty();
        }
        try {
            return provider.prepare(target, scale, maxWidth)
                    .filter(content -> content.width() > 0 && content.width() <= maxWidth && content.height() > 0);
        } catch (RuntimeException ex) {
            McmcMod.LOGGER.warn("Cannot prepare external Markup content {} ({})", target, id, ex);
            return Optional.empty();
        }
    }

    public static void invalidate() {
        REVISION.incrementAndGet();
    }

    public static int revision() {
        return REVISION.get();
    }
}
