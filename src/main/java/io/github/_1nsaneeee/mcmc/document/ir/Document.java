package io.github._1nsaneeee.mcmc.document.ir;

import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;

import java.util.List;

/**
 * Compiled document intermediate representation ready for theme/layout/rendering.
 */
public record Document(
        String sourceHash,
        List<BlockNode> blocks,
        List<Diagnostic> diagnostics
) {
    public Document {
        blocks = List.copyOf(blocks);
        diagnostics = List.copyOf(diagnostics);
    }
}
