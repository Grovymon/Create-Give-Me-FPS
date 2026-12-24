package dev.creategmf.optimization.animations;

import dev.creategmf.config.DistantAnimationMode;
import dev.creategmf.config.GmfConfig;
import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.diagnostics.GmfRuntimeStatus;
import dev.creategmf.integration.SableAnimationPositions;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;

public final class DistantAnimationController {
    public enum AnimationPolicy {
        FULL,
        REDUCED,
        STATIC
    }

    private static volatile long frameIndex;
    private static volatile long tickIndex;
    /**
     * Rebuild nearby Create visuals after crossing an animation-distance
     * boundary.  64 blocks was too coarse: a player could leave a 32-block
     * radius and return without ever asking Flywheel to refresh a visual that
     * had been deliberately made static.  Eight blocks keeps the scan bounded
     * while making the return to a factory reliably resume its animations.
     */
    private static final double VISUAL_REFRESH_MOVEMENT_SQUARED = 8.0 * 8.0;
    private static Vec3 lastRefreshPosition;

    private DistantAnimationController() {
    }

    public static void nextFrame() {
        frameIndex++;
        if (!enabled() || GmfConfig.CLIENT.distantAnimationMode.get() != DistantAnimationMode.REDUCED
                || GmfConfig.CLIENT.distantAnimationDistance.get() <= 0) {
            airshipSampleFrame = false;
            airshipFrameBucket = Long.MIN_VALUE;
            return;
        }
        long bucket = currentAnimationBucket();
        airshipSampleFrame = bucket != airshipFrameBucket;
        airshipFrameBucket = bucket;
        if (airshipSampleFrame) {
            RotationAnimationRegistry.onFrame(bucket);
            ScrollAnimationRegistry.onFrame(bucket);
        }
    }

    public static boolean shouldUpdate(Object visual, Camera camera) {
        GmfRuntimeStatus.markAnimationHook();
        String className = visual.getClass().getName();
        if (!GmfConfig.CLIENT.enabled.get() || !(visual instanceof BlockEntityVisualAccess access)) {
            return true;
        }
        if (AirshipAnimationScope.contains(access.createGmf$getBlockEntity())) {
            GmfRuntimeStatus.mark(GmfRuntimeStatus.Hook.AERONAUTICS);
            BlockPos pos = access.createGmf$getWorldPosition();
            if (className.contains(".propeller.small.")) {
                return true; // Its angle hook must deliver the static pose on transitions.
            }
            return switch (animationPolicy(pos, MechanismAnimationGroup.AERONAUTICS, camera)) {
                case FULL -> true;
                case STATIC -> false;
                case REDUCED -> airshipSampleFrame;
            };
        }
        if (!className.startsWith("com.simibubi.create.")) return true;
        MechanismAnimationGroup group = MechanismAnimationGroup.fromClassName(className);
        if (!animationsEnabled(group)) {
            return updateScrollableVisual(visual, false);
        }
        BlockPos pos = access.createGmf$getWorldPosition();
        double limit = GmfConfig.CLIENT.distantAnimationDistance.get();
        if (limit <= 0) {
            return updateScrollableVisual(visual, false);
        }
        double distanceSquared = blockDistanceSquared(pos, camera);
        if (distanceSquared <= limit * limit) {
            return updateScrollableVisual(visual, true);
        }
        DistantAnimationMode mode = GmfConfig.CLIENT.distantAnimationMode.get();
        boolean shouldUpdate = switch (mode) {
            case FULL -> true;
            case REDUCED -> distanceSquared <= limit * limit * 4
                    && Math.floorMod(frameIndex + pos.asLong(), 6) == 0;
            case STATIC -> false;
        };
        return updateScrollableVisual(visual, shouldUpdate);
    }

