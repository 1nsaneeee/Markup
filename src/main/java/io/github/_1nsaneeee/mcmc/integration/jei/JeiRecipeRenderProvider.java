package io.github._1nsaneeee.mcmc.integration.jei;

import io.github._1nsaneeee.mcmc.render.RecipeRenderProvider;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.render.RecipeSlotGeometry;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * High-priority JEI recipe rendering backend.
 * Resolves vanilla and modded recipes by identifier via JEI's IRecipeManager and renders
 * its native IRecipeLayoutDrawable with full border bounds, synced game-tick animation, and exact scaling.
 */
public final class JeiRecipeRenderProvider implements RecipeRenderProvider {
    private volatile IJeiRuntime runtime;
    private final Map<String, Optional<IRecipeLayoutDrawable<?>>> layoutCache = new ConcurrentHashMap<>();
    private final Map<String, Long> lastTickedGameTime = new ConcurrentHashMap<>();
    private final Map<IRecipeSlotDrawable, SlotGeometry> slotGeometry = new java.util.IdentityHashMap<>();

    private record SlotGeometry(RecipeSlotGeometry.Bounds painted, RecipeSlotGeometry.Bounds hover) {}

    public void setRuntime(IJeiRuntime runtime) {
        this.runtime = runtime;
        clearCache();
        ExternalContent.invalidate();
    }

    public void clearCache() {
        this.layoutCache.clear();
        this.lastTickedGameTime.clear();
        synchronized (slotGeometry) {
            slotGeometry.clear();
        }
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public Optional<RecipeRenderer.Size> measure(String recipeId, float scale) {
        Optional<IRecipeLayoutDrawable<?>> drawableOpt = resolveDrawable(recipeId);
        if (drawableOpt.isEmpty()) {
            return Optional.empty();
        }
        IRecipeLayoutDrawable<?> drawable = drawableOpt.get();
        drawable.setPosition(0, 0);
        Rect2i borderRect = drawable.getRectWithBorder();
        int w = Math.max(24, Math.round(borderRect.getWidth() * scale));
        int h = Math.max(16, Math.round(borderRect.getHeight() * scale));
        return Optional.of(new RecipeRenderer.Size(w, h));
    }

    @Override
    public boolean render(
            GuiGraphicsExtractor graphics,
            Font font,
            DocumentTheme theme,
            String recipeId,
            int x,
            int y,
            float scale,
            List<RecipeRenderer.SlotHit> outSlotHits
    ) {
        Optional<IRecipeLayoutDrawable<?>> drawableOpt = resolveDrawable(recipeId);
        if (drawableOpt.isEmpty()) {
            return false;
        }

        IRecipeLayoutDrawable<?> drawable = drawableOpt.get();
        tickOncePerGameTick(recipeId, drawable);

        // Compute exact border inset so JEI's outer frame is never clipped on top/left
        drawable.setPosition(0, 0);
        Rect2i innerRect = drawable.getRect();
        Rect2i borderRect = drawable.getRectWithBorder();
        int insetX = Math.max(0, innerRect.getX() - borderRect.getX());
        int insetY = Math.max(0, innerRect.getY() - borderRect.getY());
        drawable.setPosition(insetX, insetY);

        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(x, y);
            if (Math.abs(scale - 1.0f) >= 0.01f) {
                graphics.pose().scale(scale, scale);
            }
            drawable.drawRecipe(graphics, -10000, -10000);
        } finally {
            graphics.pose().popMatrix();
        }

        // Export slot hit boxes aligned with inset + scale so tooltips & R/U/Bookmark match visually
        if (outSlotHits != null) {
            for (IRecipeSlotView slot : drawable.getRecipeSlotsView().getSlotViews()) {
                if (!(slot instanceof IRecipeSlotDrawable slotDrawable)) {
                    continue;
                }
                Optional<ItemStack> stackOpt = slot.getDisplayedIngredient(VanillaTypes.ITEM_STACK);
                if (stackOpt.isPresent() && !stackOpt.get().isEmpty()) {
                    RecipeSlotGeometry.Bounds hit = resolvedHoverBounds(slotDrawable);
                    if (hit != null) {
                        var screen = hit.project(x, y, insetX, insetY, scale);
                        outSlotHits.add(new RecipeRenderer.SlotHit(
                                screen.x(), screen.y(), screen.width(), screen.height(), stackOpt.get().copy()));
                    }
                }
            }
        }
        return true;
    }

    private RecipeSlotGeometry.Bounds resolvedHoverBounds(IRecipeSlotDrawable slot) {
        Rect2i rendered = slot.getAreaIncludingBackground();
        var painted = new RecipeSlotGeometry.Bounds(rendered.getX(), rendered.getY(),
                rendered.getWidth(), rendered.getHeight());
        synchronized (slotGeometry) {
            SlotGeometry result = slotGeometry.get(slot);
            if (result == null || !result.painted().equals(painted)) {
                result = new SlotGeometry(painted, RecipeSlotGeometry.find(painted, slot::isMouseOver));
                slotGeometry.put(slot, result);
            }
            return result.hover();
        }
    }

    private void tickOncePerGameTick(String recipeId, IRecipeLayoutDrawable<?> drawable) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        Long prev = this.lastTickedGameTime.put(recipeId, now);
        if (prev == null || prev != now) {
            drawable.tick();
        }
    }

    private Optional<IRecipeLayoutDrawable<?>> resolveDrawable(String recipeId) {
        IJeiRuntime rt = this.runtime;
        if (rt == null || recipeId == null || recipeId.isBlank()) {
            return Optional.empty();
        }
        return this.layoutCache.computeIfAbsent(recipeId.trim(), id -> findDrawableInJei(rt, id));
    }

    private static Optional<IRecipeLayoutDrawable<?>> findDrawableInJei(IJeiRuntime rt, String recipeId) {
        Identifier targetId = Identifier.tryParse(recipeId);
        if (targetId == null) {
            return Optional.empty();
        }

        IRecipeManager manager = rt.getRecipeManager();
        IFocusGroup emptyFocus = rt.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();

        List<IRecipeCategory<?>> categories = manager.createRecipeCategoryLookup().get().toList();
        for (IRecipeCategory<?> category : categories) {
            Optional<IRecipeLayoutDrawable<?>> found = findInCategory(manager, category, targetId, emptyFocus);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static <T> Optional<IRecipeLayoutDrawable<?>> findInCategory(
            IRecipeManager manager,
            IRecipeCategory<T> category,
            Identifier targetId,
            IFocusGroup emptyFocus
    ) {
        return manager.createRecipeLookup(category.getRecipeType())
                .get()
                .filter(recipe -> matchesRecipeId(category, recipe, targetId))
                .findFirst()
                .flatMap(recipe -> manager.createRecipeLayoutDrawable(category, recipe, emptyFocus))
                .map(d -> d);
    }

    private static <T> boolean matchesRecipeId(IRecipeCategory<T> category, T recipe, Identifier targetId) {
        if (recipe instanceof RecipeHolder<?> holder && targetId.equals(holder.id().identifier())) {
            return true;
        }
        return targetId.equals(category.getIdentifier(recipe));
    }
}
