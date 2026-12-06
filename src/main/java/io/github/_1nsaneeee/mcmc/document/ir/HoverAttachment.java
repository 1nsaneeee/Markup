package io.github._1nsaneeee.mcmc.document.ir;

import java.util.List;

/**
 * Orthogonal hover attachment that can be bound to any carrier (text, item, inline recipe, group).
 * Pure carriers carry null by default; hover behavior is always explicit.
 */
public sealed interface HoverAttachment permits
        HoverAttachment.ItemTooltip,
        HoverAttachment.RecipeTooltip,
        HoverAttachment.TextTooltip,
        HoverAttachment.DocumentTooltip {

    record ItemTooltip(String itemId, int count, String componentsSpec) implements HoverAttachment {
        public ItemTooltip(String itemId, int count) {
            this(itemId, count, null);
        }
    }

    record RecipeTooltip(String recipeId, float scale) implements HoverAttachment {
    }

    record TextTooltip(String text) implements HoverAttachment {
    }

    record DocumentTooltip(List<BlockNode> blocks) implements HoverAttachment {
        public DocumentTooltip {
            blocks = List.copyOf(blocks);
        }
    }
}
