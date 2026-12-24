package dev.creategmf.mixin.aeronautics;

import dev.creategmf.integration.AeronauticsEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.creategmf.optimization.animations.BlockEntityVisualAccess;
import dev.creategmf.optimization.animations.AnimationFrameSample;
import dev.creategmf.optimization.animations.DistantAnimationController;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "dev.eriksonn.aeronautics.content.blocks.propeller.small.SimplePropellerVisual", remap = false)
public abstract class SmallPropellerVisualMixin {
    @Unique
    private final AnimationFrameSample createGmf$bladeSample = new AnimationFrameSample();

    @ModifyReturnValue(method = "getAngle(F)F", at = @At("RETURN"))
    private float createGmf$freezeBlades(float angle) {
        return createGmf$bladeSample.apply(AeronauticsEffects.animationPolicy(
                ((BlockEntityVisualAccess) this).createGmf$getWorldPosition()),
                DistantAnimationController.currentAnimationBucket(), angle);
    }
}
