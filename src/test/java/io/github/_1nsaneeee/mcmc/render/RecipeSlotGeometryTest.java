package io.github._1nsaneeee.mcmc.render;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeSlotGeometryTest {
    @Test
    void oversizedDecorativeBackgroundDoesNotExpandTheCompassHitArea() {
        var painted = new RecipeSlotGeometry.Bounds(0, 2, 66, 26);
        var slot = RecipeSlotGeometry.find(painted, (x, y) -> x >= 34 && x < 50 && y >= 10 && y < 26);
        assertEquals(new RecipeSlotGeometry.Bounds(34, 10, 16, 16), slot);
    }

    @Test
    void decorativeOnlyAndEmptyAreasAreNotExported() {
        assertNull(RecipeSlotGeometry.find(new RecipeSlotGeometry.Bounds(0, 0, 100, 25), (x, y) -> false));
    }
}
