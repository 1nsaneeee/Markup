package io.github._1nsaneeee.mcmc.document.syntax;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CodeSyntaxHighlighterTest {
    @Test
    void highlightsSfmKeywordsCommentsAndNumbersLosslessly() {
        String line = "EVERY 20 TICKS DO INPUT minecraft:iron_ingot FROM a -- move iron";
        List<CodeSyntaxHighlighter.Token> tokens = CodeSyntaxHighlighter.tokenizeLine("sfm", line);
        assertEquals(line, concat(tokens));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("EVERY") && t.kind() == CodeSyntaxHighlighter.TokenKind.KEYWORD));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("20") && t.kind() == CodeSyntaxHighlighter.TokenKind.NUMBER));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("minecraft:iron_ingot") && t.kind() == CodeSyntaxHighlighter.TokenKind.STRING));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("-- move iron") && t.kind() == CodeSyntaxHighlighter.TokenKind.COMMENT));
    }

    @Test
    void highlightsSnbtKeysTypedNumbersAndStringsLosslessly() {
        String line = "{id:\"minecraft:furnace\", Count:1b, active:true}";
        List<CodeSyntaxHighlighter.Token> tokens = CodeSyntaxHighlighter.tokenizeLine("snbt", line);
        assertEquals(line, concat(tokens));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("id") && t.kind() == CodeSyntaxHighlighter.TokenKind.KEY));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("\"minecraft:furnace\"") && t.kind() == CodeSyntaxHighlighter.TokenKind.STRING));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("1b") && t.kind() == CodeSyntaxHighlighter.TokenKind.NUMBER));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("true") && t.kind() == CodeSyntaxHighlighter.TokenKind.BOOLEAN));
    }

    @Test
    void highlightsMcFunctionSelectorsAndCommandsLosslessly() {
        String line = "execute as @a run give @s minecraft:furnace 1";
        List<CodeSyntaxHighlighter.Token> tokens = CodeSyntaxHighlighter.tokenizeLine("mcfunction", line);
        assertEquals(line, concat(tokens));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("execute") && t.kind() == CodeSyntaxHighlighter.TokenKind.KEYWORD));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("@a") && t.kind() == CodeSyntaxHighlighter.TokenKind.SELECTOR));
        assertTrue(tokens.stream().anyMatch(t -> t.text().equals("minecraft:furnace") && t.kind() == CodeSyntaxHighlighter.TokenKind.STRING));
    }

    @Test
    void highlightsJsonJsJavaAndXmlLosslessly() {
        String jsonLine = "{\"reactor\": 24000, \"enabled\": false}";
        assertEquals(jsonLine, concat(CodeSyntaxHighlighter.tokenizeLine("json", jsonLine)));

        String jsLine = "ServerEvents.recipes(event => { const n = 8; }) // kubejs";
        assertEquals(jsLine, concat(CodeSyntaxHighlighter.tokenizeLine("kubejs", jsLine)));

        String javaLine = "public final int count = 16;";
        assertEquals(javaLine, concat(CodeSyntaxHighlighter.tokenizeLine("java", javaLine)));

        String xmlLine = "<Item id=\"minecraft:furnace\" count=\"8\" />";
        assertEquals(xmlLine, concat(CodeSyntaxHighlighter.tokenizeLine("markup", xmlLine)));
    }

    private static String concat(List<CodeSyntaxHighlighter.Token> tokens) {
        return tokens.stream().map(CodeSyntaxHighlighter.Token::text).collect(Collectors.joining());
    }
}
