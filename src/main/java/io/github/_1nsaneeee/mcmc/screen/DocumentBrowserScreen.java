package io.github._1nsaneeee.mcmc.screen;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.document.DocumentIndex;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DocumentBrowserScreen extends Screen {
    private record Result(String title, String id, String anchor) {}

    private static final int TOP = 52;
    private static final int ROW = 24;
    private final List<DocumentIndex> index = new ArrayList<>();
    private final List<Result> results = new ArrayList<>();
    private List<String> ids = List.of();
    private int generation = -1, documents, presets, cursor;
    private int left, panelWidth, rows, first, selected;
    private EditBox search;
    private String query = "";

    public DocumentBrowserScreen() {
        super(Component.translatable("markup.browse.title"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(460, width - 28);
        left = (width - panelWidth) / 2;
        rows = Math.max(1, (height - TOP - 33) / ROW);
        Component hint = Component.translatable("markup.browse.hint");
        String previous = search == null ? "" : search.getValue();
        search = addRenderableWidget(new EditBox(font, left, 26, panelWidth, 19, hint));
        search.setSuggestion(previous.isEmpty() ? hint.getString() : null);
        search.setMaxLength(128);
        search.setValue(previous);
        search.setResponder(value -> {
            search.setSuggestion(value.isEmpty() ? hint.getString() : null);
            query = value.strip().toLowerCase(Locale.ROOT);
            results.clear();
            index.forEach(this::addMatches);
            first = selected = 0;
        });
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + panelWidth - 70, height - 26, 70, 20).build());
        select(selected);
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    @Override
    public void tick() {
        var resources = McmcResourceManager.INSTANCE;
        if (generation != resources.reloadGeneration() || documents != McmcDocumentApi.revision()
                || presets != McmcTagPresetApi.revision()) {
            generation = resources.reloadGeneration();
            documents = McmcDocumentApi.revision();
            presets = McmcTagPresetApi.revision();
            ids = resources.listAvailableDocumentIds();
            index.clear();
            results.clear();
            first = selected = cursor = 0;
        }
        // Component factories can depend on the client thread. Spread large packs over several ticks.
        long deadline = System.nanoTime() + 4_000_000L;
        while (cursor < ids.size() && System.nanoTime() < deadline) {
            String id = ids.get(cursor++);
            resources.loadDocument(id).ifPresent(doc -> {
                var entry = DocumentIndex.of(id, doc);
                index.add(entry);
                addMatches(entry);
            });
        }
    }

    private void addMatches(DocumentIndex entry) {
        boolean whole = entry.id().toLowerCase(Locale.ROOT).contains(query)
                || entry.title().toLowerCase(Locale.ROOT).contains(query);
        boolean added = false;
        boolean firstHeading = true;
        for (var section : entry.sections()) {
            boolean isTitle = firstHeading && !section.anchor().isEmpty() && section.heading().equals(entry.title());
            if (!section.anchor().isEmpty()) firstHeading = false;
            if (!whole && !section.matches(query)) continue;
            if (!added && (whole || section.anchor().isEmpty())) {
                results.add(new Result(entry.title(), entry.id(), ""));
                added = true;
            }
            if (!section.anchor().isEmpty() && !(added && isTitle)) {
                results.add(new Result(section.heading(), entry.id(), section.anchor()));
            }
        }
    }

    private void select(int row) {
        selected = Math.clamp(row, 0, Math.max(0, results.size() - 1));
        first = Math.clamp(first, Math.max(0, selected - rows + 1), selected);
        first = Math.min(first, Math.max(0, results.size() - rows));
    }

    private void open(int row) {
        if (row < 0 || row >= results.size()) return;
        select(row);
        var result = results.get(row);
        String target = result.id() + (result.anchor().isEmpty() ? "" : "#" + result.anchor());
        minecraft.setScreen(new PreviewDocumentScreen(target, this));
    }

    private int rowAt(double x, double y) {
        if (x < left || x >= left + panelWidth || y < TOP || y >= TOP + rows * ROW) return -1;
        return first + (int) (y - TOP) / ROW;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int row = rowAt(event.x(), event.y());
        if (event.button() == 0 && row >= 0 && row < results.size()) {
            open(row);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (rowAt(x, y) < 0) return super.mouseScrolled(x, y, dx, dy);
        first = Math.clamp(first - (int) Math.signum(dy) * 3, 0, Math.max(0, results.size() - rows));
        select(Math.clamp(selected, first, first + rows - 1));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!search.isFocused()) return super.keyPressed(event);
        switch (event.key()) {
            case GLFW.GLFW_KEY_UP -> select(selected - 1);
            case GLFW.GLFW_KEY_DOWN -> select(selected + 1);
            case GLFW.GLFW_KEY_PAGE_UP -> select(selected - rows);
            case GLFW.GLFW_KEY_PAGE_DOWN -> select(selected + rows);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> open(selected);
            default -> { return super.keyPressed(event); }
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        g.text(font, title, left, 10, 0xFFFFFFFF);
        String count = cursor < ids.size() ? cursor + " / " + ids.size()
                : (results.isEmpty() ? "0" : (selected + 1) + " / " + results.size());
        g.text(font, count, left + panelWidth - font.width(count), 10, 0xFFCCCCCC);
        int hovered = rowAt(mx, my);
        for (int i = first; i < Math.min(first + rows, results.size()); i++) {
            int top = TOP + (i - first) * ROW;
            var result = results.get(i);
            boolean active = i == selected;
            g.fill(left, top, left + panelWidth, top + ROW - 1,
                    active ? 0xEE344655 : i == hovered ? 0xEE33383E : 0xCC15171B);
            if (active) g.fill(left, top, left + 2, top + ROW - 1, 0xFF91D9F6);
            int pad = result.anchor().isEmpty() ? 7 : 17;
            boolean showId = !result.title().equals(result.id());
            g.text(font, font.plainSubstrByWidth(result.title(), panelWidth - pad - 6),
                    left + pad, top + (showId ? 2 : 7), result.anchor().isEmpty() ? 0xFFFFFFFF : 0xFFE2E6EB, false);
            if (showId) g.text(font, font.plainSubstrByWidth(result.id(), panelWidth - pad - 6),
                    left + pad, top + 13, 0xFFABB9C5, false);
        }
        if (results.isEmpty()) {
            g.centeredText(font, Component.translatable(cursor < ids.size() ? "markup.browse.loading" : "markup.browse.empty"),
                    width / 2, TOP + 14, 0xFFEEEEEE);
        }
        g.text(font, Component.translatable("markup.browse.keys"), left, height - 20, 0xFFDDDDDD);
    }
}
