package dev.creategmf.integration;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import dev.creategmf.CreateGmf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Optional client bridge. Plot positions are only projected for distance checks, never for rendering. */
public final class SableAnimationPositions {
    private SableAnimationPositions() {
    }

    public static Vec3 toWorld(Level level, Vec3 position) {
        return level == null ? position : Bridge.project(level, position);
    }

    public static String status() {
        if (!Bridge.PRESENT) return "absent";
        return "projection=" + (Bridge.projector != null) + ", plotLookup=" + (Bridge.containing != null);
    }

    public static boolean isInstalled() {
        return Bridge.PRESENT;
    }

    /**
     * If Sable is present but its lookup is unavailable, do not destructively
     * cull candidates whose coordinates cannot be classified.
     */
    public static boolean mayUseWorldOcclusion(BlockEntity block) {
        return !Bridge.PRESENT || Bridge.isOutsidePlot(block);
    }

    private static final class Bridge {
        private static final boolean PRESENT = ModList.get().isLoaded("sable");
        private static volatile MethodHandle projector = find("projectOutOfSubLevel", Level.class, Vec3.class);
        private static volatile MethodHandle containing = find("getContaining", BlockEntity.class);

        private static MethodHandle find(String name, Class<?>... parameters) {
            if (!PRESENT) return null;
            try {
                Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable");
                Object helper = sable.getField("HELPER").get(null);
                var method = MethodHandles.publicLookup().unreflect(helper.getClass().getMethod(name, parameters))
                        .bindTo(helper);
                return name.equals("getContaining")
                        ? method.asType(MethodType.methodType(Object.class, BlockEntity.class)) : method;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                CreateGmf.LOGGER.warn("Could not link Sable's {} API", name, error);
                return null;
            }
        }

        private static boolean isOutsidePlot(BlockEntity block) {
            MethodHandle method = containing;
            if (method == null) return false;
            try {
                Object subLevel = method.invokeExact(block);
                return subLevel == null;
            } catch (Throwable error) {
                if (error instanceof Error fatal && !(fatal instanceof LinkageError)) throw fatal;
                containing = null;
                CreateGmf.LOGGER.warn("Sable plot lookup failed; bypassing GMF occlusion for safety", error);
                return false;
            }
        }

        private static Vec3 project(Level level, Vec3 position) {
            MethodHandle method = projector;
            if (method == null) {
                return position;
            }
            try {
                return (Vec3) method.invokeExact(level, position);
            } catch (Throwable error) {
                if (error instanceof Error fatal && !(fatal instanceof LinkageError)) {
                    throw fatal;
                }
                projector = null;
                CreateGmf.LOGGER.warn("Disabling Sable's animation position projection after a failure", error);
                return position;
            }
        }
    }
}
