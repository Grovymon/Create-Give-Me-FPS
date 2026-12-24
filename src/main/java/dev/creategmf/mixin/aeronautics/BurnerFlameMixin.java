package dev.creategmf.mixin.aeronautics;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.optimization.animations.DistantAnimationController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerRenderer", remap = false)
public abstract class BurnerFlameMixin {
    @Inject(method = "renderFlame", at = @At("HEAD"), cancellable = true)
    private static void createGmf$hideAnimatedFlame(PoseStack pose, CallbackInfo ci) {
        if (DistantAnimationController.shouldSuppressUnpositioned(MechanismAnimationGroup.AERONAUTICS)) {
            ci.cancel();
        }
    }
}
