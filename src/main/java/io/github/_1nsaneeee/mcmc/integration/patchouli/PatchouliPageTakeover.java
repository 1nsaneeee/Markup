package io.github._1nsaneeee.mcmc.integration.patchouli;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.integration.ftbquests.FtbQuestsHeaderParser;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.resource.PatchouliBindings;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.BookPage;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookEntry;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Host controller for intrusive Patchouli page takeover.
 * Supports three opt-in takeover sources (in priority order):
 *   1. Custom page type "markup:document" (PageMcmcDocument)
 *   2. Declarative bindings in assets/<ns>/markup/bindings/patchouli.json or config/markup/bindings/patchouli.json
 *   3. Opt-in "#!markup" header inside any Patchouli page's "text" field
 *
 * Non-opted-in Patchouli pages remain 100% untouched.
 */
public final class PatchouliPageTakeover {
    // Safe inner paper bounds inside Patchouli's 272x180 book texture:
    // keeps content clear of leather borders, corner ornaments, center spine, and bottom back arrow.
    private static final int PAPER_TOP_OFFSET = 14;
    private static final int PAPER_HEIGHT = 148;
    private static final int SINGLE_LEFT_OFFSET = 16;
    private static final int SINGLE_RIGHT_OFFSET = 142;
    private static final int SINGLE_PAGE_WIDTH = 114;
    private static final int DOUBLE_PAGE_WIDTH = 240;
    private static final Map<GuiBookEntry, EntryHostState> HOST_STATES = new WeakHashMap<>();

    private PatchouliPageTakeover() {
    }

    public record TakeoverSpec(
            String resourceId,
            String inlineMarkdown,
            String themeId,
            String namespace,
            boolean spanBoth
    ) {
        public boolean isExternalResource() {
            return resourceId != null && !resourceId.isBlank();
        }
    }

    private static final class PageSlotState {
        private BookPage boundPage;
        private int boundPageIndex = -1;
        private int lastReloadGen = -1;
        private String activeDocOverride;
        private TakeoverSpec spec;
        private final DocumentView view = new DocumentView();
        private int x;
        private int y;
        private int width;
        private int height;
        private boolean renderedThisFrame;

        boolean contains(double mouseX, double mouseY) {
            return this.renderedThisFrame
                    && mouseX >= this.x && mouseX < this.x + this.width
                    && mouseY >= this.y && mouseY < this.y + this.height;
        }
    }

    private static final class EntryHostState {
        private final PageSlotState left = new PageSlotState();
        private final PageSlotState right = new PageSlotState();
    }

