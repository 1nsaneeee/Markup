package io.github._1nsaneeee.mcmc.semantic;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registry of loaded SemanticToken definitions indexed by resource id (e.g. "mcmc:energy").
 */
public final class SemanticTokenRegistry {
    public static final SemanticTokenRegistry EMPTY = new SemanticTokenRegistry(Map.of());

    private final Map<String, SemanticToken> tokens;

    public SemanticTokenRegistry(Map<String, SemanticToken> tokens) {
        this.tokens = Collections.unmodifiableMap(new LinkedHashMap<>(tokens));
    }

    public Optional<SemanticToken> get(String tokenId, String defaultNamespace) {
        if (tokenId == null || tokenId.isBlank()) {
            return Optional.empty();
        }
        String trimmed = tokenId.trim();
        SemanticToken direct = tokens.get(trimmed);
        if (direct != null) {
            return Optional.of(direct);
        }
        if (!trimmed.contains(":") && defaultNamespace != null && !defaultNamespace.isBlank()) {
            return Optional.ofNullable(tokens.get(defaultNamespace + ":" + trimmed));
        }
        return Optional.empty();
    }

    public Map<String, SemanticToken> all() {
        return tokens;
    }
}
