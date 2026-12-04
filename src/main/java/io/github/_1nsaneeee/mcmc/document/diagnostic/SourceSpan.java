package io.github._1nsaneeee.mcmc.document.diagnostic;

/**
 * 1-based line and column range in source document.
 */
public record SourceSpan(int startLine, int startColumn, int endLine, int endColumn) {
    public static final SourceSpan UNKNOWN = new SourceSpan(0, 0, 0, 0);

    public static SourceSpan point(int line, int column) {
        return new SourceSpan(line, column, line, column);
    }

    @Override
    public String toString() {
        if (startLine <= 0) {
            return "unknown";
        }
        if (startLine == endLine && startColumn == endColumn) {
            return startLine + ":" + startColumn;
        }
        return startLine + ":" + startColumn + "-" + endLine + ":" + endColumn;
    }
}
