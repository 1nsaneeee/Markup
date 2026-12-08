package io.github._1nsaneeee.mcmc.render;

public final class RecipeSlotGeometry {
    private RecipeSlotGeometry() {}
    public record Bounds(int x, int y, int width, int height) {
        public Bounds project(int originX, int originY, int insetX, int insetY, float scale) {
            int left = Math.round((insetX + x) * scale);
            int top = Math.round((insetY + y) * scale);
            int right = Math.round((insetX + x + width) * scale);
            int bottom = Math.round((insetY + y + height) * scale);
            return new Bounds(originX + left, originY + top, Math.max(1, right - left), Math.max(1, bottom - top));
        }
    }
    @FunctionalInterface public interface HoverTest {
        boolean contains(double x, double y);
    }
    public static Bounds find(Bounds area, HoverTest hovered) {
        // The native rectangular hover target can be smaller than the painted background.
        // Bound sampling so third-party recipe decorations cannot cause excessive work.
        if (area.width <= 0 || area.height <= 0 || (long) area.width * area.height > 262_144) {
            return null;
        }
        int right = area.x + area.width;
        int bottom = area.y + area.height;
        for (int y = area.y; y < bottom; y++) {
            for (int x = area.x; x < right; x++) {
                if (!hovered.contains(x + 0.5, y + 0.5)) continue;
                int endX = x + 1;
                while (endX < right && hovered.contains(endX + 0.5, y + 0.5)) endX++;
                int endY = y + 1;
                while (endY < bottom && hovered.contains(x + 0.5, endY + 0.5)) endY++;
                return new Bounds(x, y, endX - x, endY - y);
            }
        }
        return null;
    }
}
