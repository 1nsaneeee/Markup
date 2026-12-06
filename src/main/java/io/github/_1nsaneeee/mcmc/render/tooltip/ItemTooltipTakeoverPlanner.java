package io.github._1nsaneeee.mcmc.render.tooltip;

import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;

final class ItemTooltipTakeoverPlanner {
    enum Decision { PASS_THROUGH, APPEND_SHIFT_HINT, REPLACE_WITH_CARD, APPEND_CARD }

    private ItemTooltipTakeoverPlanner() {
    }

    static boolean shouldSkipVanillaAttributes(ItemTooltipBindings.BindingEntry binding, RenderTree tree, boolean shiftDown) {
        return binding != null && binding.mode() == ItemTooltipBindings.Mode.REPLACE_ATTRIBUTES
                && plan(binding, tree, shiftDown) == Decision.APPEND_CARD;
    }

    static Decision plan(ItemTooltipBindings.BindingEntry binding, RenderTree tree, boolean shiftDown) {
        if (binding == null || tree == null || tree.ops().isEmpty() || tree.totalHeight() <= 0) {
            return Decision.PASS_THROUGH;
        }
        if (binding.requireShift() && !shiftDown) {
            return Decision.APPEND_SHIFT_HINT;
        }
        return binding.mode() == ItemTooltipBindings.Mode.REPLACE ? Decision.REPLACE_WITH_CARD : Decision.APPEND_CARD;
    }
}
