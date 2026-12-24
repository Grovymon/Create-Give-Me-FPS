package dev.creategmf.optimization.belts;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;

import dev.creategmf.config.GmfConfig;
import dev.creategmf.diagnostics.GmfRuntimeStatus;
import dev.creategmf.integration.SableAnimationPositions;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

public final class BeltShadowOptimizer {
    private static long attempted;
    private static long rendered;
    private static long skipped;
    private static volatile Boolean forcedEnabled;

    private BeltShadowOptimizer() {
    }

    public static boolean shouldRender(BeltBlockEntity belt) {
        GmfRuntimeStatus.mark(GmfRuntimeStatus.Hook.BELT_SHADOW);
        attempted++;
        Boolean forced = forcedEnabled;
        boolean enabled = GmfConfig.SPEC.isLoaded() && GmfConfig.CLIENT.enabled.get()
                && (forced != null ? forced : GmfConfig.CLIENT.beltItemShadowOptimization.get());
        if (!enabled) {
            rendered++;
            return true;
        }

        var player = Minecraft.getInstance().player;
        if (player == null || !(belt.getLevel() instanceof ClientLevel level) || player.level() != level) {
            rendered++;
            return true;
        }
        double distance = GmfConfig.CLIENT.beltItemShadowDistance.get();
        long start = GmfRuntimeStatus.start();
        boolean shouldRender;
        try {
            Vec3 center = SableAnimationPositions.toWorld(level, Vec3.atCenterOf(belt.getBlockPos()));
            Vec3 playerPosition = SableAnimationPositions.toWorld(level, player.position());
            shouldRender = playerPosition.distanceToSqr(center) <= distance * distance;
        } finally {
            GmfRuntimeStatus.finish(GmfRuntimeStatus.Path.BELT_SHADOW, start);
        }
        if (shouldRender) {
            rendered++;
        } else {
            skipped++;
        }
        return shouldRender;
    }

    public static BeltShadowCounters counters() {
        return new BeltShadowCounters(attempted, rendered, skipped);
    }

    public static void forceEnabled(Boolean enabled) {
        forcedEnabled = enabled;
    }
}
