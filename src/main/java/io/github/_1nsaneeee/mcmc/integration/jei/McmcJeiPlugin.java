package io.github._1nsaneeee.mcmc.integration.jei;

import com.mojang.blaze3d.platform.InputConstants;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.interaction.ItemInteractionHandler;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IBookmarkManager;
import mezz.jei.api.runtime.IJeiKeyMappings;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Optional JEI integration plugin.
 * Discovered automatically by JEI when present; Core never references this class directly.
 * Provides:
 *   1. High-priority JeiRecipeRenderProvider (supports all vanilla & modded machine recipes).
 *   2. R (show recipes), U (show uses), A / Shift+Left-Click (toggle JEI bookmark) on any hovered ItemStack.
 */
@JeiPlugin
public final class McmcJeiPlugin implements IModPlugin {
    private static final Identifier PLUGIN_UID = Identifier.fromNamespaceAndPath(McmcMod.MOD_ID, "jei_plugin");

    private final JeiRecipeRenderProvider recipeProvider = new JeiRecipeRenderProvider();
    private final JeiItemInteractionHandler itemHandler = new JeiItemInteractionHandler();
    private boolean registered = false;

    @Override
    public Identifier getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        this.recipeProvider.setRuntime(jeiRuntime);
        this.itemHandler.setRuntime(jeiRuntime);
        if (!this.registered) {
            RecipeRenderer.registerProvider(this.recipeProvider);
            ItemInteractionHandler.register(this.itemHandler);
            this.registered = true;
        }
        McmcMod.LOGGER.info("Markup JEI integration active (R/U/Bookmark + JEI recipe renderer enabled).");
    }

    @Override
    public void onRuntimeUnavailable() {
        this.recipeProvider.setRuntime(null);
        this.itemHandler.setRuntime(null);
    }

    private static final class JeiItemInteractionHandler implements ItemInteractionHandler {
        private volatile IJeiRuntime runtime;

        void setRuntime(IJeiRuntime runtime) {
            this.runtime = runtime;
        }

        @Override
        public boolean onKeyPressed(ItemStack stack, int keyCode, int scanCode, int modifiers) {
            IJeiRuntime rt = this.runtime;
            if (rt == null || stack.isEmpty()) {
                return false;
            }
            InputConstants.Key key = InputConstants.getKey(new KeyEvent(keyCode, scanCode, modifiers));
            IJeiKeyMappings keys = rt.getKeyMappings();

            if (keys.getShowRecipe().isActiveAndMatches(key)) {
                showFocus(rt, stack, RecipeIngredientRole.OUTPUT);
                return true;
            }
            if (keys.getShowUses().isActiveAndMatches(key)) {
                showFocus(rt, stack, RecipeIngredientRole.INPUT);
                return true;
            }
            if (keys.getBookmark().isActiveAndMatches(key)) {
                return toggleBookmark(rt, stack);
            }
            return false;
        }

        @Override
        public boolean onItemClicked(ItemStack stack, int button, boolean shiftDown) {
            IJeiRuntime rt = this.runtime;
            if (rt == null || stack.isEmpty()) {
                return false;
            }
            // Shift + Left-Click toggles JEI bookmark without conflicting with normal link clicks
            if (button == 0 && shiftDown) {
                return toggleBookmark(rt, stack);
            }
            return false;
        }

        private static void showFocus(IJeiRuntime rt, ItemStack stack, RecipeIngredientRole role) {
            IFocus<ItemStack> focus = rt.getJeiHelpers().getFocusFactory()
                    .createFocus(role, VanillaTypes.ITEM_STACK, stack.copy());
            rt.getRecipesGui().show(focus);
        }

        private static boolean toggleBookmark(IJeiRuntime rt, ItemStack stack) {
            Optional<ITypedIngredient<ItemStack>> typedOpt = rt.getIngredientManager()
                    .createTypedIngredient(VanillaTypes.ITEM_STACK, stack.copy(), true);
            if (typedOpt.isEmpty()) {
                return false;
            }
            ITypedIngredient<ItemStack> typed = typedOpt.get();
            IBookmarkManager bookmarks = rt.getBookmarkManager();
            boolean changed;
            if (bookmarks.contains(typed)) {
                changed = bookmarks.remove(typed);
            } else {
                changed = bookmarks.add(typed);
            }
            if (changed) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            return changed;
        }
    }
}
