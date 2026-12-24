package dev.creategmf.mixin;

import java.util.List;
import java.util.Set;

import dev.creategmf.diagnostics.GmfRuntimeStatus;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Keeps the optional CreateBetterFPS-derived renderer out of games that do not
 * provide both of its runtime APIs. All regular GMF mixins remain unaffected.
 */
public final class GmfMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith("dev.creategmf.mixin.aeronautics.")) {
            return isLoaded("aeronautics");
        }
        if (mixinClassName.startsWith("dev.creategmf.mixin.fast_render.")) {
            return isLoaded("sodium") && isLoaded("iris") && !isLoaded("createbetterfps");
        }
        if (mixinClassName.endsWith("EntityCullingCullTaskMixin")
                || mixinClassName.endsWith("EntityCullingPrefetchMixin")) {
            // Nowheel owns this exact hook when it is installed. Applying both
            // redirects would duplicate the Entity Culling integration.
            return isLoaded("entityculling") && !isLoaded("nowheel");
        }
        return true;
    }

    private static boolean isLoaded(String modId) {
        return LoadingModList.get().getModFileById(modId) != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        GmfRuntimeStatus.applied(mixinClassName);
    }
}