    public static boolean shouldTick(Object visual) {
        if (!GmfConfig.CLIENT.enabled.get() || !(visual instanceof BlockEntityVisualAccess access)
                || !visual.getClass().getName().startsWith("com.simibubi.create.")) {
            return true;
        }
        MechanismAnimationGroup group = MechanismAnimationGroup.fromClassName(visual.getClass().getName());
        if (!animationsEnabled(group)) {
            return false;
        }
        double limit = GmfConfig.CLIENT.distantAnimationDistance.get();
        if (limit <= 0) {
            return false;
        }
        // This is a client visual update divider only.  Create's kinetic
        // network, stress calculation and machine processing stay untouched.
        if (Math.floorMod(tickIndex + access.createGmf$getWorldPosition().asLong(),
                GmfConfig.CLIENT.animationUpdateTickDivisor.get()) != 0) {
            return false;
        }
        DistantAnimationMode mode = GmfConfig.CLIENT.distantAnimationMode.get();
        if (mode == DistantAnimationMode.FULL) {
            return true;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return true;
        }
        BlockPos pos = access.createGmf$getWorldPosition();
        double distanceSquared = blockDistanceSquared(pos, minecraft.gameRenderer.getMainCamera());
        if (distanceSquared <= limit * limit) {
            return true;
        }
        return mode == DistantAnimationMode.REDUCED
                && distanceSquared <= limit * limit * 4
                && Math.floorMod(tickIndex + pos.asLong(), 3) == 0;
    }

    public static boolean shouldBeStatic(BlockPos pos, String ownerClassName) {
        return animationPolicy(pos, ownerClassName, Minecraft.getInstance().gameRenderer.getMainCamera())
                == AnimationPolicy.STATIC;
    }

    public static AnimationPolicy animationPolicy(BlockPos pos, String ownerClassName, Camera camera) {
        return animationPolicy(pos, MechanismAnimationGroup.fromClassName(ownerClassName), camera);
    }

    public static AnimationPolicy animationPolicy(BlockPos pos, MechanismAnimationGroup group, Camera camera) {
        return animationPolicy(pos == null ? null : Vec3.atCenterOf(pos), group, camera, true);
    }

    public static AnimationPolicy animationPolicy(Vec3 position, MechanismAnimationGroup group, Camera camera) {
        return animationPolicy(position, group, camera, false);
    }

    private static AnimationPolicy animationPolicy(Vec3 position, MechanismAnimationGroup group, Camera camera,
            boolean blockPosition) {
        if (!GmfConfig.CLIENT.enabled.get()) {
            return AnimationPolicy.FULL;
        }
        if (!animationsEnabled(group) || GmfConfig.CLIENT.distantAnimationDistance.get() <= 0) {
            return AnimationPolicy.STATIC;
        }
        DistantAnimationMode mode = GmfConfig.CLIENT.distantAnimationMode.get();
        if (mode == DistantAnimationMode.FULL) {
            return AnimationPolicy.FULL;
        }
        if (position == null || camera == null) {
            return mode == DistantAnimationMode.REDUCED ? AnimationPolicy.REDUCED : AnimationPolicy.STATIC;
        }
        double limit = GmfConfig.CLIENT.distantAnimationDistance.get();
        Vec3 worldPosition = blockPosition
                ? SableAnimationPositions.toWorld(Minecraft.getInstance().level, position) : position;
        return distancePolicy(camera.getPosition(), worldPosition, limit, mode);
    }

    static AnimationPolicy distancePolicy(Vec3 camera, Vec3 worldPosition, double limit, DistantAnimationMode mode) {
        return AnimationPolicyRules.evaluate(true, true, limit, true, camera.distanceToSqr(worldPosition), mode);
    }

    private static double blockDistanceSquared(BlockPos position, Camera camera) {
        return camera.getPosition().distanceToSqr(
                SableAnimationPositions.toWorld(Minecraft.getInstance().level, Vec3.atCenterOf(position)));
    }

    public static long currentAnimationBucket() {
        long intervalNanos = 1_000_000_000L / Math.max(1, GmfConfig.CLIENT.reducedAnimationFps.get());
        return Math.floorDiv(System.nanoTime(), intervalNanos);
    }

    private static long airshipFrameBucket = Long.MIN_VALUE;
    private static volatile boolean airshipSampleFrame;

    public static boolean shouldUpdateReducedTick(int visualId) {
        int interval = Math.max(1, (int) Math.ceil(20.0 / Math.max(1, GmfConfig.CLIENT.reducedAnimationFps.get())));
        return Math.floorMod(tickIndex + visualId, interval) == 0;
    }

    public static void tick() {
        tickIndex++;
        RotationAnimationRegistry.onClientTick();
        ScrollAnimationRegistry.onClientTick();
        Minecraft minecraft = Minecraft.getInstance();
        if (!enabled() || minecraft.player == null
                || GmfConfig.CLIENT.distantAnimationMode.get() == DistantAnimationMode.FULL) {
            lastRefreshPosition = null;
            return;
        }
        Vec3 current = minecraft.player.position();
        if (lastRefreshPosition == null) {
            lastRefreshPosition = current;
            refreshAnimationBoundary();
        } else if (current.distanceToSqr(lastRefreshPosition) >= VISUAL_REFRESH_MOVEMENT_SQUARED) {
            lastRefreshPosition = current;
            refreshAnimationBoundary();
        }
    }

