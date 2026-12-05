package io.github._1nsaneeee.mcmc.interaction;

import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Core-owned, third-party-free hook for optional item interaction enhancers (e.g. JEI and EMI).
 * Core dispatches hovered ItemStack key/click events here; when no enhancer is installed, calls are safe no-ops.
 */
public interface ItemInteractionHandler {
    List<ItemInteractionHandler> HANDLERS = new CopyOnWriteArrayList<>();

    static void register(ItemInteractionHandler handler) {
        if (handler == null) {
            return;
        }
        synchronized (HANDLERS) {
            if (HANDLERS.stream().anyMatch(registered -> registered == handler)) {
                return;
            }
            int priority = handler.priority();
            int index = 0;
            while (index < HANDLERS.size() && HANDLERS.get(index).priority() >= priority) {
                index++;
            }
            HANDLERS.add(index, handler);
        }
    }

    static void unregister(ItemInteractionHandler handler) {
        if (handler != null) {
            synchronized (HANDLERS) {
                HANDLERS.removeIf(registered -> registered == handler);
            }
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

    default int priority() {
        return 0;
    }

    boolean onKeyPressed(ItemStack stack, int keyCode, int scanCode, int modifiers);

    boolean onItemClicked(ItemStack stack, int button, boolean shiftDown);
}
