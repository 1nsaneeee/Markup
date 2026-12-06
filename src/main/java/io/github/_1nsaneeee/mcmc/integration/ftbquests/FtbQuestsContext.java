package io.github._1nsaneeee.mcmc.integration.ftbquests;

import io.github._1nsaneeee.mcmc.data.TypedValue;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Pure-Java helper for FTB Quests read-only context variables and "quest:<hexId>" link parsing.
 * Kept free of FTB Quests runtime classes so it can be unit-tested cleanly in pure Core.
 */
public final class FtbQuestsContext {
    private FtbQuestsContext() {
    }

    public static Map<String, TypedValue> buildVariables(
            String questId,
            String title,
            boolean completed,
            int progress
    ) {
        Map<String, TypedValue> vars = new LinkedHashMap<>();
        vars.put("quest.id", new TypedValue.TextVal(questId != null ? questId : ""));
        vars.put("quest.title", new TypedValue.TextVal(title != null ? title : ""));
        vars.put("quest.completed", new TypedValue.BoolVal(completed));
        vars.put("quest.progress", new TypedValue.IntVal(Math.max(0, Math.min(100, progress))));
        return Map.copyOf(vars);
    }

    /**
     * Parses a "quest:<hexId>" document link target into the unsigned 64-bit FTB Quests object ID.
     */
    public static OptionalLong parseQuestLinkTarget(String target) {
        if (target == null) {
            return OptionalLong.empty();
        }
        String trimmed = target.trim();
        if (!trimmed.toLowerCase(Locale.ROOT).startsWith("quest:")) {
            return OptionalLong.empty();
        }
        String rawId = trimmed.substring("quest:".length()).trim();
        if (rawId.startsWith("#")) {
            rawId = rawId.substring(1).trim();
        }
        if (rawId.isEmpty() || rawId.length() > 16) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseUnsignedLong(rawId, 16));
        } catch (NumberFormatException ignored) {
            return OptionalLong.empty();
        }
    }
}
