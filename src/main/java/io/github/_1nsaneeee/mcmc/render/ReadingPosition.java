package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;

import java.util.List;

/** Keep the visible paragraph at its old screen coordinate, including after edits above it. */
public record ReadingPosition(List<Mark> marks, int index, double offset) {
    public record Mark(BlockNode block, int top) {}

    public static ReadingPosition at(List<Mark> marks, double offset) {
        int index = 0;
        while (index + 1 < marks.size() && marks.get(index + 1).top() <= offset) index++;
        return new ReadingPosition(List.copyOf(marks), index, offset);
    }

    public double restore(List<Mark> next) {
        if (offset <= 0 || marks.isEmpty() || next.isEmpty()) return offset;
        // Around a deleted/replaced block, prefer the nearest surviving neighbour.
        for (int distance = 0; distance <= 3; distance++) {
            for (int old : new int[]{index + distance, index - distance}) {
                if (old < 0 || old >= marks.size()) continue;
                int best = -1;
                int bestScore = Integer.MIN_VALUE;
                for (int i = 0; i < next.size(); i++) {
                    if (!marks.get(old).block().equals(next.get(i).block())) continue;
                    int score = -Math.abs(i - old);
                    if (old > 0 && i > 0 && marks.get(old - 1).block().equals(next.get(i - 1).block())) score += next.size();
                    if (old + 1 < marks.size() && i + 1 < next.size()
                            && marks.get(old + 1).block().equals(next.get(i + 1).block())) score += next.size();
                    if (score > bestScore) {
                        bestScore = score;
                        best = i;
                    }
                }
                if (best >= 0) return Math.max(0, offset + next.get(best).top() - marks.get(old).top());
            }
        }
        return offset;
    }
}
