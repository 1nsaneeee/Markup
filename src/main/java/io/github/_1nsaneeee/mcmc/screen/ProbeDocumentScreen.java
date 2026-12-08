package io.github._1nsaneeee.mcmc.screen;

import io.github._1nsaneeee.mcmc.document.CommonMarkProbe;
import io.github._1nsaneeee.mcmc.integration.IntegrationBootstrap;
import io.github._1nsaneeee.mcmc.render.ClientRecipeProbe;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * P0 standalone document reader probe screen.
 * Verifies: CJK + Latin wrapping, scissor clipping + mouse wheel scrolling,
 * native ItemStack rendering + hover tooltip, bundled CommonMark parsing,
 * and synchronized vanilla recipe lookup without JEI.
 */
public final class ProbeDocumentScreen extends Screen {
    private static final String SAMPLE_MARKDOWN = """
            # 蒸汽时代 / Steam Age

            制作熔炉，开启工业化进程。本界面用于验证 P0 独立阅读链路（无第三方 Mod 依赖）。

            | 能力 | 状态 |
            | --- | --- |
            | CommonMark + GFM | OK |
            | 原生 ItemStack & Tooltip | OK |
            """;

    private final CommonMarkProbe.ParseSummary markdownSummary;
    private final List<ItemSlot> itemSlots = new ArrayList<>();
    private Optional<ClientRecipeProbe.RecipePreview> furnaceRecipe = Optional.empty();
    private Optional<ClientRecipeProbe.RecipePreview> ironSmeltRecipe = Optional.empty();
    private int recipeRevision = -1;

    private double scrollOffset = 0.0;
    private int maxScroll = 0;

    public ProbeDocumentScreen() {
        super(Component.translatable("screen.markup.probe.title"));
        this.markdownSummary = CommonMarkProbe.parse(SAMPLE_MARKDOWN);
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(
                Button.builder(Component.translatable("gui.done"), btn -> this.onClose())
                        .bounds(this.width / 2 - 50, this.height - 32, 100, 20)
                        .build()
        );
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.maxScroll > 0) {
            this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * 18.0, 0.0, this.maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int revision = ExternalContent.revision();
        if (this.recipeRevision != revision) {
            this.recipeRevision = revision;
            this.furnaceRecipe = ClientRecipeProbe.lookup(Identifier.withDefaultNamespace("furnace"));
            this.ironSmeltRecipe = ClientRecipeProbe.lookup(Identifier.withDefaultNamespace("iron_ingot_from_smelting_raw_iron"));
        }
        this.itemSlots.clear();

        int panelWidth = Math.min(460, this.width - 32);
        int panelLeft = (this.width - panelWidth) / 2;
        int panelTop = 20;
        int panelBottom = Math.max(panelTop + 40, this.height - 42);
        int panelHeight = panelBottom - panelTop;

        // Document panel surface
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelBottom, 0xE6181A20);
        graphics.outline(panelLeft, panelTop, panelWidth, panelHeight, 0xFF3A4150);

        int x = panelLeft + 16;
        int contentWidth = Math.max(80, panelWidth - 36);
        int startY = panelTop + 14 - (int) Math.round(this.scrollOffset);
        int y = startY;

        // Strict scissor clipping inside panel borders
        graphics.enableScissor(panelLeft + 1, panelTop + 1, panelLeft + panelWidth - 1, panelBottom - 1);

        // Title
        String heading = markdownSummary.headings().isEmpty() ? "Markup" : markdownSummary.headings().getFirst();
        y = drawWrapped(graphics, Component.literal(heading), x, y, contentWidth, 0xFFE9B65C, true, 12);
        y += 4;

        // Intro text with CJK + Latin wrapping
        Component intro = Component.literal(
                "渲染探针：验证独立 Screen 渲染、中英文自动换行、真实 ItemStack 及其原生 Tooltip，"
                        + "以及不依赖 JEI 的客户端配方读取。"
        );
        y = drawWrapped(graphics, intro, x, y, contentWidth, 0xFFDCE2EC, false, 11);
        y += 6;

        // CommonMark & Optional Integrations status (wrapped to prevent horizontal overflow)
        String statusLine = String.format(
                "CommonMark AST: headings=%d, paragraphs=%d, tables=%d | FTB Quests loaded=%s",
                markdownSummary.headings().size(),
                markdownSummary.paragraphCount(),
                markdownSummary.tableCount(),
                IntegrationBootstrap.isFtbQuestsLoaded()
        );
        y = drawWrapped(graphics, Component.literal(statusLine), x, y, contentWidth, 0xFF8FA3BF, false, 11);
        y += 8;

