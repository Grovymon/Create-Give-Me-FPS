package dev.creategmf.mixin.client;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatingInstance;

import dev.creategmf.optimization.animations.AirshipAnimationScope;
import dev.creategmf.optimization.animations.RotationAnimationRegistry;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction.Axis;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RotatingInstance.class, remap = false)
public abstract class RotatingInstanceMixin {
    @Inject(
            method = "setup(Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;Lnet/minecraft/core/Direction$Axis;F)Lcom/simibubi/create/content/kinetics/base/RotatingInstance;",
            at = @At("RETURN"),
            require = 0
    )
    private void createGmf$registerRotation(KineticBlockEntity blockEntity, Axis axis, float speed,
            CallbackInfoReturnable<RotatingInstance> cir) {
        if (blockEntity.getLevel() instanceof ClientLevel level) {
            RotationAnimationRegistry.register(cir.getReturnValue(), level, blockEntity.getBlockPos(),
                    AirshipAnimationScope.group(blockEntity));
        }
    }
}
