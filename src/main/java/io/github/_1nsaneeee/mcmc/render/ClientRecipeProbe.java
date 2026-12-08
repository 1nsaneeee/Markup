package io.github._1nsaneeee.mcmc.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import java.util.List;
import java.util.Optional;

/**
 * Resolves exact recipe IDs from the server's NeoForge recipe sync, without JEI.
 */
public final class ClientRecipeProbe {
    private static RecipeMap recipes = RecipeMap.EMPTY;

    private ClientRecipeProbe() {
    }

    public static void updateRecipes(RecipeMap recipeMap) {
        recipes = recipeMap;
    }

    public static void clearRecipes() {
        recipes = RecipeMap.EMPTY;
    }

    public static Optional<RecipePreview> lookup(Identifier recipeId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return Optional.empty();
        }
        var holder = recipes.byKey(ResourceKey.create(Registries.RECIPE, recipeId));
        if (holder == null) {
            return Optional.empty();
        }
        ContextMap context = SlotDisplayContext.fromLevel(mc.level);
        return holder.value().display().stream()
                .filter(display -> display.isEnabled(mc.level.enabledFeatures()))
                .flatMap(display -> preview(recipeId, display, context).stream())
                .findFirst();
    }

    private static Optional<RecipePreview> preview(Identifier recipeId, RecipeDisplay display, ContextMap context) {
        return switch (display) {
            case ShapedCraftingRecipeDisplay shaped -> Optional.of(new RecipePreview(
                    recipeId, "crafting_shaped", shaped.width(), shaped.height(),
                    sampleInputs(shaped.ingredients(), context), shaped.result().resolveForFirstStack(context)));
            case ShapelessCraftingRecipeDisplay shapeless -> Optional.of(new RecipePreview(
                    recipeId, "crafting_shapeless", 0, 0,
                    sampleInputs(shapeless.ingredients(), context), shapeless.result().resolveForFirstStack(context)));
            case FurnaceRecipeDisplay furnace -> Optional.of(new RecipePreview(
                    recipeId, "smelting", 0, 0,
                    List.of(furnace.ingredient().resolveForFirstStack(context)), furnace.result().resolveForFirstStack(context)));
            default -> Optional.empty();
        };
    }

    private static List<ItemStack> sampleInputs(List<SlotDisplay> slots, ContextMap context) {
        return slots.stream().map(slot -> slot.resolveForFirstStack(context)).toList();
    }

    public record RecipePreview(
            Identifier id,
            String kind,
            int gridWidth,
            int gridHeight,
            List<ItemStack> sampleInputs,
            ItemStack result
    ) {
    }
}
