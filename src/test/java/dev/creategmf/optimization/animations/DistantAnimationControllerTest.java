package dev.creategmf.optimization.animations;

import dev.creategmf.config.DistantAnimationMode;
import dev.creategmf.optimization.animations.DistantAnimationController.AnimationPolicy;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DistantAnimationControllerTest {
    private static final Vec3 CAMERA = new Vec3(100, 64, 100);
    private static final Vec3 PLOT_BLOCK = new Vec3(20_000_004.5, 64.5, 20_000_000.5);

    @Test
    void translatedAndRotatedPlotUsesWorldDistanceAndResumesWhenItReturns() {
        assertEquals(AnimationPolicy.STATIC, policy(PLOT_BLOCK));
        assertEquals(AnimationPolicy.FULL, policy(project(100)));
        assertEquals(AnimationPolicy.REDUCED, policy(project(145)));
        assertEquals(AnimationPolicy.STATIC, policy(project(175)));
        assertEquals(AnimationPolicy.FULL, policy(project(100)));
    }

    @Test
    void distanceBoundariesDoNotChangeForOrdinaryWorldPositions() {
        assertEquals(AnimationPolicy.FULL, policy(CAMERA.add(32, 0, 0)));
        assertEquals(AnimationPolicy.REDUCED, policy(CAMERA.add(32.01, 0, 0)));
        assertEquals(AnimationPolicy.REDUCED, policy(CAMERA.add(64, 0, 0)));
        assertEquals(AnimationPolicy.STATIC, policy(CAMERA.add(64.01, 0, 0)));
        assertEquals(AnimationPolicy.STATIC, DistantAnimationController.distancePolicy(
                CAMERA, CAMERA.add(32.01, 0, 0), 32, DistantAnimationMode.STATIC));
    }

    private static AnimationPolicy policy(Vec3 position) {
        return DistantAnimationController.distancePolicy(CAMERA, position, 32, DistantAnimationMode.REDUCED);
    }

    private static Vec3 project(double worldX) {
        Vector3d transformed = new Vector3d(PLOT_BLOCK.x - 20_000_000, PLOT_BLOCK.y - 64,
                PLOT_BLOCK.z - 20_000_000).rotate(new Quaterniond().rotationY(Math.PI / 2))
                .add(worldX, 64, 100);
        return new Vec3(transformed.x, transformed.y, transformed.z);
    }
}
