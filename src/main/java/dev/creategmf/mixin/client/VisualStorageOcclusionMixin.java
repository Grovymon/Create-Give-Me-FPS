package dev.creategmf.mixin.client;

import dev.creategmf.diagnostics.GmfRuntimeStatus;
import dev.creategmf.optimization.occlusion.CreateOcclusionController;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.impl.visualization.storage.BlockEntityStorage;
import dev.engine_room.flywheel.impl.visualization.storage.Storage;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Storage.class, remap = false)
public abstract class VisualStorageOcclusionMixin {
    // createRaw also runs inside recreateAll/Map.replaceAll, where returning
    // null leaves a null-valued slot rather than removing the old key.
    @Inject(method = "add", at = @At("HEAD"), cancellable = true, require = 0)
    private void createGmf$skipQueuedCreate(VisualizationContext context, Object subject, float partialTick,
            CallbackInfo ci) {
        if ((Object) this instanceof BlockEntityStorage && subject instanceof BlockEntity block) {
            GmfRuntimeStatus.mark(GmfRuntimeStatus.Hook.FLYWHEEL_CREATE);
            if (CreateOcclusionController.shouldRejectVisualCreation(block)) ci.cancel();
        }
    }
}
