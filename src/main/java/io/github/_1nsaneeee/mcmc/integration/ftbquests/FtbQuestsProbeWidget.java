package io.github._1nsaneeee.mcmc.integration.ftbquests;

import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import io.github._1nsaneeee.mcmc.document.CommonMarkProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * P0 minimal FTB Library Widget embedded inside FTB Quests ViewQuestPanel.
 * Verifies coordinate mapping, CJK wrapping, and native ItemStack drawing inside FTB Library UI.
 */
public final class FtbQuestsProbeWidget extends Widget {
    private static final int PADDING = 6;
    private static final int LINE_HEIGHT = 10;

    private final CommonMarkProbe.ParseSummary summary;
    private final List<FormattedCharSequence> wrappedLines;
    private final ItemStack probeStack = new ItemStack(Items.FURNACE, 1);

    public FtbQuestsProbeWidget(Panel panel, List<String> rawLines) {
        super(panel);
        String body = stripHeader(rawLines);
        this.summary = CommonMarkProbe.parse(body);

        int targetWidth = Math.max(120, panel.getWidth() - 4);
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = new ArrayList<>();
        String previewText = body.isBlank() ? "(empty #!mcmc document)" : body;
        for (String rawLine : previewText.split("\n")) {
            if (rawLine.isEmpty()) {
                lines.add(FormattedCharSequence.EMPTY);
            } else {
                lines.addAll(font.split(Component.literal(rawLine), targetWidth - PADDING * 2));
            }
        }
        this.wrappedLines = lines;

        int computedHeight = PADDING * 2 + 24 + Math.max(1, lines.size()) * LINE_HEIGHT + 8;
        this.setSize(targetWidth, computedHeight);
    }

    private static String stripHeader(List<String> rawLines) {
        if (rawLines == null || rawLines.size() <= 1) {
            return "";
        }
        return String.join("\n", rawLines.subList(1, rawLines.size()));
    }

    @Override
    public void draw(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
        Font font = Minecraft.getInstance().font;
        graphics.fill(x, y, x + w, y + h, 0xCC1B1F29);
        graphics.renderOutline(x, y, w, h, 0xFFE9B65C);

        int cursorY = y + PADDING;
        graphics.renderItem(this.probeStack, x + PADDING, cursorY);
        String header = String.format(
                "MC P0 Host Probe (h=%d, p=%d, t=%d)",
                summary.headings().size(),
                summary.paragraphCount(),
                summary.tableCount()
        );
        graphics.drawString(font, header, x + PADDING + 20, cursorY + 4, 0xFFE9B65C, true);
        cursorY += 22;

        for (FormattedCharSequence line : this.wrappedLines) {
            graphics.drawString(font, line, x + PADDING, cursorY, 0xFFDCE2EC, false);
            cursorY += LINE_HEIGHT;
        }
    }

    @Override
    public void addMouseOverText(TooltipList list) {
        list.add(Component.literal("Rendered by MinecraftMarkCapability (mcmc) P0 Probe"));
    }
}
