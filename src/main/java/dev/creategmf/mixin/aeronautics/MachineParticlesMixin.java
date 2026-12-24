package dev.creategmf.mixin.aeronautics;

import dev.creategmf.integration.AeronauticsEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;

@Pseudo
@Mixin(targets = { "dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity",
        "dev.eriksonn.aeronautics.content.blocks.mounted_potato_cannon.MountedPotatoCannonBlockEntity" }, remap = false)
public abstract class MachineParticlesMixin {
    @WrapWithCondition(method = "tick()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean createGmf$allowParticle(Level level, ParticleOptions particle,
            double x, double y, double z, double vx, double vy, double vz) {
        return AeronauticsEffects.allowParticles();
    }

    @WrapWithCondition(method = "tick()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V"))
    private boolean createGmf$allowVisibleParticle(Level level, ParticleOptions particle, boolean force,
            double x, double y, double z, double vx, double vy, double vz) {
        return AeronauticsEffects.allowParticles();
    }
}
