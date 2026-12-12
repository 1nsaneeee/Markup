package io.github._1nsaneeee.mcmc.integration.ftbquests;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Visual external-document picker opened from FTB Quests edit mode.
 * Lists all documents from config/markup/documents/ and resource packs, supports search, theme & width selection,
 * one-click Quest ID copy, and writes a clean "#!markup resource=..." header back via FTB Quests' native sync.
 */
public final class SelectMcmcDocumentScreen extends Screen {
    private static final int ITEM_HEIGHT = 18;

    private final Screen returnScreen;
    private final String questId;
    private final String questTitle;
    private final Predicate<List<String>> onApplyDescription;
    private final QuestDescriptionEdit edit;
    private final String initialWidth;
    private String error;
    private boolean conflicted;
    private Button removeButton;

    private final List<String> allDocuments;
    private final List<String> filteredDocuments = new ArrayList<>();
    private final List<String> themeOptions = new ArrayList<>();

    private EditBox searchBox;
    private EditBox widthBox;
    private Button bindButton;

    private String selectedDocId;
    private int selectedThemeIndex = 0; // 0 = default (host dark)
    private double scrollOffset = 0.0;
    private int maxScroll = 0;
    private long lastClickMs = 0L;
    private String lastClickedDoc;
    private long copiedIdAtMs = 0L;

    // Cached list viewport bounds for mouse interaction
    private int listLeft;
    private int listTop;
    private int listWidth;
    private int listHeight;

    public SelectMcmcDocumentScreen(
            Screen returnScreen,
            String questId,
            String questTitle,
            FtbQuestsHeaderParser.ParsedHeader existing,
            QuestDescriptionEdit edit, Predicate<List<String>> onApplyDescription
    ) {
        super(Component.literal("选择 Markup 外部文档"));
        this.returnScreen = returnScreen;
        this.questId = questId == null ? "" : questId;
        this.questTitle = questTitle == null ? "" : questTitle;
        this.onApplyDescription = onApplyDescription;
        this.edit = edit;
        this.initialWidth = existing != null && existing.preferredWidth() > 0
                ? Integer.toString(existing.preferredWidth()) : "";

        this.allDocuments = McmcResourceManager.INSTANCE.listAvailableDocumentIds();
        this.themeOptions.add(""); // index 0 -> host default
        for (DocumentTheme theme : McmcResourceManager.INSTANCE.availableThemes()) {
            this.themeOptions.add(theme.id());
        }

        if (existing != null) {
            if (existing.isExternalResource()) {
                this.selectedDocId = QuestDescriptionEdit.qualified(existing);
            }
            if (existing.themeId() != null) {
                int idx = this.themeOptions.indexOf(existing.themeId());
                if (idx < 0) {
                    this.themeOptions.add(existing.themeId());
                    idx = this.themeOptions.size() - 1;
                }
                this.selectedThemeIndex = idx;
            }
        }
        if (this.selectedDocId == null && !this.allDocuments.isEmpty()) {
            this.selectedDocId = this.allDocuments.getFirst();
        }
        rebuildFilter("");
    }

    @Override
    protected void init() {
        super.init();
        int panelW = Math.min(360, this.width - 28);
        int panelH = Math.min(280, this.height - 28);
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Create local template button (writes config/markup/documents/quest_<id>.md without leaving game)
        this.addRenderableWidget(
                Button.builder(Component.literal("新建模板"), btn -> createLocalQuestTemplate())
                        .bounds(left + panelW - 126, top + 8, 58, 16)
                        .build()
        );

        // Copy Quest ID button (for authors using bindings/ftbquests.json)
        this.addRenderableWidget(
                Button.builder(Component.literal("复制 ID"), btn -> {
                            Minecraft.getInstance().keyboardHandler.setClipboard(this.questId);
                            this.copiedIdAtMs = System.currentTimeMillis();
                        })
                        .bounds(left + panelW - 64, top + 8, 54, 16)
                        .build()
        );

        // Search input
        String prevQuery = this.searchBox != null ? this.searchBox.getValue() : "";
        this.searchBox = new EditBox(this.font, left + 10, top + 30, panelW - 20, 18, Component.literal("搜索文档"));
        this.searchBox.setHint(Component.literal("输入关键词过滤 (如 local: / markup:demo)"));
        this.searchBox.setValue(prevQuery);
        this.searchBox.setResponder(this::rebuildFilter);
        this.addRenderableWidget(this.searchBox);
        this.setInitialFocus(this.searchBox);

        this.listLeft = left + 10;
        this.listTop = top + 54;
        this.listWidth = panelW - 20;
        this.listHeight = Math.max(48, panelH - 114);

        // Options row: Theme toggle + Width box
        int optY = top + panelH - 54;
        this.addRenderableWidget(
                Button.builder(Component.literal(themeButtonLabel()), btn -> {
                            this.selectedThemeIndex = (this.selectedThemeIndex + 1) % this.themeOptions.size();
                            btn.setMessage(Component.literal(themeButtonLabel()));
                        })
                        .bounds(left + 10, optY, panelW - 110, 20)
                        .build()
        );

        String prevWidth = this.widthBox != null ? this.widthBox.getValue() : initialWidth;
        this.widthBox = new EditBox(this.font, left + panelW - 62, optY + 1, 52, 18, Component.literal("宽度"));
        this.widthBox.setMaxLength(4);
        this.widthBox.setValue(prevWidth);
        this.widthBox.setHint(Component.literal("自动"));
        this.widthBox.setResponder(value -> updateBinding());
        this.addRenderableWidget(this.widthBox);

        // Action row: Bind / Unbind / Cancel
        int btnY = top + panelH - 28;
        int btnW = (panelW - 28) / 3;
        this.bindButton = this.addRenderableWidget(
                Button.builder(Component.literal("绑定到任务"), btn -> applyBinding())
                        .bounds(left + 10, btnY, btnW, 20)
                        .build()
        );
        removeButton = this.addRenderableWidget(Button.builder(Component.literal("解除绑定"),
                        btn -> confirm(edit.remove(), edit.removalEffect()))
                .bounds(left + 14 + btnW, btnY, btnW, 20).build());
        updateBinding();

        this.addRenderableWidget(
                Button.builder(Component.translatable("gui.cancel"), btn -> onClose())
                        .bounds(left + 18 + btnW * 2, btnY, btnW, 20)
                        .build()
        );
    }

