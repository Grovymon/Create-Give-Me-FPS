package dev.creategmf.mixin.aeronautics;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.creategmf.integration.AeronauticsEffects;
import dev.creategmf.optimization.animations.AnimationFrameSample;
import dev.creategmf.optimization.animations.DistantAnimationController;
import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Covers the non-Flywheel blade angle shared by the small propeller renderers. */
@Pseudo
@Mixin(targets = "dev.eriksonn.aeronautics.content.blocks.propeller.small.SimplePropellerRenderer", remap = false)
public abstract class SimplePropellerRendererMixin {
    @Unique
    private final WeakHashMap<BlockEntity, AnimationFrameSample> createGmf$bladeSamples = new WeakHashMap<>();

    @ModifyReturnValue(method = "getAngle(FLnet/minecraft/core/Direction;"
            + "Ldev/eriksonn/aeronautics/content/blocks/propeller/small/BasePropellerBlockEntity;)F",
            at = @At("RETURN"))
    private float createGmf$freezeBladeAngle(float angle, float partialTick, Direction direction,
            @Coerce BlockEntity propeller) {
        var policy = AeronauticsEffects.animationPolicy(propeller.getBlockPos());
        if (policy != DistantAnimationController.AnimationPolicy.REDUCED) {
            if (!createGmf$bladeSamples.isEmpty()) createGmf$bladeSamples.remove(propeller);
            return policy == DistantAnimationController.AnimationPolicy.STATIC ? 0f : angle;
        }
        return createGmf$bladeSamples.computeIfAbsent(propeller, key -> new AnimationFrameSample())
                .apply(policy, DistantAnimationController.currentAnimationBucket(), angle);
    }
}
