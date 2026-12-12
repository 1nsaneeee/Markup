package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import net.minecraft.util.Util;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Render-thread only. A host polls while visible, so hidden pages never initiate file reads. */
public final class HostPreviews {
    private static final int MAX_ACTIVE = 32;
    private static final long IDLE_MS = 1500;
    private static final HostPreviews ACTIVE = new HostPreviews();

    private record Key(String id, String inline, Map<String, TypedValue> variables) {}
    private final LinkedHashMap<Key, Entry> entries = new LinkedHashMap<>(8, 0.75f, true);
    private int generation;
    private String language;

    private static final class Entry {
        private final PreviewSession session;
        private Document visible;
        private long lastSeen;

        Entry(Path root, Key key) {
            session = new PreviewSession(root, key.variables(), result -> visible = result.visible(), key.inline());
            session.request(key.id(), true);
        }
    }

    /** Returns null until a successful compile. The host keeps its normal rendering as a fallback. */
    public static Document poll(String id, String namespace, String inline, Map<String, TypedValue> variables) {
        if (!McmcClientConfig.active().livePreview()) return null;
        return ACTIVE.read(FMLPaths.CONFIGDIR.get().resolve(McmcMod.MOD_ID), id, namespace, inline, variables, Util.getMillis());
    }

    Document read(Path root, String id, String namespace, String inline, Map<String, TypedValue> variables, long now) {
        int nextGeneration = McmcResourceManager.INSTANCE.reloadGeneration();
        String lang = McmcResourceManager.currentClientLanguage();
        if (nextGeneration != generation || !lang.equals(language)) {
            clear();
            generation = nextGeneration;
            language = lang;
        }
        String ns = namespace == null || namespace.isBlank() ? McmcMod.MOD_ID : namespace;
        boolean embedded = id == null || id.isBlank();
        if (embedded && (inline == null || inline.isBlank())) return null;
        String target = embedded ? ns + ":__inline" : id.contains(":") ? id : ns + ":" + id;
        var key = new Key(target, embedded ? inline : null, Map.copyOf(variables));
        Entry entry = entries.computeIfAbsent(key, k -> new Entry(root, k));
        if (entries.size() > MAX_ACTIVE) entries.pollFirstEntry().getValue().session.close();
        entry.lastSeen = now;
        entry.session.tick(now);
        return entry.visible;
    }

    public static void tick() {
        if (ACTIVE.entries.isEmpty()) return;
        if (!McmcClientConfig.active().livePreview()) reset();
        else ACTIVE.expire(Util.getMillis());
    }

    void expire(long now) {
        while (!entries.isEmpty() && now - entries.firstEntry().getValue().lastSeen > IDLE_MS) {
            entries.pollFirstEntry().getValue().session.close();
        }
    }

    public static void reset() {
        ACTIVE.clear();
    }

    void clear() {
        entries.values().forEach(entry -> entry.session.close());
        entries.clear();
    }
}