    private void createLocalQuestTemplate() {
        String safeId = this.questId.replaceAll("[^a-zA-Z0-9_-]", "").toLowerCase(Locale.ROOT);
        if (safeId.isEmpty()) {
            safeId = "untitled";
        }
        String fileName = "quest_" + safeId;
        String docId = McmcResourceManager.LOCAL_NAMESPACE + ":" + fileName;
        Path docsDir = FMLPaths.CONFIGDIR.get().resolve(McmcMod.MOD_ID).resolve("documents");
        Path targetFile = docsDir.resolve(fileName + ".md");
        try {
            Files.createDirectories(docsDir);
            if (!Files.exists(targetFile)) {
                String template = "# " + this.questTitle + "\n\n"
                        + "<When var=\"quest.completed\" eq=\"false\">\n"
                        + "当前进度：{{ quest.progress }}%\n\n"
                        + "在这里编写任务指引、材料清单或 `<Recipe>` 配方。\n"
                        + "</When>\n\n"
                        + "<When var=\"quest.completed\" eq=\"true\">\n"
                        + "<Span bg=\"callout.info.bg\" color=\"callout.info.accent\"> 已完成 </Span> 本任务已达成！\n"
                        + "</When>\n";
                Files.writeString(targetFile, template, StandardCharsets.UTF_8);
            }
            if (!this.allDocuments.contains(docId)) {
                this.allDocuments.addFirst(docId);
            }
            this.selectedDocId = docId;
            if (this.searchBox != null) {
                this.searchBox.setValue("");
            }
            rebuildFilter("");
            if (this.bindButton != null) {
                updateBinding();
            }
            Minecraft.getInstance().reloadResourcePacks();
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to create local Markup quest template {}: {}", targetFile, ex.getMessage());
        }
    }

    private String themeButtonLabel() {
        String id = this.themeOptions.get(this.selectedThemeIndex);
        return id.isEmpty() ? "主题: 默认 (暗色宿主)" : "主题: " + id;
    }

    private void rebuildFilter(String query) {
        this.filteredDocuments.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (String id : this.allDocuments) {
            if (q.isEmpty() || id.toLowerCase(Locale.ROOT).contains(q)) {
                this.filteredDocuments.add(id);
            }
        }
        this.scrollOffset = 0.0;
        updateBinding();
    }

    private void updateBinding() {
        if (this.bindButton == null) return;
        boolean validWidth = QuestDescriptionEdit.validWidth(this.widthBox.getValue().strip());
        removeButton.active = !conflicted && edit.canRemove();
        if (conflicted) error = "任务或权限已变化，请重新打开";
        else if (!edit.editable()) error = "请先检查任务首行，无法安全改写";
        else error = validWidth ? null : "宽度应为 160–640 或留空";
        this.bindButton.active = error == null && this.filteredDocuments.contains(this.selectedDocId);
    }

    private void applyBinding() {
        updateBinding();
        if (!this.bindButton.active) return;
        var next = edit.bind(selectedDocId, themeOptions.get(selectedThemeIndex), widthBox.getValue().strip());
        confirm(next, "绑定 " + selectedDocId + "，保留原正文");
    }

