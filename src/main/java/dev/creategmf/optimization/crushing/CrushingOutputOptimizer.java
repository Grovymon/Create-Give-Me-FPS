package dev.creategmf.optimization.crushing;

import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import dev.creategmf.config.GmfConfig;
import dev.creategmf.diagnostics.GmfRuntimeStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.item.ItemEntity;

public final class CrushingOutputOptimizer {
    private CrushingOutputOptimizer() {}

    public static boolean shouldRender(ItemEntity item) {
        GmfRuntimeStatus.mark(GmfRuntimeStatus.Hook.CRUSHER);
        if (!GmfConfig.SPEC.isLoaded() || !GmfConfig.CLIENT.enabled.get()
                || GmfConfig.CLIENT.crushingOutputRendering.get()
                || !(item.level() instanceof ClientLevel level)) return true;

        long start = GmfRuntimeStatus.start();
        try {
            var pos = item.blockPosition();
            int x = pos.getX() >> 4, z = pos.getZ() >> 4;
            if (!level.hasChunk(x, z)) return true;
            // Create does not tag loose spawned outputs on the client. Never
            // infer provenance from distance (player drops and launchers overlap).
            return !(level.getChunk(x, z).getBlockEntities().get(pos) instanceof CrushingWheelControllerBlockEntity controller)
                    || controller.processingEntity != item;
        } finally {
            GmfRuntimeStatus.finish(GmfRuntimeStatus.Path.CRUSHER, start);
        }
    }
}
