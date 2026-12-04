package io.github._1nsaneeee.mcmc.interaction;

import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Core-owned, third-party-free hook for optional item interaction enhancers (e.g. JEI R/U/Bookmark, future EMI).
 * Core dispatches hovered ItemStack key/click events here; when no enhancer is installed, calls are safe no-ops.
 */
public interface ItemInteractionHandler {
    List<ItemInteractionHandler> HANDLERS = new CopyOnWriteArrayList<>();

    static void register(ItemInteractionHandler handler) {
        if (handler != null) {
            HANDLERS.add(handler);
        }
    }

    static void unregister(ItemInteractionHandler handler) {
        if (handler != null) {
            HANDLERS.remove(handler);
        }
    }

    static boolean dispatchKeyPressed(ItemStack hoveredStack, int keyCode, int scanCode, int modifiers) {
        if (hoveredStack == null || hoveredStack.isEmpty()) {
            return false;
        }
        for (ItemInteractionHandler handler : HANDLERS) {
            if (handler.onKeyPressed(hoveredStack, keyCode, scanCode, modifiers)) {
                return true;
            }
        }
        return false;
    }

    static boolean dispatchItemClicked(ItemStack hoveredStack, int button, boolean shiftDown) {
        if (hoveredStack == null || hoveredStack.isEmpty()) {
            return false;
        }
        for (ItemInteractionHandler handler : HANDLERS) {
            if (handler.onItemClicked(hoveredStack, button, shiftDown)) {
                return true;
            }
        }
        return false;
    }

    boolean onKeyPressed(ItemStack stack, int keyCode, int scanCode, int modifiers);

    boolean onItemClicked(ItemStack stack, int button, boolean shiftDown);
}
