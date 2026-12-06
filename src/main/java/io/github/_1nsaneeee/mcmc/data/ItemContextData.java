package io.github._1nsaneeee.mcmc.data;

import java.util.List;
import java.util.Map;

/** Read-only values used to compile an item card. No game objects enter the document cache. */
public record ItemContextData(String id, String name, int count, int damage, int maxDamage,
                              boolean enchanted, List<ModifierEntry> modifiers) {
    public ItemContextData(String id, String name, int count, int damage, int maxDamage,
                           List<ModifierEntry> modifiers) {
        this(id, name, count, damage, maxDamage, false, modifiers);
    }

    public ItemContextData {
        maxDamage = Math.max(0, maxDamage);
        damage = Math.clamp(damage, 0, maxDamage);
        modifiers = List.copyOf(modifiers);
    }

    public int durability() {
        return maxDamage - damage;
    }

    public double durabilityPercent() {
        return maxDamage == 0 ? 0 : 100.0 * durability() / maxDamage;
    }

    public Map<String, TypedValue> variables() {
        return Map.of("item.id", new TypedValue.TextVal(id),
                "item.name", new TypedValue.TextVal(name),
                "item.count", new TypedValue.IntVal(count),
                "item.damage", new TypedValue.IntVal(damage),
                "item.maxDamage", new TypedValue.IntVal(maxDamage),
                "item.durability", new TypedValue.IntVal(durability()),
                "item.durabilityPercent", new TypedValue.DecimalVal(durabilityPercent()),
                "item.enchanted", new TypedValue.BoolVal(enchanted),
                "item.modifiers", new ModifierList(modifiers));
    }

    public enum Operation { ADD_VALUE, ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL }

    public record ModifierEntry(String attributeId, String displayKey, boolean translationKey,
                                String slotGroup, double amount, Operation operation) {
        public boolean isModifierValue() {
            return true;
        }

        public boolean appliesTo(String slot) {
            return switch (slot) {
                case "any" -> true;
                case "mainhand", "offhand" -> slotGroup.equals("any") || slotGroup.equals("hand") || slot.equals(slotGroup);
                case "feet", "legs", "chest", "head", "body" -> slotGroup.equals("any") || slotGroup.equals("armor") || slot.equals(slotGroup);
                case "hand", "armor" -> slotGroup.equals("any") || slot.equals(slotGroup);
                default -> false;
            };
        }
    }

    public record ModifierList(List<ModifierEntry> entries) implements TypedValue {
        public ModifierList {
            entries = List.copyOf(entries);
        }

        @Override
        public String asDisplayString() {
            return Integer.toString(entries.size());
        }
    }
}
