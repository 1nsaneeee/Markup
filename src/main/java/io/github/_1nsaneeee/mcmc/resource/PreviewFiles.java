package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Immutable file samples enter the compiler. A lookup records even absent language variants. */
final class PreviewFiles {
    record Sample(String text, String error) {}
    static final Sample MISSING = new Sample(null, null);
    private final Map<String, Sample> samples;
    private final Set<String> requested = new LinkedHashSet<>();
    private final Map<String, String> origins = new LinkedHashMap<>();
    private final Set<String> errors = new LinkedHashSet<>();

    PreviewFiles(Map<String, Sample> samples) {
        this.samples = samples;
    }

    static Map<String, Sample> read(Path root, Set<String> names) {
        var result = new LinkedHashMap<String, Sample>();
        for (String name : names) {
            try {
                Path file = root.resolve(name).normalize();
                int separator = name.indexOf('/');
                if (separator < 0 || !file.startsWith(root) || !name.endsWith(".md")
                        || !(name.startsWith("documents/") || name.startsWith("templates/"))) {
                    throw new IOException("Invalid Markup file path");
                }
                Path realFile = file.toRealPath();
                Path folder = root.toRealPath().resolve(name.substring(0, separator));
                if (!realFile.startsWith(folder) || !Files.isRegularFile(realFile)) {
                    throw new IOException("Outside Markup directory");
                }
                try (var input = Files.newInputStream(realFile)) {
                    result.put(name, new Sample(McmcResourceManager.readBoundedUtf8(input, true), null));
                }
            } catch (java.nio.charset.CharacterCodingException invalid) {
                result.put(name, new Sample(null, "Invalid UTF-8"));
            } catch (NoSuchFileException missing) {
                result.put(name, MISSING);
            } catch (IOException | java.nio.file.InvalidPathException ex) {
                result.put(name, new Sample(null, ex.getMessage()));
            }
        }
        return Map.copyOf(result);
    }

    String lookup(String folder, String id, String language, Map<String, String> pack) {
        if (!DocumentParser.isValidResourceIdFormat(id)) return null;
        int colon = id.indexOf(':');
        String prefix = id.substring(0, colon + 1);
        String path = id.substring(colon + 1);
        for (String variant : List.of(language + "/", "en_us/", "")) {
            String relative = variant + path;
            String key = prefix + relative;
            if (prefix.equals("local:") && relative.chars().filter(c -> c == '/').count() < 6) {
                String file = folder + "/" + relative + ".md";
                requested.add(file);
                Sample sample = samples.get(file);
                if (sample == null) continue;
                if (sample.error() != null) {
                    errors.add(file + " — " + sample.error());
                    return null;
                }
                if (sample.text() != null) {
                    origins.put(folder + "/" + id, file);
                    return sample.text();
                }
            }
            if (pack.containsKey(key)) {
                origins.put(folder + "/" + id, key);
                return pack.get(key);
            }
        }
        return null;
    }

    String templateSource(String id) { return origins.getOrDefault("templates/" + id, id); }
    Set<String> requested() { return Set.copyOf(requested); }
    List<String> errors() { return List.copyOf(errors); }
    Map<String, String> origins() { return Map.copyOf(origins); }
}
