package dev.creategmf.integration;

import dev.creategmf.config.CreateParticleMode;
import dev.creategmf.config.GmfConfig;
import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.optimization.animations.DistantAnimationController;
import dev.creategmf.optimization.animations.DistantAnimationController.AnimationPolicy;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class AeronauticsEffects {
    private AeronauticsEffects() {}

    public static boolean freeze(BlockPos pos) {
        return animationPolicy(pos) == AnimationPolicy.STATIC;
    }

    public static AnimationPolicy animationPolicy(BlockPos pos) {
        return GmfConfig.SPEC.isLoaded() ? DistantAnimationController.animationPolicy(pos,
                MechanismAnimationGroup.AERONAUTICS, Minecraft.getInstance().gameRenderer.getMainCamera())
                : AnimationPolicy.FULL;
    }

    public static boolean allowParticles() {
        return !GmfConfig.SPEC.isLoaded() || !GmfConfig.CLIENT.enabled.get()
                || GmfConfig.CLIENT.createParticleMode.get() != CreateParticleMode.OFF;
    }
}
