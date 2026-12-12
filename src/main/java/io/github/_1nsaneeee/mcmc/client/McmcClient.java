package io.github._1nsaneeee.mcmc.client;

import com.mojang.brigadier.Command;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.integration.IntegrationBootstrap;
import io.github._1nsaneeee.mcmc.integration.guideme.GuideMeIntegration;
import io.github._1nsaneeee.mcmc.integration.patchouli.PatchouliIntegration;
import io.github._1nsaneeee.mcmc.render.ClientRecipeProbe;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.render.tooltip.ItemTooltipTakeoverHandler;
import io.github._1nsaneeee.mcmc.resource.HostPreviews;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.screen.DocumentBrowserScreen;
import io.github._1nsaneeee.mcmc.screen.PreviewDocumentScreen;
import io.github._1nsaneeee.mcmc.screen.ProbeDocumentScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Client-only entrypoint.
 * Registers McmcResourceManager for F3+T reload and /markup preview/open commands.
 */
@Mod(value = McmcMod.MOD_ID, dist = Dist.CLIENT)
public final class McmcClient {
    public McmcClient(IEventBus modEventBus) {
        // GuideME static guides must be registered during mod construction, before the initial resource reload.
        if (IntegrationBootstrap.isGuideMeLoaded()) {
            GuideMeIntegration.registerClient();
        }
        modEventBus.addListener(this::onClientSetup);
        modEventBus.addListener(LocalFontPack::register);
        modEventBus.addListener(this::onRegisterReloadListeners);
        modEventBus.addListener(ItemTooltipTakeoverHandler::onRegisterTooltipFactories);
        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(ItemTooltipTakeoverHandler::onGatherTooltipComponents);
        NeoForge.EVENT_BUS.addListener(ItemTooltipTakeoverHandler::onGatherSkippedAttributes);
        NeoForge.EVENT_BUS.addListener(ItemTooltipTakeoverHandler::onAddAttributeTooltips);
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) ->
                ClientRecipeProbe.updateIntegratedRecipes(event.getPlayerList().getServer().getRecipeManager().recipeMap()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> ClientRecipeProbe.clearIntegratedRecipes());
        NeoForge.EVENT_BUS.addListener((RecipesReceivedEvent event) -> {
            ClientRecipeProbe.updateRecipes(event.getRecipeMap());
            RecipeRenderer.clearItemCache();
            ExternalContent.invalidate();
        });
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggingIn);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> HostPreviews.tick());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Closing event) -> HostPreviews.reset());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            HostPreviews.reset();
            ClientRecipeProbe.clearRecipes();
            RecipeRenderer.clearItemCache();
            ExternalContent.invalidate();
        });
    }

    private void onPlayerLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!McmcClientConfig.active().showQuickstartHint()) {
            return;
        }
        var player = event.getPlayer();
        if (player == null) {
            return;
        }
        MutableComponent quickstartBtn = Component.literal("[/markup quickstart]")
                .withStyle(style -> style
                        .withColor(ChatFormatting.GOLD)
                        .withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand("/markup quickstart"))
                        .withHoverEvent(new HoverEvent.ShowText(Component.translatable("markup.welcome.quickstart_hover"))));
        MutableComponent kubegroovyBtn = Component.literal("[/markup kubegroovy]")
                .withStyle(style -> style
                        .withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent.RunCommand("/markup kubegroovy"))
                        .withHoverEvent(new HoverEvent.ShowText(Component.translatable("markup.welcome.kubejs_hover"))));
        MutableComponent msg = Component.translatable("markup.welcome.hint", quickstartBtn, kubegroovyBtn);
        Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.sendSystemMessage(msg);
            }
        });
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

    private void onRegisterReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(McmcMod.MOD_ID, "resources"), McmcResourceManager.INSTANCE);
    }

    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal(McmcMod.MOD_ID)
                        .then(AuthorCommands.check())
                        .then(AuthorCommands.checkAll())
                        .then(AuthorCommands.list())
                        .then(Commands.literal("browse").executes(ctx -> {
                            Minecraft mc = Minecraft.getInstance();
                            mc.execute(() -> mc.setScreen(new DocumentBrowserScreen()));
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(AuthorCommands.tooltip())
                        .then(Commands.literal("quickstart").executes(ctx -> {
                            openPreview("markup:quickstart");
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("kubejs").executes(ctx -> {
                            openPreview("markup:kubejs");
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("kubegroovy").executes(ctx -> {
                            openPreview("markup:kubegroovy");
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("preview").executes(ctx -> {
                            openPreview("local:demo");
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(AuthorCommands.open(McmcClient::openPreview))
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
                            String fallback = McmcResourceManager.INSTANCE.loadDocument("local:demo").isPresent()
                                    ? "local:demo"
                                    : "markup:quickstart";
                            openPreview(fallback);
                            return Command.SINGLE_SUCCESS;
                        })
        );
    }

    private static void openPreview(String docId) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(new PreviewDocumentScreen(docId)));
    }
}
