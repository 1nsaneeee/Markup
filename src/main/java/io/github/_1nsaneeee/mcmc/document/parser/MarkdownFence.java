package io.github._1nsaneeee.mcmc.document.parser;

/** Shared fence recognition for the block splitter and the controlled-tag parser. */
record MarkdownFence(char marker, int length) {
    static MarkdownFence open(String line) {
        int start = startOfMarker(line);
        if (start < 0) {
            return null;
        }
        char marker = line.charAt(start);
        int end = markerEnd(line, start, marker);
        if (end - start < 3 || marker == '`' && line.indexOf('`', end) >= 0) {
            return null;
        }
        return new MarkdownFence(marker, end - start);
    }

    boolean closes(String line) {
        int start = startOfMarker(line);
        if (start < 0) {
            return false;
        }
        int end = markerEnd(line, start, marker);
        return end - start >= length && line.substring(end).isBlank();
    }

    private static int startOfMarker(String line) {
        int index = 0;
        while (index < line.length() && line.charAt(index) == ' ') {
            if (++index > 3) {
                return -1;
            }
        }
        return index < line.length() && (line.charAt(index) == '`' || line.charAt(index) == '~') ? index : -1;
    }

    private static int markerEnd(String line, int index, char marker) {
        while (index < line.length() && line.charAt(index) == marker) {
            index++;
        }
        return index;
    }
}
