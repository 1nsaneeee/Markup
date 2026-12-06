package io.github._1nsaneeee.mcmc.client;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github._1nsaneeee.mcmc.api.McmcTooltipApi;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.render.tooltip.ItemTooltipTakeoverHandler;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.screen.PreviewDocumentScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

final class AuthorCommands {
    private static final int MAX_CHAT_DIAGNOSTICS = 12;

    private AuthorCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> check() {
        return Commands.literal("check").then(Commands.argument("docId", StringArgumentType.greedyString()).executes(ctx -> {
            String id = StringArgumentType.getString(ctx, "docId");
            var document = McmcResourceManager.INSTANCE.loadDocument(id);
            if (document.isEmpty()) {
                ctx.getSource().sendFailure(Component.translatable("mcmc.author.missing", id));
                return 0;
            }
            report(ctx.getSource(), id, document.get());
            return Command.SINGLE_SUCCESS;
        }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> tooltip() {
        return Commands.literal("tooltip")
                .executes(ctx -> previewHeldItem(ctx.getSource()))
                .then(Commands.literal("draft").then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> draft(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));
    }

    private static int previewHeldItem(CommandSourceStack source) {
        ItemStack stack = heldItem(source);
        if (stack.isEmpty()) {
            return 0;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        McmcResourceManager resources = McmcResourceManager.INSTANCE;
        var entry = McmcTooltipApi.resolveBinding(
                stack,
                itemId,
                tag -> {
                    var id = net.minecraft.resources.ResourceLocation.tryParse(tag);
                    return id != null && stack.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, id));
                },
                resources.itemTooltipBindings()
        );
        if (entry.isEmpty()) {
            source.sendFailure(Component.translatable("mcmc.author.unbound", itemId));
            return 0;
        }
        var binding = entry.get();
        if (!binding.enabled()) {
            source.sendFailure(Component.translatable("mcmc.author.disabled", itemId, binding.source()));
            return 0;
        }
        var variables = ItemTooltipTakeoverHandler.itemVariables(itemId, stack);
        var result = resources.loadItemTooltip(ignored -> java.util.Optional.of(binding), () -> variables);
        if (result.isEmpty()) {
            source.sendFailure(Component.translatable("mcmc.author.missing", binding.documentId()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("mcmc.author.bound", itemId, binding.documentId(), binding.source()), false);
        report(source, binding.documentId(), result.get().document());
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> client.setScreen(new PreviewDocumentScreen(binding.documentId(), variables, binding.themeId())));
        return Command.SINGLE_SUCCESS;
    }

    private static ItemStack heldItem(CommandSourceStack source) {
        var player = Minecraft.getInstance().player;
        ItemStack stack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        if (stack.isEmpty()) {
            source.sendFailure(Component.translatable("mcmc.author.hold_item"));
        }
        return stack;
    }

    private static int draft(CommandSourceStack source, String name) {
        if (!name.matches("[a-z0-9_-]{1,64}")) {
            source.sendFailure(Component.translatable("mcmc.author.invalid_name"));
            return 0;
        }
        ItemStack stack = heldItem(source);
        if (stack.isEmpty()) {
            return 0;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        Path directory = FMLPaths.CONFIGDIR.get().resolve("mcmc").resolve("documents");
        Path file = directory.resolve(name + ".md");
        String markdown = "**" + id + "**\n\n<Item id=\"{{ item.id }}\" />\n";
        if (stack.getMaxDamage() > 0) {
            markdown += "\n<Stat labelKey=\"mcmc.author.durability\" showLabel=\"true\" value=\"{{ item.durability }}\" />"
                    + " / {{ item.maxDamage }}\n";
        }
        try {
            Files.createDirectories(directory);
            Files.writeString(file, markdown, StandardOpenOption.CREATE_NEW);
        } catch (FileAlreadyExistsException ex) {
            source.sendFailure(Component.translatable("mcmc.author.exists", file.toString()));
            return 0;
        } catch (IOException ex) {
            source.sendFailure(Component.translatable("mcmc.author.io_error", ex.getMessage()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("mcmc.author.drafted", file.toString()), false);
        source.sendSuccess(() -> Component.literal("\"" + id + "\": \"local:" + name + "\""), false);
        return Command.SINGLE_SUCCESS;
    }

    private static void report(CommandSourceStack source, String id, Document document) {
        var diagnostics = document.diagnostics();
        source.sendSuccess(() -> Component.translatable("mcmc.author.summary", id, diagnostics.size()), false);
        for (var diagnostic : diagnostics.stream().limit(MAX_CHAT_DIAGNOSTICS).toList()) {
            source.sendSuccess(() -> Component.literal("%s:%s [%s] %s".formatted(
                    id, diagnostic.span(), diagnostic.code(), diagnostic.message())), false);
        }
        if (diagnostics.size() > MAX_CHAT_DIAGNOSTICS) {
            source.sendSuccess(() -> Component.translatable("mcmc.author.more", diagnostics.size() - MAX_CHAT_DIAGNOSTICS), false);
        }
    }
}