    /**
     * Intercepts GuiBookEntry.drawPage(...).
     * Returns true if Markup handled (or suppressed) this page and vanilla rendering should be cancelled.
     */
    public static boolean onDrawPage(
            GuiBookEntry gui,
            BookPage leftPage,
            BookPage rightPage,
            BookPage targetPage,
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {
        if (gui == null || targetPage == null) {
            return false;
        }
        EntryHostState host = HOST_STATES.computeIfAbsent(gui, k -> new EntryHostState());
        boolean isLeft = targetPage == leftPage;
        boolean isRight = targetPage == rightPage;
        if (!isLeft && !isRight) {
            return false;
        }

        int spread = gui.getSpread();
        int leftIndex = spread * 2;
        int rightIndex = leftIndex + 1;

        if (isLeft) {
            host.left.renderedThisFrame = false;
            host.right.renderedThisFrame = false;
        }

        // If the left page spans across both pages, suppress rendering of the right page entirely
        if (isRight && leftPage != null) {
            if (isLeftSpanningBoth(gui, leftPage)) {
                host.right.renderedThisFrame = false;
                return true;
            }
        }

        int pageIndex = isLeft ? leftIndex : rightIndex;
        Optional<TakeoverSpec> specOpt = resolveSpec(gui.getEntry(), targetPage, pageIndex);
        if (specOpt.isEmpty()) {
            PageSlotState slot = isLeft ? host.left : host.right;
            slot.renderedThisFrame = false;
            return false;
        }

        TakeoverSpec spec = specOpt.get();
        PageSlotState slot = isLeft ? host.left : host.right;

        // GuiBook.drawScreenAfterScale already translated PoseStack by (bookLeft, bookTop),
        // while GuiGraphicsExtractor.enableScissor and incoming mouseX/mouseY use screen-space coordinates.
        // Undo the local book translation so scissor, rendering, and hit-testing share one exact coordinate space.
        int drawX = gui.bookLeft + (isLeft ? SINGLE_LEFT_OFFSET : SINGLE_RIGHT_OFFSET);
        int drawY = gui.bookTop + PAPER_TOP_OFFSET;
        int drawW = (isLeft && spec.spanBoth()) ? DOUBLE_PAGE_WIDTH : SINGLE_PAGE_WIDTH;
        int drawH = PAPER_HEIGHT;

        slot.x = drawX;
        slot.y = drawY;
        slot.width = drawW;
        slot.height = drawH;
        slot.renderedThisFrame = true;

        graphics.pose().pushMatrix();
        graphics.pose().translate(-gui.bookLeft, -gui.bookTop);
        try {
            syncSlot(gui, slot, targetPage, pageIndex, spec);
            slot.view.refreshPreview(spec.resourceId(), spec.namespace(), spec.inlineMarkdown());
            if (!slot.view.hasVisibleContent(drawW - 8)) {
                slot.renderedThisFrame = false;
                return false;
            }
            slot.view.render(graphics, drawX, drawY, drawW, drawH, mouseX, mouseY);
        } catch (Throwable ex) {
            McmcMod.LOGGER.error("Markup failed to render Patchouli page {}#{}: {}",
                    gui.getEntry() != null ? gui.getEntry().getId() : "unknown", pageIndex, ex.getMessage(), ex);
            slot.renderedThisFrame = false;
            return false;
        } finally {
            graphics.pose().popMatrix();
        }
        return true;
    }

    /**
     * Suppresses Patchouli's right-page filler graphic when the left page is an Markup span="both" document.
     */
    public static boolean isLeftSpanningBoth(GuiBookEntry gui, BookPage leftPage) {
        if (gui == null || leftPage == null) {
            return false;
        }
        EntryHostState host = HOST_STATES.get(gui);
        return host != null && host.left.boundPage == leftPage && host.left.renderedThisFrame
                && host.left.spec != null && host.left.spec.spanBoth();
    }

    /**
     * Renders hover overlays (item tooltips, recipe popups, copy feedback) above both book pages.
     */
    public static void onDrawForegroundOverlay(GuiBookEntry gui, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        EntryHostState host = HOST_STATES.get(gui);
        if (host == null) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(-gui.bookLeft, -gui.bookTop);
        try {
            if (host.left.renderedThisFrame) {
                host.left.view.renderHoveredOverlay(graphics, gui.width, gui.height, mouseX, mouseY);
            }
            if (host.right.renderedThisFrame) {
                host.right.view.renderHoveredOverlay(graphics, gui.width, gui.height, mouseX, mouseY);
            }
        } finally {
            graphics.pose().popMatrix();
        }
    }

    public static boolean onMouseClicked(GuiBookEntry gui, double mouseX, double mouseY, int button) {
        EntryHostState host = HOST_STATES.get(gui);
        if (host == null) {
            return false;
        }
        if (host.left.contains(mouseX, mouseY) && host.left.view.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return host.right.contains(mouseX, mouseY) && host.right.view.mouseClicked(mouseX, mouseY, button);
    }

    public static boolean onMouseScrolled(GuiBookEntry gui, double scaledMouseX, double scaledMouseY, double scrollY) {
        EntryHostState host = HOST_STATES.get(gui);
        if (host == null) {
            return false;
        }
        if (host.left.contains(scaledMouseX, scaledMouseY) && host.left.view.mouseScrolled(scrollY)) {
            return true;
        }
        return host.right.contains(scaledMouseX, scaledMouseY) && host.right.view.mouseScrolled(scrollY);
    }

    public static boolean onKeyPressed(GuiBookEntry gui, int keyCode, int scanCode, int modifiers) {
        EntryHostState host = HOST_STATES.get(gui);
        if (host == null) {
            return false;
        }
        if (host.left.renderedThisFrame && host.left.view.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return host.right.renderedThisFrame && host.right.view.keyPressed(keyCode, scanCode, modifiers);
    }

    public static Optional<TakeoverSpec> resolveSpec(BookEntry entry, BookPage page, int pageIndex) {
        if (page == null) {
            return Optional.empty();
        }

        // 1. Explicit custom page type "markup:document"
        if (page instanceof PageMcmcDocument mcmcPage) {
            return Optional.of(new TakeoverSpec(
                    mcmcPage.resolvedResourceId(),
                    mcmcPage.resolvedInlineMarkdown(),
                    mcmcPage.resolvedThemeId(),
                    mcmcPage.resolvedNamespace(),
                    mcmcPage.isSpanBoth()
            ));
        }

        // 2. Zero-intrusion declarative bindings (config/markup/bindings/patchouli.json or resource packs)
        if (entry != null && entry.getId() != null) {
            Optional<PatchouliBindings.BindingEntry> bound = McmcResourceManager.INSTANCE
                    .patchouliBindings()
                    .resolve(entry.getId().toString(), pageIndex);
            if (bound.isPresent()) {
                PatchouliBindings.BindingEntry b = bound.get();
                return Optional.of(new TakeoverSpec(b.resourceId(), "", b.themeId(), b.namespace(), b.spanBoth()));
            }
        }

        // 3. Opt-in "#!markup" header in page JSON "text" field
        String rawText = extractSourceText(page.sourceObject);
        if (rawText != null && rawText.stripLeading().startsWith("#!")) {
            List<String> lines = Arrays.asList(rawText.replace("\r\n", "\n").split("\n", -1));
            Optional<FtbQuestsHeaderParser.ParsedHeader> parsedOpt = FtbQuestsHeaderParser.parse(lines);
            if (parsedOpt.isPresent()) {
                FtbQuestsHeaderParser.ParsedHeader parsed = parsedOpt.get();
                boolean spanBoth = hasSpanBothFlag(lines.getFirst());
                return Optional.of(new TakeoverSpec(
                        parsed.resourceId(),
                        parsed.inlineBody(),
                        parsed.themeId(),
                        parsed.namespace(),
                        spanBoth
                ));
            }
        }

        return Optional.empty();
    }

    private static void syncSlot(
            GuiBookEntry gui,
            PageSlotState slot,
            BookPage page,
            int pageIndex,
            TakeoverSpec spec
    ) {
        int gen = McmcResourceManager.INSTANCE.reloadGeneration();
        boolean pageChanged = slot.boundPage != page || slot.boundPageIndex != pageIndex;
        boolean specChanged = !Objects.equals(slot.spec, spec);
        if (!pageChanged && !specChanged && slot.lastReloadGen == gen) {
            return;
        }
        if (pageChanged || specChanged) {
            slot.activeDocOverride = null;
        }
        slot.boundPage = page;
        slot.boundPageIndex = pageIndex;
        slot.spec = spec;
        slot.lastReloadGen = gen;

        DocumentTheme theme = (spec.themeId() != null && !spec.themeId().isBlank())
                ? McmcResourceManager.INSTANCE.getTheme(spec.themeId())
                : DocumentTheme.VANILLA;
        slot.view.setTheme(theme);
        slot.view.setOnDocumentLinkClick(target -> handleLinkClick(gui, slot, target));

        Document doc = resolveDocument(spec, slot.activeDocOverride);
        slot.view.setDocument(doc);
    }

    private static Document resolveDocument(TakeoverSpec spec, String activeDocOverride) {
        String targetRes = (activeDocOverride != null && !activeDocOverride.isBlank())
                ? activeDocOverride
                : spec.resourceId();
        if (targetRes != null && !targetRes.isBlank()) {
            return McmcResourceManager.INSTANCE.loadDocument(targetRes).orElse(null);
        }
        return McmcResourceManager.INSTANCE.compileSource(
                spec.inlineMarkdown(),
                spec.namespace()
        );
    }

    private static void handleLinkClick(GuiBookEntry gui, PageSlotState slot, String target) {
        if (target == null || target.isBlank()) {
            return;
        }
        String trimmed = target.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith("patchouli:")) {
            String entryPart = trimmed.substring("patchouli:".length()).trim();
            int pageNum = 0;
            int hash = entryPart.indexOf('#');
            if (hash > 0) {
                try {
                    pageNum = Math.max(0, Integer.parseInt(entryPart.substring(hash + 1).trim()));
                } catch (NumberFormatException ignored) {
                }
                entryPart = entryPart.substring(0, hash).trim();
            }
            Identifier entryRl = Identifier.tryParse(entryPart);
            if (entryRl != null) {
                gui.navigateToEntry(entryRl, pageNum, true);
            }
            return;
        }

        // Navigate in-place to another Markup document inside this Patchouli page
        if (slot.spec != null) {
            Document targetDoc = resolveDocument(slot.spec, trimmed);
            if (targetDoc != null && !targetDoc.blocks().isEmpty()) {
                slot.activeDocOverride = trimmed;
                slot.view.setDocument(targetDoc);
            }
        }
    }

    private static String extractSourceText(JsonObject sourceObject) {
        if (sourceObject == null || !sourceObject.has("text")) {
            return null;
        }
        JsonElement el = sourceObject.get("text");
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString())
                ? el.getAsString()
                : null;
    }

    private static boolean hasSpanBothFlag(String headerLine) {
        if (headerLine == null) {
            return false;
        }
        for (String token : headerLine.trim().split("\\s+")) {
            int eq = token.indexOf('=');
            if (eq > 0 && eq < token.length() - 1) {
                String k = token.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                String v = token.substring(eq + 1).trim().replace("\"", "").replace("'", "");
                if (k.equals("span")) {
                    return PatchouliBindings.parseSpanBoth(v);
                }
            }
        }
        return false;
    }
}
