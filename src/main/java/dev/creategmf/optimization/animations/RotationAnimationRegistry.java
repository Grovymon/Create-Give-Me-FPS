package dev.creategmf.optimization.animations;

import java.util.Map;
import java.util.WeakHashMap;

import com.simibubi.create.content.kinetics.base.RotatingInstance;

import dev.creategmf.optimization.animations.DistantAnimationController.AnimationPolicy;
import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.client.ClientRuntime;

import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/**
 * Converts Flywheel's shader-time rotation into sampled rotation when GMF is
 * reducing or disabling an animation. Merely skipping visual update plans is
 * insufficient because the rotating shader advances from global render time.
 */
public final class RotationAnimationRegistry {
    private static final Map<RotatingInstance, Entry> ENTRIES = new WeakHashMap<>();
    private static long lastSampleBucket = Long.MIN_VALUE;

    private RotationAnimationRegistry() {
    }

    public static void register(RotatingInstance instance, ClientLevel level, BlockPos position, MechanismAnimationGroup group) {
        synchronized (ENTRIES) {
            if (level != ClientRuntime.animationWorld()) return;
            Entry entry = ENTRIES.computeIfAbsent(instance, ignored -> new Entry());
            entry.position = position;
            entry.group = group;
            entry.originalSpeed = instance.rotationalSpeed;
            entry.baseOffset = instance.rotationOffset;
            apply(instance, entry, policy(entry), true);
        }
    }

    public static void beforeUpload(RotatingInstance instance) {
        synchronized (ENTRIES) {
            Entry entry = ENTRIES.get(instance);
            if (entry == null) return;
            // Record genuine native values, not the zero injected by GMF
            // during the previous STATIC/REDUCED sample.
            if (entry.lastPolicy == AnimationPolicy.FULL || instance.rotationalSpeed != 0) {
                entry.originalSpeed = instance.rotationalSpeed;
                entry.baseOffset = instance.rotationOffset;
            }
            apply(instance, entry, policy(entry), false);
        }
    }

    public static void onClientTick() {
        boolean enabled = DistantAnimationController.enabled();
        synchronized (ENTRIES) {
            ENTRIES.forEach((instance, entry) -> {
                if (!enabled && entry.lastPolicy == AnimationPolicy.FULL) return;
                apply(instance, entry, enabled ? policy(entry) : AnimationPolicy.FULL, false);
            });
        }
    }

    public static void onFrame(long bucket) {
        synchronized (ENTRIES) {
            if (bucket == lastSampleBucket) return;
            lastSampleBucket = bucket;
            ENTRIES.forEach((instance, entry) -> {
                if (policy(entry) == AnimationPolicy.REDUCED) {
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

    private static void apply(RotatingInstance instance, Entry entry, AnimationPolicy policy, boolean sampleReduced) {
        boolean changed = policy != entry.lastPolicy;

        if (policy == AnimationPolicy.FULL) {
            changed |= instance.rotationalSpeed != entry.originalSpeed || instance.rotationOffset != entry.baseOffset;
            instance.rotationalSpeed = entry.originalSpeed;
            instance.rotationOffset = entry.baseOffset;
        } else if (policy == AnimationPolicy.REDUCED) {
            if (sampleReduced || entry.lastPolicy != AnimationPolicy.REDUCED) {
                entry.sampledOffset = sampledOffset(entry);
            }
            changed |= instance.rotationalSpeed != 0 || instance.rotationOffset != entry.sampledOffset;
            instance.rotationalSpeed = 0;
            instance.rotationOffset = entry.sampledOffset;
        } else {
            if (entry.lastPolicy != AnimationPolicy.STATIC) {
                entry.sampledOffset = sampledOffset(entry);
                changed = true;
            }
            changed |= instance.rotationalSpeed != 0 || instance.rotationOffset != entry.sampledOffset;
            instance.rotationalSpeed = 0;
            instance.rotationOffset = entry.sampledOffset;
        }

        entry.lastPolicy = policy;
        if (changed) {
            instance.handle().setChanged();
        }
    }

    private static AnimationPolicy policy(Entry entry) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = minecraft.gameRenderer == null ? null : minecraft.gameRenderer.getMainCamera();
        return DistantAnimationController.animationPolicy(entry.position, entry.group, camera);
    }

    private static float sampledOffset(Entry entry) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return entry.baseOffset;
        }
        float renderSeconds = AnimationTickHolder.getRenderTime(minecraft.level) / 20f;
        return entry.baseOffset + renderSeconds * entry.originalSpeed;
    }

    private static final class Entry {
        private BlockPos position;
        private MechanismAnimationGroup group;
        private float originalSpeed;
        private float baseOffset;
        private float sampledOffset;
        private AnimationPolicy lastPolicy;
    }

}
