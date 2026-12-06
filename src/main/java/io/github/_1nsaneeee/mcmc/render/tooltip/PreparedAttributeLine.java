package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

import java.util.List;

/** Travels with the specific tooltip whose modifiers were skipped, not with the last hovered item.
 * Text-only consumers still receive a readable representation of the card. */
record PreparedAttributeLine(McmcTooltipData card, Component fallback) implements Component {
    static PreparedAttributeLine of(McmcTooltipData card) {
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
        return new PreparedAttributeLine(card, text.isEmpty() ? card.contextStack().getHoverName() : Component.literal(text.toString()));
    }

    static boolean appendPreparedCard(List<Either<FormattedText, TooltipComponent>> entries) {
        for (var it = entries.listIterator(); it.hasNext();) {
            if (it.next().left().orElse(null) instanceof PreparedAttributeLine line) {
                it.remove();
                entries.add(Either.right(line.card()));
                return true;
            }
        }
        return false;
    }

    public Style getStyle() { return fallback.getStyle(); }
    public ComponentContents getContents() { return fallback.getContents(); }
    public List<Component> getSiblings() { return fallback.getSiblings(); }
    public FormattedCharSequence getVisualOrderText() { return fallback.getVisualOrderText(); }
}
