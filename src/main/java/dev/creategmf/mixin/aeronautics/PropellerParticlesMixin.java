package dev.creategmf.mixin.aeronautics;

import dev.creategmf.integration.AeronauticsEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;

@Pseudo
@Mixin(targets = { "dev.eriksonn.aeronautics.content.blocks.propeller.behaviour.PropellerActorBehaviour",
        "dev.eriksonn.aeronautics.content.blocks.propeller.small.smart_propeller.SmartPropellerBlockEntity" }, remap = false)
public abstract class PropellerParticlesMixin {
    @WrapWithCondition(method = "spawnParticles()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean createGmf$allowParticle(Level level, ParticleOptions particle,
            double x, double y, double z, double vx, double vy, double vz) {
        return AeronauticsEffects.allowParticles();
    }
}