        // Native ItemStack row
        y = drawWrapped(graphics, Component.literal("原生 ItemStack 渲染（悬停查看原生 Tooltip）："), x, y, contentWidth, 0xFFFFFFFF, false, 11);
        y += 4;
        addItemSlot(graphics, x, y, new ItemStack(Items.FURNACE, 1));
        addItemSlot(graphics, x + 26, y, new ItemStack(Items.IRON_INGOT, 32));
        addItemSlot(graphics, x + 52, y, new ItemStack(Items.CRAFTING_TABLE, 1));
        addItemSlot(graphics, x + 78, y, new ItemStack(Items.COAL, 16));
        y += 26;

        // Synchronized vanilla recipe probes
        y = renderRecipeSection(graphics, x, y, contentWidth, "原版工作台配方探针 (minecraft:furnace)", this.furnaceRecipe);
        y += 8;
        y = renderRecipeSection(graphics, x, y, contentWidth, "原版熔炉配方探针 (minecraft:iron_ingot_from_smelting_raw_iron)", this.ironSmeltRecipe);
        y += 10;

        graphics.disableScissor();

        // Update scroll bounds and draw subtle scrollbar when overflowing
        int totalContentHeight = (y - startY) + 14;
        this.maxScroll = Math.max(0, totalContentHeight - panelHeight);
        if (this.scrollOffset > this.maxScroll) {
            this.scrollOffset = this.maxScroll;
        }
        if (this.maxScroll > 0) {
            int trackX = panelLeft + panelWidth - 6;
            int trackTop = panelTop + 4;
            int trackHeight = panelHeight - 8;
            int thumbHeight = Math.max(18, (int) ((double) panelHeight / totalContentHeight * trackHeight));
            int thumbY = trackTop + (int) ((this.scrollOffset / this.maxScroll) * (trackHeight - thumbHeight));
            graphics.fill(trackX, trackTop, trackX + 3, trackTop + trackHeight, 0x44FFFFFF);
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xAA9BB0CC);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        // Render native item tooltip outside scissor, only when cursor is within the visible panel viewport
        if (mouseX > panelLeft && mouseX < panelLeft + panelWidth && mouseY > panelTop && mouseY < panelBottom) {
            for (ItemSlot slot : this.itemSlots) {
                if (mouseX >= slot.x && mouseX < slot.x + 18 && mouseY >= slot.y && mouseY < slot.y + 18) {
                    graphics.setTooltipForNextFrame(this.font, slot.stack, mouseX, mouseY);
                    break;
                }
            }
        }
    }

    private int drawWrapped(
            GuiGraphicsExtractor graphics,
            Component text,
            int x,
            int y,
            int maxWidth,
            int color,
            boolean dropShadow,
            int lineHeight
    ) {
        List<FormattedCharSequence> lines = this.font.split(text, maxWidth);
        for (FormattedCharSequence line : lines) {
            graphics.text(this.font, line, x, y, color, dropShadow);
            y += lineHeight;
        }
        return y;
    }

    private int renderRecipeSection(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int contentWidth,
            String label,
            Optional<ClientRecipeProbe.RecipePreview> previewOpt
    ) {
        y = drawWrapped(graphics, Component.literal(label), x, y, contentWidth, 0xFF9CD1A0, false, 11);
        y += 2;

        if (previewOpt.isEmpty()) {
            return drawWrapped(
                    graphics,
                    Component.literal("未收到该配方（请确认已进入世界且服务器安装了 Markup）"),
                    x,
                    y,
                    contentWidth,
                    0xFFE16A66,
                    false,
                    11
            );
        }

        ClientRecipeProbe.RecipePreview preview = previewOpt.get();
        y = drawWrapped(graphics, Component.literal("类型: " + preview.kind()), x, y, contentWidth, 0xFFAAB4C4, false, 11);
        y += 2;

        int slotX = x;
        int slotY = y;
        int rightLimit = x + contentWidth - 40;
        int shown = 0;
        for (ItemStack input : preview.sampleInputs()) {
            if (input.isEmpty()) {
                continue;
            }
            if (slotX + 18 > rightLimit && slotX > x) {
                slotX = x;
                slotY += 20;
            }
            addItemSlot(graphics, slotX, slotY, input);
            slotX += 20;
            shown++;
            if (shown >= 9) {
                break;
            }
        }

        graphics.text(this.font, "->", slotX + 4, slotY + 5, 0xFFE9B65C, false);
        addItemSlot(graphics, slotX + 20, slotY, preview.result());
        return slotY + 24;
    }

    private void addItemSlot(GuiGraphicsExtractor graphics, int x, int y, ItemStack stack) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF262B36);
        graphics.outline(x, y, 18, 18, 0xFF4A5366);
        graphics.item(stack, x + 1, y + 1);
        graphics.itemDecorations(this.font, stack, x + 1, y + 1);
        this.itemSlots.add(new ItemSlot(x, y, stack));
    }

    private record ItemSlot(int x, int y, ItemStack stack) {
    }
}
