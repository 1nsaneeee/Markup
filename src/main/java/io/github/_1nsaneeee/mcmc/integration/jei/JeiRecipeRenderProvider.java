package io.github._1nsaneeee.mcmc.integration.jei;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import io.github._1nsaneeee.mcmc.render.RecipeRenderProvider;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * High-priority JEI recipe rendering backend.
 * Resolves any vanilla or modded recipe by ResourceLocation via JEI's IRecipeManager and renders
 * its native IRecipeLayoutDrawable with full border bounds, synced game-tick animation, and exact scaling.
 */
public final class JeiRecipeRenderProvider implements RecipeRenderProvider {
    private static final int MAX_FBO_DIMENSION = 1024;

    private volatile IJeiRuntime runtime;
    private final Map<String, Optional<IRecipeLayoutDrawable<?>>> layoutCache = new ConcurrentHashMap<>();
    private final Map<String, Long> lastTickedGameTime = new ConcurrentHashMap<>();
    private TextureTarget offscreenTarget;

    public void setRuntime(IJeiRuntime runtime) {
        this.runtime = runtime;
        this.layoutCache.clear();
        this.lastTickedGameTime.clear();
        if (runtime == null) {
            releaseOffscreenTarget();
        }
    }

    public void clearCache() {
        this.layoutCache.clear();
        this.lastTickedGameTime.clear();
    }

