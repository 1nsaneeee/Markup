package io.github._1nsaneeee.mcmc.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorCommandsTest {
    @Test
    void documentSuggestionsUseTheCurrentRegistryAndReturnFullIds() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(Commands.literal("markup")
                .then(AuthorCommands.open(id -> { }))
                .then(AuthorCommands.check()));
        var guide = McmcDocumentApi.registerDocument("testdocs:welcome_guide", "# Welcome");
        var unrelated = McmcDocumentApi.registerDocument("testdocs:other", "# Other");
        try {
            assertEquals(List.of("testdocs:welcome_guide"), suggestions(dispatcher, "markup check testdocs:wel"));
            assertEquals(List.of("testdocs:welcome_guide"), suggestions(dispatcher, "markup open welcome"));
            assertEquals(List.of("testdocs:other", "testdocs:welcome_guide"), suggestions(dispatcher, "markup open testdocs:"));
            guide.run();
            assertEquals(List.of(), suggestions(dispatcher, "markup open testdocs:wel"));
        } finally {
            guide.run();
            unrelated.run();
        }
    }

    @Test
    void listsMatchingDocumentsAndOpensTheSelectedId() throws CommandSyntaxException {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var opened = new ArrayList<String>();
        dispatcher.register(Commands.literal("markup")
                .then(AuthorCommands.open(opened::add))
                .then(AuthorCommands.list()));
        var source = new CommandSourceStack(CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null,
                PermissionSet.NO_PERMISSIONS, "test", Component.literal("test"), null, null);
        var guide = McmcDocumentApi.registerDocument("testdocs:welcome_guide", "# Welcome");
        var unrelated = McmcDocumentApi.registerDocument("testdocs:other", "# Other");
        try {
            assertTrue(dispatcher.execute("markup list", source) >= 2);
            assertEquals(2, dispatcher.execute("markup list testdocs:", source));
            assertEquals(1, dispatcher.execute("markup list welcome", source));
            assertEquals(0, dispatcher.execute("markup list testdocs:missing", source));
            dispatcher.execute("markup open testdocs:welcome_guide", source);
            assertEquals(List.of("testdocs:welcome_guide"), opened);
        } finally {
            guide.run();
            unrelated.run();
        }
    }

    private static List<String> suggestions(CommandDispatcher<CommandSourceStack> dispatcher, String command) {
        return dispatcher.getCompletionSuggestions(dispatcher.parse(command, (CommandSourceStack) null))
                .join().getList().stream().map(Suggestion::getText).toList();
    }
}
