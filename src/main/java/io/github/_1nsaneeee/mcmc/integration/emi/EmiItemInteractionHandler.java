package io.github._1nsaneeee.mcmc.integration.emi;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.config.SidebarType;
import dev.emi.emi.input.EmiBind;
import dev.emi.emi.runtime.EmiFavorites;
import dev.emi.emi.runtime.EmiPersistentData;
import dev.emi.emi.screen.EmiScreenManager;
import io.github._1nsaneeee.mcmc.interaction.ItemInteractionHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

public final class EmiItemInteractionHandler implements ItemInteractionHandler {
    @Override
    public int priority() {
        return 110;
    }

    @Override
    public boolean onKeyPressed(ItemStack stack, int keyCode, int scanCode, int modifiers) {
        if (!canHandle(stack)) {
            return false;
        }

        if (matchesKey(EmiConfig.viewRecipes, keyCode, scanCode)) {
            EmiApi.displayRecipes(EmiStack.of(stack.copy()));
            return true;
        }
        if (matchesKey(EmiConfig.viewUses, keyCode, scanCode)) {
            EmiApi.displayUses(EmiStack.of(stack.copy()));
            return true;
        }
        if (matchesKey(EmiConfig.favorite, keyCode, scanCode)) {
            toggleFavorite(stack);
            return true;
        }
        return false;
    }

    @Override
    public boolean onItemClicked(ItemStack stack, int button, boolean shiftDown) {
        if (button != 0 || !shiftDown || !canHandle(stack)) {
            return false;
        }
        toggleFavorite(stack);
        return true;
    }

    private static boolean canHandle(ItemStack stack) {
        return !stack.isEmpty() && Minecraft.getInstance().player != null && EmiApi.getRecipeManager() != null;
    }

    private static boolean matchesKey(EmiBind bind, int keyCode, int scanCode) {
        return bind != null && bind.matchesKey(keyCode, scanCode);
    }

    private static void toggleFavorite(ItemStack stack) {
        EmiStack emiStack = EmiStack.of(stack.copy());
        if (EmiFavorites.removeFavorite(emiStack)) {
            // EMI saves additions itself, but removeFavorite only updates the list.
            EmiPersistentData.save();
        } else {
            EmiFavorites.addFavorite(emiStack);
        }
        EmiScreenManager.repopulatePanels(SidebarType.FAVORITES);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
