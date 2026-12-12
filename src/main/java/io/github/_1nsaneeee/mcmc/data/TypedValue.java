package io.github._1nsaneeee.mcmc.data;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Strongly typed static data value from pack globals.json.
 */
public sealed interface TypedValue permits
        TypedValue.TextVal,
        TypedValue.IntVal,
        TypedValue.DecimalVal,
        TypedValue.BoolVal,
        TypedValue.Rows,
        ItemContextData.ModifierList {

    record Rows(List<Map<String, TypedValue>> entries) implements TypedValue {
        public Rows {
            entries = entries.stream().map(Map::copyOf).toList();
        }

        @Override
        public String asDisplayString() {
            return Integer.toString(entries.size());
        }
    }

    String asDisplayString();

    default OptionalInt asInt() {
        return OptionalInt.empty();
    }

    default Optional<Float> asFloat() {
        return Optional.empty();
    }

    default Optional<Boolean> asBoolean() {
        return Optional.empty();
    }

    record TextVal(String value) implements TypedValue {
        @Override
        public String asDisplayString() {
            return value == null ? "" : value;
        }
    }

    record IntVal(long value) implements TypedValue {
        @Override
        public String asDisplayString() {
            return Long.toString(value);
        }

        @Override
        public OptionalInt asInt() {
            if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                return OptionalInt.empty();
            }
            return OptionalInt.of((int) value);
        }

        @Override
        public Optional<Float> asFloat() {
            return Optional.of((float) value);
        }
    }

    record DecimalVal(double value) implements TypedValue {
        @Override
        public String asDisplayString() {
            if (value == Math.rint(value) && Math.abs(value) < 1e12) {
                return Long.toString((long) value);
            }
            return Double.toString(value);
        }

        @Override
        public Optional<Float> asFloat() {
            return Float.isFinite((float) value) ? Optional.of((float) value) : Optional.empty();
        }
    }

    record BoolVal(boolean value) implements TypedValue {
        @Override
        public String asDisplayString() {
            return Boolean.toString(value);
        }

        @Override
        public Optional<Boolean> asBoolean() {
            return Optional.of(value);
        }
    }
}