    public static boolean enabled() {
        return GmfConfig.SPEC.isLoaded() && GmfConfig.CLIENT.enabled.get();
    }

    public static void clearWorld() {
        lastRefreshPosition = null;
        airshipFrameBucket = Long.MIN_VALUE;
        airshipSampleFrame = false;
    }

    public static void refreshLoadedKinetics() {
        Minecraft minecraft = Minecraft.getInstance();
        int radius = Math.max(2, minecraft.options.getEffectiveRenderDistance());
        refreshCreateVisuals(minecraft, radius);
    }

    private static void refreshAnimationBoundary() {
        Minecraft minecraft = Minecraft.getInstance();
        int configuredRadius = (int) Math.ceil(GmfConfig.CLIENT.distantAnimationDistance.get() / 16.0) + 2;
        int radius = Math.min(Math.max(2, minecraft.options.getEffectiveRenderDistance()), configuredRadius);
        refreshCreateVisuals(minecraft, radius);
    }

    private static void refreshCreateVisuals(Minecraft minecraft, int radius) {
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            return;
        }
        int centerX = minecraft.player.chunkPosition().x;
        int centerZ = minecraft.player.chunkPosition().z;
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                if (!level.hasChunk(x, z)) {
                    continue;
                }
                for (BlockEntity blockEntity : level.getChunk(x, z).getBlockEntities().values()) {
                    if (blockEntity.getClass().getName().startsWith("com.simibubi.create.")) {
                        VisualizationHelper.queueUpdate(blockEntity);
                    }
                }
            }
        }
    }

    public static boolean animationsEnabled(MechanismAnimationGroup group) {
        return GmfConfig.CLIENT.mechanismAnimations.get(group).get();
    }

    public static float sampledRenderTime(float original, BlockPos position, MechanismAnimationGroup group) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = minecraft.gameRenderer == null ? null : minecraft.gameRenderer.getMainCamera();
        AnimationPolicy policy = animationPolicy(position, group, camera);
        if (policy == AnimationPolicy.FULL) {
            return original;
        }
        if (policy == AnimationPolicy.STATIC) {
            return 0;
        }
        float stepTicks = 20f / Math.max(1, GmfConfig.CLIENT.reducedAnimationFps.get());
        return (float) Math.floor(original / stepTicks) * stepTicks;
    }

    public static boolean animationsGloballyDisabled() {
        // Sprite tickers can run while resources are loading, before the
        // NeoForge config has been attached.  Treat that short period as normal
        // rendering instead of reading an unavailable ConfigValue.
        return GmfConfig.SPEC.isLoaded()
                && GmfConfig.CLIENT.enabled.get()
                && GmfConfig.CLIENT.distantAnimationDistance.get() <= 0;
    }

    public static boolean shouldSuppressUnpositioned(MechanismAnimationGroup group) {
        return GmfConfig.CLIENT.enabled.get()
                && (GmfConfig.CLIENT.distantAnimationDistance.get() <= 0 || !animationsEnabled(group));
    }

    public static boolean shouldFreezeSharedFluidTextures() {
        return animationsGloballyDisabled();
    }

    public static boolean shouldFreezeUnclassifiedScrolling(double x, double y, double z) {
        Minecraft minecraft = Minecraft.getInstance();
        return AnimationPolicyRules.freezeUnclassifiedScroll(GmfConfig.CLIENT.enabled.get(),
                GmfConfig.CLIENT.distantAnimationDistance.get(), allMechanismAnimationsDisabled(),
                GmfConfig.CLIENT.distantAnimationMode.get(), minecraft.level != null,
                minecraft.level == null ? Double.NaN
                        : minecraft.gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z));
    }

    private static boolean allMechanismAnimationsDisabled() {
        return GmfConfig.CLIENT.mechanismAnimations.values().stream().noneMatch(value -> value.get());
    }

    private static boolean updateScrollableVisual(Object visual, boolean shouldUpdate) {
        if (visual instanceof ScrollableVisualAccess access) {
            access.createGmf$setAnimationSuppressed(!shouldUpdate);
        }
        return shouldUpdate;
    }
}
