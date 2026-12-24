package dev.creategmf.diagnostics;

import dev.creategmf.config.GmfConfig;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Runtime evidence for hooks that cannot be inferred from a checked checkbox.
 * Flags become true only after the corresponding path was actually reached.
 */
public final class GmfRuntimeStatus {
    private static volatile boolean animationHookObserved;
    private static volatile boolean beltItemHookObserved;
    private static volatile boolean particleHookObserved;
    private static volatile boolean sampling;
    private static final Set<String> APPLIED = ConcurrentHashMap.newKeySet();
    private static long cleanups;
    private static long cleanupErrors;

    public enum Path {
        ANIMATION_FRAME, ANIMATION_TICK, OCCLUSION, BELT_SHADOW, CRUSHER;

        private final LongAdder calls = new LongAdder();
        private final LongAdder nanos = new LongAdder();
    }

    public enum Hook {
        OCCLUSION_CALLBACK, FLYWHEEL_CREATE, BELT_SHADOW, CRUSHER, AERONAUTICS;

        private volatile boolean observed;
    }

    public static void refreshSampling() {
        sampling = GmfConfig.SPEC.isLoaded() && GmfConfig.CLIENT.developerMode.get();
    }

    public static void mark(Hook hook) {
        if (!hook.observed) hook.observed = true;
    }

    public static void applied(String mixin) {
        APPLIED.add(mixin.substring(mixin.lastIndexOf('.') + 1));
    }

    public static long start() {
        return sampling ? System.nanoTime() : 0L;
    }

    public static void finish(Path path, long start) {
        if (start == 0L) return;
        path.nanos.add(System.nanoTime() - start);
        path.calls.increment();
    }

    public static void recordCleanup(int errors) {
        cleanups++;
        cleanupErrors += errors;
    }

    public static String report() {
        StringBuilder text = new StringBuilder("observed hooks:");
        for (Hook hook : Hook.values()) {
            text.append(' ').append(hook.name()).append('=').append(hook.observed);
        }
        text.append("; transformed mixins (not proof of execution): ")
                .append(APPLIED.stream().sorted().toList());
        text.append("; world cleanups=").append(cleanups).append(", errors=").append(cleanupErrors);
        text.append("; cumulative CPU timings in developer mode (calls/total ns):");
        for (Path path : Path.values()) {
            text.append(' ').append(path.name()).append('=').append(path.calls.sum()).append('/')
                    .append(path.nanos.sum());
        }
        return text.toString();
    }

    private GmfRuntimeStatus() {
    }

    public static void markAnimationHook() {
        if (!animationHookObserved) animationHookObserved = true;
    }

    public static void markBeltItemHook() {
        if (!beltItemHookObserved) beltItemHookObserved = true;
    }

    public static void markParticleHook() {
        if (!particleHookObserved) particleHookObserved = true;
    }

    public static boolean animationHookObserved() {
        return animationHookObserved;
    }

    public static boolean beltItemHookObserved() {
        return beltItemHookObserved;
    }

    public static boolean particleHookObserved() {
        return particleHookObserved;
    }
}
