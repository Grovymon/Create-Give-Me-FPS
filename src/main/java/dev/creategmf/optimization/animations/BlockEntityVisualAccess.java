package dev.creategmf.optimization.animations;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

public interface BlockEntityVisualAccess {
    BlockPos createGmf$getWorldPosition();
    default BlockEntity createGmf$getBlockEntity() { return null; }
}