    private void releaseOffscreenTarget() {
        TextureTarget target = this.offscreenTarget;
        this.offscreenTarget = null;
        if (target == null) {
            return;
        }
        if (RenderSystem.isOnRenderThread()) {
            target.destroyBuffers();
        } else {
            RenderSystem.recordRenderCall(target::destroyBuffers);
        }
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public Optional<RecipeRenderer.Size> measure(String recipeId, float scale) {
        Optional<IRecipeLayoutDrawable<?>> drawableOpt = resolveDrawable(recipeId);
        if (drawableOpt.isEmpty()) {
            return Optional.empty();
        }
        IRecipeLayoutDrawable<?> drawable = drawableOpt.get();
        drawable.setPosition(0, 0);
        Rect2i borderRect = drawable.getRectWithBorder();
        int w = Math.max(24, Math.round(borderRect.getWidth() * scale));
        int h = Math.max(16, Math.round(borderRect.getHeight() * scale));
        return Optional.of(new RecipeRenderer.Size(w, h));
    }

    @Override
    public boolean render(
            GuiGraphics graphics,
            Font font,
            DocumentTheme theme,
            String recipeId,
            int x,
            int y,
            float scale,
            List<RecipeRenderer.SlotHit> outSlotHits
    ) {
        Optional<IRecipeLayoutDrawable<?>> drawableOpt = resolveDrawable(recipeId);
        if (drawableOpt.isEmpty()) {
            return false;
        }

        IRecipeLayoutDrawable<?> drawable = drawableOpt.get();
        tickOncePerGameTick(recipeId, drawable);

        // Compute exact border inset so JEI's outer frame is never clipped on top/left
        drawable.setPosition(0, 0);
        Rect2i innerRect = drawable.getRect();
        Rect2i borderRect = drawable.getRectWithBorder();
        int insetX = Math.max(0, innerRect.getX() - borderRect.getX());
        int insetY = Math.max(0, innerRect.getY() - borderRect.getY());
        int logicalW = Math.max(1, borderRect.getWidth());
        int logicalH = Math.max(1, borderRect.getHeight());
        drawable.setPosition(insetX, insetY);

        boolean scaled = Math.abs(scale - 1.0f) >= 0.01f;
        if (!scaled || !renderScaledOffscreen(graphics, drawable, x, y, logicalW, logicalH, scale)) {
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            if (scaled) {
                graphics.pose().scale(scale, scale, 1.0f);
            }
            drawable.drawRecipe(graphics, -10000, -10000);
            graphics.pose().popPose();
        }

        // Export slot hit boxes aligned with inset + scale so tooltips & R/U/Bookmark match visually
        if (outSlotHits != null) {
            for (IRecipeSlotView slot : drawable.getRecipeSlotsView().getSlotViews()) {
                if (!(slot instanceof IRecipeSlotDrawable slotDrawable)) {
                    continue;
                }
                Optional<ItemStack> stackOpt = slot.getDisplayedIngredient(VanillaTypes.ITEM_STACK);
                if (stackOpt.isPresent() && !stackOpt.get().isEmpty()) {
                    Rect2i area = slotDrawable.getAreaIncludingBackground();
                    int sx = x + Math.round((insetX + area.getX()) * scale);
                    int sy = y + Math.round((insetY + area.getY()) * scale);
                    int sw = Math.max(1, Math.round(area.getWidth() * scale));
                    int sh = Math.max(1, Math.round(area.getHeight() * scale));
                    outSlotHits.add(new RecipeRenderer.SlotHit(sx, sy, sw, sh, stackOpt.get().copy()));
                }
            }
        }
        return true;
    }

    /**
     * Renders a JEI recipe at crisp 1:1 supersampled resolution into a reusable offscreen FBO,
     * then blits it into the main GuiGraphics with GL_LINEAR bilinear filtering so 1px pixel labels
     * and glyphs remain legible at low scales (e.g. scale="0.75" or "0.8").
     */
    private boolean renderScaledOffscreen(
            GuiGraphics graphics,
            IRecipeLayoutDrawable<?> drawable,
            int x,
            int y,
            int logicalW,
            int logicalH,
            float scale
    ) {
        Minecraft mc = Minecraft.getInstance();
        double guiScale = Math.max(1.0, mc.getWindow().getGuiScale());
        double supersample = Math.min(4.0, Math.max(2.0, guiScale));
        int fbW = Math.min(MAX_FBO_DIMENSION, Math.max(1, (int) Math.ceil(logicalW * supersample)));
        int fbH = Math.min(MAX_FBO_DIMENSION, Math.max(1, (int) Math.ceil(logicalH * supersample)));

        TextureTarget target;
        try {
            target = ensureOffscreenTarget(fbW, fbH);
        } catch (Throwable ignored) {
            return false;
        }

        // Flush pending main-screen draws before switching framebuffer state
        graphics.flush();

        int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] prevViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);
        boolean scissorWasEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int[] prevScissorBox = new int[4];
        if (scissorWasEnabled) {
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, prevScissorBox);
            RenderSystem.disableScissor();
        }

        RenderSystem.backupProjectionMatrix();
        Matrix4fStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushMatrix();
        try {
            target.setClearColor(0.0f, 0.0f, 0.0f, 0.0f);
            target.clear(Minecraft.ON_OSX);
            GlStateManager._viewport(0, 0, fbW, fbH);

            Matrix4f ortho = new Matrix4f().setOrtho(0.0f, logicalW, logicalH, 0.0f, 1000.0f, 21000.0f);
            RenderSystem.setProjectionMatrix(ortho, VertexSorting.ORTHOGRAPHIC_Z);
            mvStack.identity();
            mvStack.translate(0.0f, 0.0f, -11000.0f);
            RenderSystem.applyModelViewMatrix();

            GuiGraphics offscreenGraphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            drawable.drawRecipe(offscreenGraphics, -10000, -10000);
            offscreenGraphics.flush();
        } catch (Throwable ignored) {
            return false;
        } finally {
            mvStack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();

            if (prevDrawFbo == mc.getMainRenderTarget().frameBufferId) {
                mc.getMainRenderTarget().bindWrite(true);
            } else {
                GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevDrawFbo);
                GlStateManager._viewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
            }
            if (scissorWasEnabled) {
                RenderSystem.enableScissor(prevScissorBox[0], prevScissorBox[1], prevScissorBox[2], prevScissorBox[3]);
            }
        }

        // Blit the supersampled sub-region into main GuiGraphics with bilinear filtering
        target.setFilterMode(GL11.GL_LINEAR);
        float uMax = (float) fbW / (float) target.viewWidth;
        float vMax = (float) fbH / (float) target.viewHeight;
        float x0 = x;
        float y0 = y;
        float x1 = x + logicalW * scale;
        float y1 = y + logicalH * scale;
        Matrix4f pose = graphics.pose().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());

        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        // OpenGL FBO origin is bottom-left, so top-left screen vertex maps to (0, vMax)
        builder.addVertex(pose, x0, y1, 0.0f).setUv(0.0f, 0.0f);
        builder.addVertex(pose, x1, y1, 0.0f).setUv(uMax, 0.0f);
        builder.addVertex(pose, x1, y0, 0.0f).setUv(uMax, vMax);
        builder.addVertex(pose, x0, y0, 0.0f).setUv(0.0f, vMax);
        BufferUploader.drawWithShader(builder.buildOrThrow());
        return true;
    }

    private TextureTarget ensureOffscreenTarget(int requiredW, int requiredH) {
        TextureTarget target = this.offscreenTarget;
        if (target == null) {
            target = new TextureTarget(requiredW, requiredH, true, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_LINEAR);
            this.offscreenTarget = target;
            return target;
        }
        if (requiredW > target.viewWidth || requiredH > target.viewHeight) {
            int nextW = Math.min(MAX_FBO_DIMENSION, Math.max(requiredW, target.viewWidth));
            int nextH = Math.min(MAX_FBO_DIMENSION, Math.max(requiredH, target.viewHeight));
            target.resize(nextW, nextH, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_LINEAR);
        }
        return target;
    }

    private void tickOncePerGameTick(String recipeId, IRecipeLayoutDrawable<?> drawable) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        Long prev = this.lastTickedGameTime.put(recipeId, now);
        if (prev == null || prev != now) {
            drawable.tick();
        }
    }

    private Optional<IRecipeLayoutDrawable<?>> resolveDrawable(String recipeId) {
        IJeiRuntime rt = this.runtime;
        if (rt == null || recipeId == null || recipeId.isBlank()) {
            return Optional.empty();
        }
        return this.layoutCache.computeIfAbsent(recipeId.trim(), id -> findDrawableInJei(rt, id));
    }

    private static Optional<IRecipeLayoutDrawable<?>> findDrawableInJei(IJeiRuntime rt, String recipeId) {
        ResourceLocation targetId = ResourceLocation.tryParse(recipeId);
        if (targetId == null) {
            return Optional.empty();
        }

        IRecipeManager manager = rt.getRecipeManager();
        IFocusGroup emptyFocus = rt.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();

        List<IRecipeCategory<?>> categories = manager.createRecipeCategoryLookup().get().toList();
        for (IRecipeCategory<?> category : categories) {
            Optional<IRecipeLayoutDrawable<?>> found = findInCategory(manager, category, targetId, emptyFocus);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static <T> Optional<IRecipeLayoutDrawable<?>> findInCategory(
            IRecipeManager manager,
            IRecipeCategory<T> category,
            ResourceLocation targetId,
            IFocusGroup emptyFocus
    ) {
        return manager.createRecipeLookup(category.getRecipeType())
                .get()
                .filter(recipe -> matchesRecipeId(category, recipe, targetId))
                .findFirst()
                .flatMap(recipe -> manager.createRecipeLayoutDrawable(category, recipe, emptyFocus))
                .map(d -> d);
    }

    private static <T> boolean matchesRecipeId(IRecipeCategory<T> category, T recipe, ResourceLocation targetId) {
        if (recipe instanceof RecipeHolder<?> holder && targetId.equals(holder.id())) {
            return true;
        }
        ResourceLocation regName = category.getRegistryName(recipe);
        return targetId.equals(regName);
    }
}
