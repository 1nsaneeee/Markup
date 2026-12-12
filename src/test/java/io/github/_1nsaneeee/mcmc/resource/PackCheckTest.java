package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.render.ClientRecipeProbe;
import net.minecraft.world.item.crafting.RecipeMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PackCheckTest {
    @Test
    void onlyReportsMissingRecipesWithACompleteIndex() {
        var remove = McmcDocumentApi.registerDocument("qa:recipes", "<Recipe id=\"qa:missing\" />");
        try {
            var resources = McmcResourceManager.INSTANCE;
            assertTrue(resources.checkAll().issues().stream().anyMatch(i -> i.code().equals("UNVERIFIED_RECIPE")));
            ClientRecipeProbe.updateIntegratedRecipes(RecipeMap.EMPTY);
            var local = resources.checkAll();
            assertTrue(local.issues().stream().anyMatch(i -> i.code().equals("UNKNOWN_RECIPE")), local.toString());
            ClientRecipeProbe.clearIntegratedRecipes();
            assertTrue(resources.checkAll().issues().stream().anyMatch(i -> i.code().equals("UNVERIFIED_RECIPE")));
        } finally {
            ClientRecipeProbe.clearIntegratedRecipes();
            remove.run();
        }
    }

    @Test
    void resolvesForwardReferencesWithoutInvokingScriptsAndRechecksAfterEdits() {
        List<Runnable> cleanup = new ArrayList<>();
        try {
            cleanup.add(McmcDocumentApi.registerDocument("qa:a", """
                    [works](qa:b#ok)
                    [missing](qa:b#gone)
                    <Link to="custom:hello">custom</Link>

                    <Box link="qa:missing">x</Box>
                    <Include src="card" />
                    """));
            cleanup.add(McmcDocumentApi.registerDocument("qa:b", "# OK"));
            cleanup.add(McmcDocumentApi.registerTemplate("qa:card", "<Template><Span colro=\"a\">x</Span></Template>"));
            cleanup.add(McmcDocumentApi.registerLinkHandler("custom:hello", ignored -> fail("A check invoked a script")));
            cleanup.add(McmcDocumentApi.bindGuideMePage("guide:start", "qa:missing", "qa:theme"));
            cleanup.add(McmcDocumentApi.bindPatchouliPage("book:a#0", "qa:b", "markup:vanilla", false));
            var report = McmcResourceManager.INSTANCE.checkAll();
            assertEquals(2, report.documents());
            assertEquals(2, report.bindings());
            assertEquals(3, report.count(Diagnostic.Severity.ERROR), report.toString());
            assertEquals(1, report.issues().stream().filter(i -> i.code().equals("MISSING_ANCHOR")
                    && i.location().startsWith("qa:a:2:")).count());
            assertTrue(report.issues().stream().anyMatch(i -> i.code().equals("UNKNOWN_ATTRIBUTE")
                    && i.location().startsWith("template qa:card")));
            assertTrue(report.issues().stream().anyMatch(i -> i.code().equals("UNKNOWN_THEME")));
            cleanup.add(McmcDocumentApi.registerDocument("qa:b", "# OK\n\n## Gone"));
            cleanup.add(McmcDocumentApi.registerDocument("qa:missing", "fixed"));
            assertEquals(0, McmcResourceManager.INSTANCE.checkAll().count(Diagnostic.Severity.ERROR));
        } finally {
            cleanup.forEach(Runnable::run);
        }
    }

    @Test
    void distinguishesRequiredTemplatesFromRecoveredFallbacks() {
        var remove = McmcDocumentApi.registerDocument("qa:missing", """
                <Include src="required" />
                <Include src="optional"><Fallback>OK</Fallback></Include>
                """);
        try {
            var report = McmcResourceManager.INSTANCE.checkAll();
            assertEquals(1, report.count(Diagnostic.Severity.ERROR), report.toString());
            assertEquals(1, report.count(Diagnostic.Severity.WARNING));
            assertEquals("MISSING_TEMPLATE", report.issues().getFirst().code());
        } finally {
            remove.run();
        }
    }

    @Test
    void leavesItemDependentValuesForInGameVerification() {
        var remove = McmcDocumentApi.registerDocument("qa:item", "<Item id=\"{{ item.id }}\" />");
        try {
            var report = McmcResourceManager.INSTANCE.checkAll();
            assertEquals(0, report.count(Diagnostic.Severity.ERROR), report.toString());
            assertTrue(report.count(Diagnostic.Severity.INFO) > 0);
        } finally {
            remove.run();
        }
    }

    @Test
    void checksEvenUnreferencedTemplateRootsAndCycles() {
        var check = new PackCheck(McmcResourceManager.INSTANCE);
        check.template("qa:a", "<Template><Include src=\"b\" /></Template>");
        check.template("qa:b", "<Template><Include src=\"a\" /></Template>");
        check.template("qa:c", "not a template");
        var report = check.finish();
        assertEquals(3, report.templates());
        assertEquals(2, report.count(Diagnostic.Severity.ERROR));
    }
}
