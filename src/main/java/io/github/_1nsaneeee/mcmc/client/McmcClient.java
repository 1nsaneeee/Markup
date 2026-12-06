package io.github._1nsaneeee.mcmc.client;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.integration.IntegrationBootstrap;
import io.github._1nsaneeee.mcmc.integration.guideme.GuideMeIntegration;
import io.github._1nsaneeee.mcmc.integration.patchouli.PatchouliIntegration;
import io.github._1nsaneeee.mcmc.render.McmcCursor;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import io.github._1nsaneeee.mcmc.render.tooltip.ItemTooltipTakeoverHandler;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.screen.PreviewDocumentScreen;
import io.github._1nsaneeee.mcmc.screen.ProbeDocumentScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client-only entrypoint.
 * Registers McmcResourceManager for F3+T reload and /mcmc preview/open commands.
 */
@Mod(value = McmcMod.MOD_ID, dist = Dist.CLIENT)
public final class McmcClient {
    public McmcClient(IEventBus modEventBus) {
        // GuideME static guides must be registered during mod construction, before the initial resource reload.
        if (IntegrationBootstrap.isGuideMeLoaded()) {
            GuideMeIntegration.registerClient();
        }
        modEventBus.addListener(this::onClientSetup);
        modEventBus.addListener(this::onRegisterReloadListeners);
        modEventBus.addListener(ItemTooltipTakeoverHandler::onRegisterTooltipFactories);
        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(this::onScreenRenderPost);
        NeoForge.EVENT_BUS.addListener(this::onScreenClosing);
        NeoForge.EVENT_BUS.addListener(ItemTooltipTakeoverHandler::onGatherTooltipComponents);
        NeoForge.EVENT_BUS.addListener(ItemTooltipTakeoverHandler::onGatherSkippedAttributes);
        NeoForge.EVENT_BUS.addListener(ItemTooltipTakeoverHandler::onAddAttributeTooltips);
        NeoForge.EVENT_BUS.addListener((RecipesUpdatedEvent event) -> ExternalContent.invalidate());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ExternalContent.invalidate());
    }

    private void onScreenRenderPost(ScreenEvent.Render.Post event) {
        McmcCursor.onScreenRenderPost();
    }

    private void onScreenClosing(ScreenEvent.Closing event) {
        McmcCursor.reset();
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        McmcDocumentApi.installClientOpener(new McmcDocumentApi.ClientOpener() {
            @Override
            public void openDocument(String documentId, String themeId, java.util.Map<String, io.github._1nsaneeee.mcmc.data.TypedValue> variables) {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> mc.setScreen(new PreviewDocumentScreen(documentId, variables, themeId)));
            }

            @Override
            public void openMarkdown(String title, String markdown, String themeId) {
                String id = "kjs:__inline_" + Integer.toHexString(markdown.hashCode());
                McmcDocumentApi.registerDocument(id, markdown);
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> mc.setScreen(new PreviewDocumentScreen(Component.literal(title), id, java.util.Map.of(), themeId)));
            }
        });
        if (IntegrationBootstrap.isPatchouliLoaded()) {
            event.enqueueWork(PatchouliIntegration::registerClient);
        }
    }

    private void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(McmcResourceManager.INSTANCE);
    }

    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("mcmc")
                        .then(AuthorCommands.check())
                        .then(AuthorCommands.tooltip())
                        .then(Commands.literal("preview").executes(ctx -> {
                            openPreview("local:demo");
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("open")
                                .then(Commands.argument("docId", StringArgumentType.greedyString()).executes(ctx -> {
                                    String docId = StringArgumentType.getString(ctx, "docId");
                                    openPreview(docId);
                                    return Command.SINGLE_SUCCESS;
                                })))
                        .then(Commands.literal("probe").executes(ctx -> {
                            Minecraft mc = Minecraft.getInstance();
                            mc.execute(() -> mc.setScreen(new ProbeDocumentScreen()));
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("patchouli").executes(ctx -> {
                            if (IntegrationBootstrap.isPatchouliLoaded()) {
                                Minecraft.getInstance().execute(PatchouliIntegration::openDemoBook);
                            } else {
                                ctx.getSource().sendFailure(Component.literal("Patchouli is not installed."));
                            }
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("guideme").executes(ctx -> {
                            if (IntegrationBootstrap.isGuideMeLoaded()) {
                                Minecraft.getInstance().execute(GuideMeIntegration::openDemoGuide);
                            } else {
                                ctx.getSource().sendFailure(Component.literal("GuideME is not installed."));
                            }
                            return Command.SINGLE_SUCCESS;
                        }))
                        .executes(ctx -> {
                            openPreview("local:demo");
                            return Command.SINGLE_SUCCESS;
                        })
        );
    }

    private static void openPreview(String docId) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(new PreviewDocumentScreen(docId)));
    }
}
