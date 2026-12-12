package io.github._1nsaneeee.mcmc.render;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/** Host-owned destinations; replacing content or changing theme never pushes a visit. */
public final class DocumentNavigation<P> {
    private record Visit<P>(String id, P position) {}
    private final Deque<Visit<P>> history = new ArrayDeque<>();
    private String current;

    public DocumentNavigation(String start) {
        current = start; // null identifies the inline FTB body
    }

    public String current() {
        return current;
    }

    public void open(String target, P position) {
        if (Objects.equals(current, target)) return;
        remember(position);
        current = target;
    }

    public void remember(P position) {
        if (history.size() == 16) history.removeFirst();
        history.addLast(new Visit<>(current, position));
    }

    public boolean canGoBack() {
        return !history.isEmpty();
    }

    public P back() {
        var visit = history.removeLast();
        current = visit.id();
        return visit.position();
    }
}
