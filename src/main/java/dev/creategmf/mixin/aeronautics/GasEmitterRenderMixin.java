package dev.creategmf.mixin.aeronautics;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.optimization.animations.DistantAnimationController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.eriksonn.aeronautics.content.blocks.hot_air.GasEmitterRenderHandler", remap = false)
public abstract class GasEmitterRenderMixin {
    @ModifyReturnValue(method = "getAlpha(F)I", at = @At("RETURN"))
    private int createGmf$hideAnimatedGas(int alpha) {
        return DistantAnimationController.shouldSuppressUnpositioned(MechanismAnimationGroup.AERONAUTICS) ? 0 : alpha;
    }
}
