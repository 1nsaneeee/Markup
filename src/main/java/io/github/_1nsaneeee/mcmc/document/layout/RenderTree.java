package io.github._1nsaneeee.mcmc.document.layout;

import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;

import java.util.List;

/**
 * Immutable laid-out render tree produced by DocumentLayoutEngine.
 * Coordinates are local to the document content origin (0, 0).
 */
public record RenderTree(
        int width,
        int totalHeight,
        List<DrawOp> ops,
        List<HitRegion> hits
) {
    public RenderTree {
        ops = List.copyOf(ops);
        hits = List.copyOf(hits);
    }

    public record HitRegion(
            int x,
            int y,
            int width,
            int height,
            HoverAttachment hover,
            ClickAttachment click
    ) {
        public boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    public sealed interface DrawOp permits
            DrawOp.Rect,
            DrawOp.Outline,
            DrawOp.TextRun,
            DrawOp.ItemDraw,
            DrawOp.RecipeDraw,
            DrawOp.ImageDraw,
            DrawOp.IconDraw {

        record Rect(int x, int y, int width, int height, int color) implements DrawOp {
        }

        record Outline(int x, int y, int width, int height, int color) implements DrawOp {
        }

        record TextRun(
                int x,
                int y,
                String text,
                TextStyle style,
                int color,
                boolean dropShadow,
                float scale
        ) implements DrawOp {
        }

        record ItemDraw(
                int x,
                int y,
                String itemId,
                int count,
                boolean slotFrame,
                float scale
        ) implements DrawOp {
        }

        record RecipeDraw(
                int x,
                int y,
                String recipeId,
                float scale
        ) implements DrawOp {
        }

        record ImageDraw(
                int x,
                int y,
                int width,
                int height,
                String textureId
        ) implements DrawOp {
        }

        /**
         * Unified 3-in-1 inline semantic icon: "icon:<builtin>", "item:<itemId>", or "<ns>:<texturePath>".
         */
        record IconDraw(
                int x,
                int y,
                int size,
                String iconSpec,
                int tintColor
        ) implements DrawOp {
        }
    }
}
