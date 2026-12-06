package io.github._1nsaneeee.mcmc.interaction;

import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.theme.ThemeJsonLoader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemInteractionHandlerTest {
    private final List<ItemInteractionHandler> registeredHandlers = new ArrayList<>();
    private final List<String> calls = new ArrayList<>();

    @BeforeAll
    static void bootstrapMinecraft() {
        // Feature flag initialization expects a mod list even in plain JUnit.
        if (LoadingModList.get() == null) {
            LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        }
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @AfterEach
    void unregisterHandlers() {
        registeredHandlers.forEach(ItemInteractionHandler::unregister);
    }

    @Test
    void dispatchesInDescendingPriorityAndStopsAtFirstConsumer() {
        register("jei", 0, true);
        register("emi", 110, true);
        register("observer", 120, false);
        ItemStack stack = new ItemStack(Items.STICK);

        assertTrue(ItemInteractionHandler.dispatchKeyPressed(stack, 82, 0, 0));
        assertEquals(List.of("observer", "emi"), calls);

        calls.clear();
        assertTrue(ItemInteractionHandler.dispatchItemClicked(stack, 0, true));
        assertEquals(List.of("observer", "emi"), calls);
    }

    @Test
    void viewAcceptsReloadedThemeWithSameResourceId() {
        String id = "pack:theme";
        var first = ThemeJsonLoader.loadAll(Map.of(id, "{\"colors\":{\"text\":\"#123456\"}}")).get(id);
        var reloaded = ThemeJsonLoader.loadAll(Map.of(id, "{\"colors\":{\"text\":\"#654321\"}}")).get(id);
        var view = new DocumentView();
        view.setTheme(first);
        view.setTheme(reloaded);
        assertEquals(reloaded.textColor(), view.getTheme().textColor());
    }

    @Test
    void registersTheSameHandlerOnlyOnce() {
        ItemInteractionHandler handler = register("observer", 110, false);
        ItemInteractionHandler.register(handler);
        registeredHandlers.add(handler);
        ItemStack stack = new ItemStack(Items.STICK);

        assertFalse(ItemInteractionHandler.dispatchKeyPressed(stack, 82, 0, 0));
        assertEquals(List.of("observer"), calls);
    }

    @Test
    void unregisterRemovesHandlerAndRestoresFallback() {
        ItemInteractionHandler jei = register("jei", 0, true);
        ItemInteractionHandler emi = register("emi", 110, true);
        ItemInteractionHandler.unregister(emi);
        ItemStack stack = new ItemStack(Items.STICK);

        assertTrue(ItemInteractionHandler.dispatchKeyPressed(stack, 82, 0, 0));
        assertEquals(List.of("jei"), calls);

        calls.clear();
        ItemInteractionHandler.unregister(jei);
        assertFalse(ItemInteractionHandler.dispatchKeyPressed(stack, 82, 0, 0));
        assertTrue(calls.isEmpty());
    }

    private ItemInteractionHandler register(String name, int priority, boolean consumes) {
        ItemInteractionHandler handler = new ItemInteractionHandler() {
            @Override
            public int priority() {
                return priority;
            }

            @Override
            public boolean onKeyPressed(ItemStack stack, int keyCode, int scanCode, int modifiers) {
                calls.add(name);
                return consumes;
            }

            @Override
            public boolean onItemClicked(ItemStack stack, int button, boolean shiftDown) {
                calls.add(name);
                return consumes;
            }
        };
        ItemInteractionHandler.register(handler);
        registeredHandlers.add(handler);
        return handler;
    }
}
