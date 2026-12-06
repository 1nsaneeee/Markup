package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

import java.util.List;
import java.util.Optional;

/** Travels with the specific tooltip whose modifiers were skipped, not with the last hovered item.
 * Text-only consumers still receive a readable representation of the card. */
record PreparedAttributeLine(McmcTooltipData card, String text) implements PlainTextContents {
    static Component of(McmcTooltipData card) {
        StringBuilder text = new StringBuilder();
        int lastY = Integer.MIN_VALUE;
        for (var op : card.tree().ops()) {
            if (op instanceof RenderTree.DrawOp.TextRun run) {
                if (run.y() != lastY && !text.isEmpty()) {
                    text.append('\n');
                }
                text.append(run.text());
                lastY = run.y();
            }
        }
        String fallback = text.isEmpty() ? card.contextStack().getHoverName().getString() : text.toString();
        return MutableComponent.create(new PreparedAttributeLine(card, fallback));
    }

    static boolean appendPreparedCard(List<Either<FormattedText, TooltipComponent>> entries) {
        for (var it = entries.listIterator(); it.hasNext();) {
            if (it.next().left().orElse(null) instanceof Component component
                    && component.getContents() instanceof PreparedAttributeLine line) {
                if (component.getSiblings().isEmpty()) {
                    it.remove();
                } else {
                    // A host may copy/style our line and attach its own text to it.
                    var remainder = Component.empty().setStyle(component.getStyle());
                    component.getSiblings().forEach(remainder::append);
                    it.set(Either.left(remainder));
                }
                entries.add(Either.right(line.card()));
                return true;
            }
        }
        return false;
    }

    @Override
    public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
        return consumer.accept(text);
    }

    @Override
    public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) {
        return consumer.accept(style, text);
    }
}
