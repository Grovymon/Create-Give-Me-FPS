package dev.creategmf.optimization.animations;

import java.util.Map;
import java.util.WeakHashMap;

import com.simibubi.create.content.processing.burner.ScrollInstance;

import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.client.ClientRuntime;
import dev.creategmf.optimization.animations.DistantAnimationController.AnimationPolicy;

import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/** Freezes or samples shader-time scrolling used by belts and conveyors. */
public final class ScrollAnimationRegistry {
    private static final Map<ScrollInstance, Entry> ENTRIES = new WeakHashMap<>();
    private static long lastSampleBucket = Long.MIN_VALUE;

    private ScrollAnimationRegistry() {
    }

    public static void prepare(ScrollInstance instance, ClientLevel level, BlockPos position, MechanismAnimationGroup group) {
        synchronized (ENTRIES) {
            if (level != ClientRuntime.animationWorld()) return;
            Entry entry = ENTRIES.computeIfAbsent(instance, ignored -> new Entry());
            entry.position = position;
            entry.group = group;
            entry.awaitingNativeSetup = true;
        }
    }

    /** @return true when this instance has an explicit mechanism owner. */
    public static boolean beforeUpload(ScrollInstance instance) {
        synchronized (ENTRIES) {
            Entry entry = ENTRIES.get(instance);
            if (entry == null) return false;
            if (entry.awaitingNativeSetup || entry.lastPolicy == null || entry.lastPolicy == AnimationPolicy.FULL
                    || instance.speedU != 0 || instance.speedV != 0) {
                entry.awaitingNativeSetup = false;
                entry.originalSpeedU = instance.speedU;
                entry.originalSpeedV = instance.speedV;
                entry.baseOffsetU = instance.offsetU;
                entry.baseOffsetV = instance.offsetV;
            }
            apply(instance, entry, policy(entry), false);
            return true;
        }
    }

    public static void onClientTick() {
        boolean enabled = DistantAnimationController.enabled();
        synchronized (ENTRIES) {
            ENTRIES.forEach((instance, entry) -> {
                if (entry.awaitingNativeSetup || !enabled && entry.lastPolicy == AnimationPolicy.FULL) return;
                apply(instance, entry, enabled ? policy(entry) : AnimationPolicy.FULL, false);
            });
        }
    }

    public static void onFrame(long bucket) {
        synchronized (ENTRIES) {
            if (bucket == lastSampleBucket) return;
            lastSampleBucket = bucket;
            ENTRIES.forEach((instance, entry) -> {
                if (!entry.awaitingNativeSetup && policy(entry) == AnimationPolicy.REDUCED) {
                    apply(instance, entry, AnimationPolicy.REDUCED, true);
                }
            });
        }
    }

    public static int size() {
        synchronized (ENTRIES) { return ENTRIES.size(); }
    }

    public static void clear() {
        synchronized (ENTRIES) {
            ENTRIES.clear();
            lastSampleBucket = Long.MIN_VALUE;
        }
    }

    private static void apply(ScrollInstance instance, Entry entry, AnimationPolicy policy, boolean sampleReduced) {
        boolean changed = policy != entry.lastPolicy;

        if (policy == AnimationPolicy.FULL) {
            changed |= instance.speedU != entry.originalSpeedU || instance.speedV != entry.originalSpeedV
                    || instance.offsetU != entry.baseOffsetU || instance.offsetV != entry.baseOffsetV;
            instance.speedU = entry.originalSpeedU;
            instance.speedV = entry.originalSpeedV;
            instance.offsetU = entry.baseOffsetU;
            instance.offsetV = entry.baseOffsetV;
        } else {
            if (entry.lastPolicy != policy || (policy == AnimationPolicy.REDUCED && sampleReduced)) {
                sample(entry);
            }
            changed |= instance.speedU != 0 || instance.speedV != 0
                    || instance.offsetU != entry.sampledOffsetU || instance.offsetV != entry.sampledOffsetV;
            instance.speedU = 0;
            instance.speedV = 0;
            instance.offsetU = entry.sampledOffsetU;
            instance.offsetV = entry.sampledOffsetV;
        }

        entry.lastPolicy = policy;
        if (changed) {
            instance.handle().setChanged();
        }
    }

    private static void sample(Entry entry) {
        Minecraft minecraft = Minecraft.getInstance();
        float ticks = minecraft.level == null ? 0 : AnimationTickHolder.getRenderTime(minecraft.level);
        entry.sampledOffsetU = entry.baseOffsetU + ticks * entry.originalSpeedU;
        entry.sampledOffsetV = entry.baseOffsetV + ticks * entry.originalSpeedV;
    }

    private static AnimationPolicy policy(Entry entry) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = minecraft.gameRenderer == null ? null : minecraft.gameRenderer.getMainCamera();
        return DistantAnimationController.animationPolicy(entry.position, entry.group, camera);
    }

    private static final class Entry {
        private BlockPos position;
        private MechanismAnimationGroup group;
        private float originalSpeedU;
        private float originalSpeedV;
        private float baseOffsetU;
        private float baseOffsetV;
        private float sampledOffsetU;
        private float sampledOffsetV;
        private AnimationPolicy lastPolicy;
        private boolean awaitingNativeSetup;
    }

}
