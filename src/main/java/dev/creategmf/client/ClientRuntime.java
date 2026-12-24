package dev.creategmf.client;

import dev.creategmf.benchmark.OptimizationBenchmarkSession;
import dev.creategmf.benchmark.PcBenchmarkSession;
import dev.creategmf.diagnostics.DiagnosticSession;
import dev.creategmf.diagnostics.DeveloperDiagnostics;
import dev.creategmf.CreateGmf;
import dev.creategmf.diagnostics.GmfRuntimeStatus;
import dev.creategmf.gui.GmfDiagnosticsScreen;
import dev.creategmf.gui.GmfSettingsScreen;
import dev.creategmf.gui.GmfOptimizationBenchmarkScreen;
import dev.creategmf.optimization.animations.DistantAnimationController;
import dev.creategmf.optimization.animations.RotationAnimationRegistry;
import dev.creategmf.optimization.animations.ScrollAnimationRegistry;
import dev.creategmf.optimization.occlusion.CreateOcclusionController;
import dev.creategmf.profiler.FrameTimeCollector;
import dev.creategmf.profiler.MemoryMetricsCollector;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

public final class ClientRuntime {
    private static int memorySampleTicks;
    private static volatile ClientLevel animationWorld;

    private ClientRuntime() {
    }

    public static void onRenderFrame(RenderFrameEvent.Pre event) {
        long start = GmfRuntimeStatus.start();
        try {
            DistantAnimationController.nextFrame();
        } finally {
            GmfRuntimeStatus.finish(GmfRuntimeStatus.Path.ANIMATION_FRAME, start);
        }
        long frameNanos = FrameTimeCollector.INSTANCE.recordFrame(System.nanoTime());
        PcBenchmarkSession.INSTANCE.onFrame(frameNanos);
        DiagnosticSession.INSTANCE.onFrame(frameNanos);
        DeveloperDiagnostics.INSTANCE.onFrame(frameNanos);
        OptimizationBenchmarkSession.INSTANCE.onFrame(frameNanos);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        GmfRuntimeStatus.refreshSampling();
        while (ClientKeyMappings.OPEN_MENU.consumeClick()) {
            if (DiagnosticSession.INSTANCE.isActive()) {
                DiagnosticSession.INSTANCE.cancel();
                minecraft.setScreen(new GmfDiagnosticsScreen(null));
            } else if (OptimizationBenchmarkSession.INSTANCE.isActive()) {
                OptimizationBenchmarkSession.INSTANCE.cancel();
                minecraft.setScreen(new GmfOptimizationBenchmarkScreen(null));
            } else {
                minecraft.setScreen(new GmfSettingsScreen(minecraft.screen));
            }
        }

        if (++memorySampleTicks >= 20) {
            memorySampleTicks = 0;
            MemoryMetricsCollector.INSTANCE.sample();
        }
        long start = GmfRuntimeStatus.start();
        try {
            DistantAnimationController.tick();
        } finally {
            GmfRuntimeStatus.finish(GmfRuntimeStatus.Path.ANIMATION_TICK, start);
        }
        start = GmfRuntimeStatus.start();
        try {
            CreateOcclusionController.onClientTick();
        } finally {
            GmfRuntimeStatus.finish(GmfRuntimeStatus.Path.OCCLUSION, start);
        }
        DeveloperDiagnostics.INSTANCE.onClientTick();
        PcBenchmarkSession.INSTANCE.tick();
        if (DiagnosticSession.INSTANCE.isActive() && minecraft.screen != null) {
            DiagnosticSession.INSTANCE.cancel();
        } else {
            DiagnosticSession.State before = DiagnosticSession.INSTANCE.state();
            DiagnosticSession.INSTANCE.tick();
            if (before != DiagnosticSession.State.COMPLETE
                    && DiagnosticSession.INSTANCE.state() == DiagnosticSession.State.COMPLETE
                    && minecraft.screen == null) {
                minecraft.setScreen(new GmfDiagnosticsScreen(null));
            }
        }
        if (OptimizationBenchmarkSession.INSTANCE.isActive() && minecraft.screen != null) {
            OptimizationBenchmarkSession.INSTANCE.cancel();
        } else {
            OptimizationBenchmarkSession.State before = OptimizationBenchmarkSession.INSTANCE.state();
            OptimizationBenchmarkSession.INSTANCE.tick();
            if (before != OptimizationBenchmarkSession.State.COMPLETE
                    && OptimizationBenchmarkSession.INSTANCE.state() == OptimizationBenchmarkSession.State.COMPLETE
                    && minecraft.screen == null) {
                minecraft.setScreen(new GmfOptimizationBenchmarkScreen(null));
            }
        }
    }

    public static void onWorldUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ClientLevel level)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isSameThread()) clearWorld(level);
        else minecraft.execute(() -> clearWorld(level));
    }

    public static void onWorldLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ClientLevel level)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isSameThread()) syncAnimationWorld(level);
        else minecraft.execute(() -> {
            if (minecraft.level == level) syncAnimationWorld(level);
        });
    }

    private static void clearWorld(ClientLevel level) {
        int errors = cleanup("occlusion", () -> CreateOcclusionController.onWorldUnload(level));
        if (animationWorld == level) {
            errors += syncAnimationWorld(null);
            errors += cleanup("developer scene", DeveloperDiagnostics.INSTANCE::onWorldUnload);
            if (OptimizationBenchmarkSession.INSTANCE.isActive()) {
                errors += cleanup("belt benchmark", OptimizationBenchmarkSession.INSTANCE::cancel);
            }
        }
        GmfRuntimeStatus.recordCleanup(errors);
    }

    public static ClientLevel animationWorld() {
        return animationWorld;
    }

    private static int syncAnimationWorld(ClientLevel next) {
        if (next == animationWorld) return 0;
        // Reject workers during the hand-off and never retain the old level.
        animationWorld = null;
        int errors = cleanup("rotation registry", RotationAnimationRegistry::clear);
        errors += cleanup("scroll registry", ScrollAnimationRegistry::clear);
        errors += cleanup("animation sampling", DistantAnimationController::clearWorld);
        animationWorld = next;
        return errors;
    }

    private static int cleanup(String component, Runnable operation) {
        try {
            operation.run();
            return 0;
        } catch (RuntimeException | LinkageError error) {
            CreateGmf.LOGGER.warn("[GMF] World cleanup failed: {}", component, error);
            return 1;
        }
    }
}
