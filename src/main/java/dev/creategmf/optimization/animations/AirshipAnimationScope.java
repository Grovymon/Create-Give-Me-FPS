package dev.creategmf.optimization.animations;

import java.util.Set;

import dev.creategmf.config.MechanismAnimationGroup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class AirshipAnimationScope {
    private static final Set<String> NAMESPACES = Set.of("aeronautics", "simulated", "offroad", "createpropulsion",
            "aerocali", "aeronautics_dyeable_components", "aerowarptics", "cbcaeronauticsmissiles",
            "create_aeronautics_automated_logistics", "aeronautics_utility_objects", "createdeliveryrequired",
            "aeroclaims", "create_aeronautics_toolgun", "create_aeronautics_throwable_rope_connector");

    private AirshipAnimationScope() {}

    public static boolean containsNamespace(String namespace) {
        return NAMESPACES.contains(namespace);
    }

    public static boolean contains(BlockEntity blockEntity) {
        return blockEntity != null
                && containsNamespace(BuiltInRegistries.BLOCK.getKey(blockEntity.getBlockState().getBlock()).getNamespace());
    }

    public static MechanismAnimationGroup group(BlockEntity blockEntity) {
        return contains(blockEntity) ? MechanismAnimationGroup.AERONAUTICS
                : MechanismAnimationGroup.fromClassName(blockEntity.getClass().getName());
    }
}
