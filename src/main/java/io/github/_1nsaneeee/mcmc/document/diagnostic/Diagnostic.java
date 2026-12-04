package io.github._1nsaneeee.mcmc.document.diagnostic;

/**
 * Non-fatal diagnostic produced during parsing, tag resolution, or layout.
 * Diagnostics are visible to authors/debug mode and never crash the client.
 */
public record Diagnostic(Severity severity, String code, String message, SourceSpan span) {
    public enum Severity {
        INFO,
        WARNING,
        ERROR
    }

    public static Diagnostic warn(String code, String message, SourceSpan span) {
        return new Diagnostic(Severity.WARNING, code, message, span == null ? SourceSpan.UNKNOWN : span);
    }

    public static Diagnostic error(String code, String message, SourceSpan span) {
        return new Diagnostic(Severity.ERROR, code, message, span == null ? SourceSpan.UNKNOWN : span);
    }
}
