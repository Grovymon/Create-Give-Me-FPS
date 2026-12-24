package dev.creategmf.optimization.occlusion;

import java.util.IdentityHashMap;
import java.util.Map;

/** Multi-producer inbox; only its owner drains it and applies visual operations. */
final class VisualInbox<W, T> {
    private W world;
    private Map<T, Boolean> dirty = new IdentityHashMap<>();

    synchronized boolean offer(W owner, T object, boolean rejectedCreation) {
        if (owner == null || owner != world) return false;
        dirty.merge(object, rejectedCreation, (previous, next) -> previous || next);
        return true;
    }

    synchronized void changeWorld(W next) {
        world = next;
        dirty.clear();
    }

    synchronized Map<T, Boolean> drain() {
        if (dirty.isEmpty()) return Map.of();
        Map<T, Boolean> batch = dirty;
        dirty = new IdentityHashMap<>();
        return batch;
    }

    synchronized int size() {
        return dirty.size();
    }
}
