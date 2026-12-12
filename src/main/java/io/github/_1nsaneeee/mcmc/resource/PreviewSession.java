package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** One reader owns one session. Only file sampling happens outside the client thread. */
public final class PreviewSession implements AutoCloseable {
    public record Result(Document visible, boolean stale, int version, List<String> messages) {}

    private final McmcResourceManager resources = McmcResourceManager.INSTANCE;
    private final Path root;
    private final Map<String, TypedValue> variables;
    private final Consumer<Result> publish;
    private final String inline;
    private final ExecutorService reader = Executors.newSingleThreadExecutor(
            Thread.ofVirtual().name("Markup preview reader").factory());
    private CompletableFuture<Map<String, PreviewFiles.Sample>> pending;
    private String id;
    private String language;
    private int generation;
    private boolean automatic;
    private boolean refresh;
    private long due;
    private record Page(Document document, int version, Set<String> dependencies, Map<String, String> origins) {}
    private final LinkedHashMap<String, Page> history = new LinkedHashMap<>();
    private Document lastGood;
    private int version;
    private Set<String> watched = Set.of();
    private Set<String> successful = Set.of();
    private Map<String, PreviewFiles.Sample> candidate;
    private Map<String, PreviewFiles.Sample> applied;
    private Map<String, String> origins = Map.of();

    public PreviewSession(Map<String, TypedValue> variables, Consumer<Result> publish) {
        this(FMLPaths.CONFIGDIR.get().resolve(McmcMod.MOD_ID), variables, publish);
    }

    PreviewSession(Path root, Map<String, TypedValue> variables, Consumer<Result> publish) {
        this(root, variables, publish, null);
    }

    PreviewSession(Path root, Map<String, TypedValue> variables, Consumer<Result> publish, String inline) {
        this.inline = inline;
        this.root = root.toAbsolutePath().normalize();
        this.variables = Map.copyOf(variables);
        this.publish = publish;
    }

    public void request(String target, boolean automatic) {
        String next = target.contains(":") ? target : McmcMod.MOD_ID + ":" + target;
        if (next.endsWith(".md")) next = next.substring(0, next.length() - 3);
        String lang = McmcResourceManager.currentClientLanguage();
        if (!lang.equals(language)) history.clear();
        if (!next.equals(id) || !lang.equals(language)) {
            if (lastGood != null && lang.equals(language)) {
                history.put(id, new Page(lastGood, version, successful, origins));
                if (history.size() > 16) history.pollFirstEntry();
            }
            Page previous = history.remove(next);
            lastGood = previous == null ? null : previous.document();
            version = previous == null ? 0 : previous.version();
            watched = successful = previous == null ? Set.of() : previous.dependencies();
            origins = previous == null ? Map.of() : previous.origins();
        }
        id = next;
        language = lang;
        generation = resources.reloadGeneration();
        pause();
        this.automatic = automatic;
        refresh = true;
        due = 0;
    }

    public void pause() {
        automatic = refresh = false;
        candidate = applied = null;
        // A superseded read can finish, but only the current future can ever publish.
        if (pending != null) pending.cancel(false);
        pending = null;
    }

    public void tick(long now) {
        if (reader.isShutdown() || !(automatic || refresh)) return;
        if (resources.reloadGeneration() != generation || !language.equals(McmcResourceManager.currentClientLanguage())) {
            request(id, automatic);
        }
        if (pending == null) {
            if (now < due) return;
            var names = watched;
            pending = CompletableFuture.supplyAsync(() -> PreviewFiles.read(root, names), reader);
            return;
        }
        if (!pending.isDone()) return;
        var complete = pending;
        pending = null;
        due = now + 250;
        Result result;
        Map<String, PreviewFiles.Sample> samples = null;
        try {
            samples = complete.join();
            result = accept(samples, now);
        } catch (RuntimeException ex) {
            McmcMod.LOGGER.warn("Failed to preview {}", id, ex);
            refresh = false;
            candidate = null;
            applied = samples;
            result = new Result(lastGood, lastGood != null, version, List.of(ex.toString()));
        }
        if (result != null) publish.accept(result);
    }

    private Result accept(Map<String, PreviewFiles.Sample> samples, long now) {
        if (samples.equals(applied)) {
            candidate = null;
            return null;
        }
        // Confirm that the editor has finished replacing the file before publishing.
        if (!samples.isEmpty() && !samples.equals(candidate)) {
            candidate = samples;
            due = now + 90;
            return null;
        }
        PreviewFiles files = new PreviewFiles(samples);
        var result = resources.preview(id, language, variables, files, inline);
        var dependencies = files.requested();
        if (!samples.keySet().containsAll(dependencies)) {
            // Newly discovered nested template. Do not publish an intermediate fallback.
            watched = union(watched, dependencies);
            due = now;
            return null;
        }
        candidate = null;
        refresh = false;
        var messages = new ArrayList<>(result.messages());
        if (result.document() != null) {
            lastGood = result.document();
            version++;
            successful = dependencies;
            files.origins().forEach((key, source) -> {
                if (origins.containsKey(key) && !Objects.equals(source, origins.get(key))) {
                    messages.add(origins.get(key) + " → " + source);
                }
            });
            origins = files.origins();
        }
        watched = union(successful, dependencies);
        // A pack-only document cannot change until the resource generation changes.
        if (watched.isEmpty()) due = Long.MAX_VALUE;
        var retained = new java.util.HashMap<>(samples);
        retained.keySet().retainAll(watched);
        applied = Map.copyOf(retained);
        return new Result(lastGood, result.document() == null && lastGood != null, version, List.copyOf(messages));
    }

    private static Set<String> union(Set<String> left, Set<String> right) {
        if (left.containsAll(right)) return left;
        var all = new HashSet<>(left);
        all.addAll(right);
        return Set.copyOf(all);
    }

    @Override public void close() {
        pause();
        reader.shutdownNow();
    }
}
