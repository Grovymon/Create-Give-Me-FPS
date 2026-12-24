package dev.creategmf.mixin.aeronautics;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.optimization.animations.DistantAnimationController;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.eriksonn.aeronautics.content.blocks.propeller.bearing.gyroscopic_propeller_bearing.GyroscopicPropellerBearingRenderer", remap = false)
public abstract class GyroscopicPropellerBearingRendererMixin {
    @ModifyExpressionValue(method = "renderSafe(Ldev/eriksonn/aeronautics/content/blocks/propeller/bearing/gyroscopic_propeller_bearing/GyroscopicPropellerBearingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE", target = "Ldev/eriksonn/aeronautics/content/blocks/propeller/bearing/gyroscopic_propeller_bearing/GyroscopicPropellerBearingBlockEntity;getInterpolatedAngle(F)F"))
    private float createGmf$freezeRenderedAngle(float angle, @Coerce BlockEntity bearing) {
        return DistantAnimationController.animationPolicy(bearing.getBlockPos(),
                MechanismAnimationGroup.AERONAUTICS, Minecraft.getInstance().gameRenderer.getMainCamera())
                == DistantAnimationController.AnimationPolicy.STATIC ? 0f : angle;
    }
}