    private void confirm(List<String> next, String effect) {
        Minecraft.getInstance().setScreen(new ConfirmScreen(ok -> {
            if (ok && onApplyDescription.test(next)) {
                onClose();
            } else {
                Minecraft.getInstance().setScreen(this);
                if (ok) {
                    conflicted = true;
                    updateBinding();
                }
            }
        }, Component.literal(effect), Component.literal("当前来源：" + edit.source() + "。确认后将同步到任务。")));
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.returnScreen);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.maxScroll > 0 && isInsideList(mouseX, mouseY)) {
            this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * ITEM_HEIGHT, 0.0, this.maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isInsideList(mouseX, mouseY)) {
            int relY = (int) (mouseY - this.listTop + this.scrollOffset);
            int idx = relY / ITEM_HEIGHT;
            if (idx >= 0 && idx < this.filteredDocuments.size()) {
                String clicked = this.filteredDocuments.get(idx);
                this.selectedDocId = clicked;
                if (this.bindButton != null) {
                    updateBinding();
                }
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                long now = System.currentTimeMillis();
                if (clicked.equals(this.lastClickedDoc) && (now - this.lastClickMs) < 350L) {
                    applyBinding();
                } else {
                    this.lastClickedDoc = clicked;
                    this.lastClickMs = now;
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean isInsideList(double mx, double my) {
        return mx >= this.listLeft && mx < this.listLeft + this.listWidth
                && my >= this.listTop && my < this.listTop + this.listHeight;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int panelW = Math.min(360, this.width - 28);
        int panelH = Math.min(280, this.height - 28);
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Dark FTB-harmonized panel surface
        graphics.fill(left, top, left + panelW, top + panelH, 0xF022252C);
        graphics.renderOutline(left, top, panelW, panelH, 0xFF4B5263);

        // Header title & Quest ID
        String title = "绑定 Markup 文档" + (this.questTitle.isEmpty() ? "" : " - " + this.questTitle);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(title, panelW - 148), left + 10, top + 8, 0xFFF2C97D, true);
        boolean justCopied = (System.currentTimeMillis() - this.copiedIdAtMs) < 1500L;
        String idLine = justCopied ? "已复制 Quest ID: " + this.questId : "ID: " + this.questId + " · " + edit.source();
        graphics.drawString(this.font, this.font.plainSubstrByWidth(error == null ? idLine : error, panelW - 148), left + 10, top + 19, error != null ? 0xFFFF9388 : justCopied ? 0xFF8BE28B : 0xFF9AA5B8, false);

        // Width label
        graphics.drawString(this.font, "宽:", left + panelW - 82, top + panelH - 48, 0xFFDCE2EC, false);

        // Document list box
        graphics.fill(this.listLeft, this.listTop, this.listLeft + this.listWidth, this.listTop + this.listHeight, 0xFF17191F);
        graphics.renderOutline(this.listLeft, this.listTop, this.listWidth, this.listHeight, 0xFF3A404D);

        int totalH = this.filteredDocuments.size() * ITEM_HEIGHT;
        this.maxScroll = Math.max(0, totalH - this.listHeight);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0.0, this.maxScroll);

        graphics.enableScissor(this.listLeft + 1, this.listTop + 1, this.listLeft + this.listWidth - 1, this.listTop + this.listHeight - 1);
        if (this.filteredDocuments.isEmpty()) {
            graphics.drawString(this.font, "未找到匹配文档（将 .md 放入 config/markup/documents/ 后按 F3+T）", this.listLeft + 6, this.listTop + 8, 0xFF8A94A6, false);
        } else {
            for (int i = 0; i < this.filteredDocuments.size(); i++) {
                String docId = this.filteredDocuments.get(i);
                int rowY = this.listTop + i * ITEM_HEIGHT - (int) Math.round(this.scrollOffset);
                if (rowY + ITEM_HEIGHT < this.listTop || rowY > this.listTop + this.listHeight) {
                    continue;
                }
                boolean selected = docId.equals(this.selectedDocId);
                boolean hovered = isInsideList(mouseX, mouseY) && mouseY >= rowY && mouseY < rowY + ITEM_HEIGHT;
                if (selected) {
                    graphics.fill(this.listLeft + 1, rowY, this.listLeft + this.listWidth - 1, rowY + ITEM_HEIGHT, 0xFF2F4766);
                } else if (hovered) {
                    graphics.fill(this.listLeft + 1, rowY, this.listLeft + this.listWidth - 1, rowY + ITEM_HEIGHT, 0xFF252A36);
                }
                int textColor = docId.startsWith("local:") ? 0xFFA5E087 : 0xFFE2E6EE;
                graphics.drawString(this.font, docId, this.listLeft + 8, rowY + 5, textColor, false);
            }
        }
        graphics.disableScissor();

        // Scrollbar
        if (this.maxScroll > 0) {
            int trackX = this.listLeft + this.listWidth - 4;
            int thumbH = Math.max(14, (int) ((double) this.listHeight / totalH * (this.listHeight - 4)));
            int thumbY = this.listTop + 2 + (int) ((this.scrollOffset / this.maxScroll) * (this.listHeight - 4 - thumbH));
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF8A96AD);
        }

        // Re-render widgets on top of our panel background
        for (var renderable : this.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }
}
