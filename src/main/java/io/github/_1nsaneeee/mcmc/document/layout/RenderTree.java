package io.github._1nsaneeee.mcmc.document.layout;

import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;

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

    public int contentWidth(TextRenderBackend backend, DocumentTheme theme) {
        int width = 0;
        for (DrawOp op : ops) {
            width = Math.max(width, op.x() + op.width(backend, theme));
        }
        return width;
    }

    public boolean hasVisibleContent() {
        for (DrawOp op : ops) {
            boolean visible = switch (op) {
                case DrawOp.TextRun text -> !text.text().isBlank();
                case DrawOp.Rect rect -> rect.width() > 0 && rect.height() > 0 && rect.color() >>> 24 != 0;
                case DrawOp.Outline outline -> outline.width() > 0 && outline.height() > 0 && outline.color() >>> 24 != 0;
                default -> true;
            };
            if (visible) {
                return true;
            }
        }
        return false;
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
            DrawOp.ExternalDraw,
            DrawOp.ImageDraw,
            DrawOp.IconDraw {
        int x();

        int y();

        default DrawOp shiftedDown(int dy) {
            int top = y() + dy;
            return switch (this) {
                case Rect r -> new Rect(x(), top, r.width(), r.height(), r.color());
                case Outline o -> new Outline(x(), top, o.width(), o.height(), o.color());
                case TextRun t -> new TextRun(x(), top, t.text(), t.style(), t.color(), t.dropShadow(), t.scale());
                case ItemDraw i -> new ItemDraw(x(), top, i.itemId(), i.count(), i.slotFrame(), i.scale(), i.componentsSpec());
                case ExternalDraw e -> new ExternalDraw(x(), top, e.content());
                case ImageDraw i -> new ImageDraw(x(), top, i.width(), i.height(), i.textureId());
                case IconDraw i -> new IconDraw(x(), top, i.size(), i.iconSpec(), i.tintColor());
            };
        }

        default int width(TextRenderBackend backend, DocumentTheme theme) {
            return switch (this) {
                case Rect rect -> rect.width();
                case Outline outline -> outline.width();
                case TextRun text -> backend.measureWidth(text.text(), text.style(), theme, text.scale());
                case ItemDraw item -> Math.max(1, Math.round((item.slotFrame() ? 18 : 16) * item.scale()));
                case ExternalDraw external -> external.content().width();
                case ImageDraw image -> image.width();
                case IconDraw icon -> icon.size();
            };
        }

        default int height(TextRenderBackend backend, DocumentTheme theme) {
            return switch (this) {
                case Rect rect -> rect.height();
                case Outline outline -> outline.height();
                case TextRun text -> backend.lineHeight(theme, text.scale()) + 1;
                case ItemDraw item -> width(backend, theme);
                case ExternalDraw external -> external.content().height();
                case ImageDraw image -> image.height();
                case IconDraw icon -> icon.size();
            };
        }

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
                float scale,
                String componentsSpec
        ) implements DrawOp {
            public ItemDraw(int x, int y, String itemId, int count, boolean slotFrame, float scale) {
                this(x, y, itemId, count, slotFrame, scale, null);
            }
        }

        record ExternalDraw(
                int x,
                int y,
                ExternalContent content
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
