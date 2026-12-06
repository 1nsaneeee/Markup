package io.github._1nsaneeee.mcmc.render;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Frame-scoped GLFW cursor manager so multiple DocumentView instances on one screen
 * (e.g. Patchouli left + right pages) can cooperatively request a pointing-hand cursor
 * without flickering or leaving stale cursors when a screen closes.
 */
public final class McmcCursor {
    private static long handCursorHandle = 0L;
    private static boolean handRequestedThisFrame = false;
    private static boolean currentlyHand = false;

    private McmcCursor() {
    }

    public static void requestHand() {
        handRequestedThisFrame = true;
    }

    public static void onScreenRenderPost() {
        applyState(handRequestedThisFrame);
        handRequestedThisFrame = false;
    }

    public static void reset() {
        handRequestedThisFrame = false;
        applyState(false);
    }

    private static void applyState(boolean wantHand) {
        if (wantHand == currentlyHand) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return;
        }
        long window = mc.getWindow().getWindow();
        if (window == 0L) {
            return;
        }
        if (wantHand) {
            if (handCursorHandle == 0L) {
                handCursorHandle = GLFW.glfwCreateStandardCursor(GLFW.GLFW_HAND_CURSOR);
            }
            if (handCursorHandle != 0L) {
                GLFW.glfwSetCursor(window, handCursorHandle);
                currentlyHand = true;
            }
        } else {
            GLFW.glfwSetCursor(window, 0L);
            currentlyHand = false;
        }
    }
}
