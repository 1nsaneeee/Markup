package io.github._1nsaneeee.mcmc.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * P0 probe verifying that Minecraft 1.21.1 client RecipeManager can resolve vanilla crafting & smelting recipes
 * without requiring JEI.
 */
public final class ClientRecipeProbe {
    private ClientRecipeProbe() {
    }

    public static Optional<RecipePreview> lookup(ResourceLocation recipeId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return Optional.empty();
        }
        RecipeManager manager = mc.level.getRecipeManager();
        RegistryAccess registries = mc.level.registryAccess();
        Optional<RecipeHolder<?>> holderOpt = manager.byKey(recipeId);
        if (holderOpt.isEmpty()) {
            return Optional.empty();
        }

        Recipe<?> recipe = holderOpt.get().value();
        ItemStack result = recipe.getResultItem(registries).copy();
        List<ItemStack> sampleInputs = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            ItemStack[] items = ingredient.getItems();
            sampleInputs.add(items.length > 0 ? items[0].copy() : ItemStack.EMPTY);
        }

        String kind;
        int gridWidth = 0;
        int gridHeight = 0;
        if (recipe instanceof ShapedRecipe shaped) {
            kind = "crafting_shaped";
            gridWidth = shaped.getWidth();
            gridHeight = shaped.getHeight();
        } else if (recipe instanceof CraftingRecipe) {
            kind = "crafting_shapeless";
        } else if (recipe instanceof SmeltingRecipe) {
            kind = "smelting";
        } else {
            kind = recipe.getType().toString();
        }

        return Optional.of(new RecipePreview(recipeId, kind, gridWidth, gridHeight, sampleInputs, result));
    }

    public record RecipePreview(
            ResourceLocation id,
            String kind,
            int gridWidth,
            int gridHeight,
            List<ItemStack> sampleInputs,
            ItemStack result
    ) {
    }
}
