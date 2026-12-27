// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.server.packs.resources;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.fabricators_of_create.porting_lib.resources.conditions.ICondition;
import io.github.fabricators_of_create.porting_lib.resources.extensions.ContextAwareReloadListenerExtension;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.resource.ContextAwareReloadListener;
import org.spongepowered.asm.mixin.*;
import xyz.bluspring.kilt.helpers.mixin.Extends;
import xyz.bluspring.kilt.workarounds.WrappedFabricConditionContext;
import xyz.bluspring.kilt.workarounds.WrappedNeoConditionContext;
import xyz.bluspring.kilt.workarounds.ContextAwareReloadListenerWorkaround;
import xyz.bluspring.kilt.workarounds.resource.WrappedNeoCondition;

@Extends(ContextAwareReloadListener.class)
@Mixin(SimplePreparableReloadListener.class)
public abstract class SimplePreparableReloadListenerInject implements ContextAwareReloadListenerWorkaround, ContextAwareReloadListenerExtension {
    // Kilt: Handle Porting Lib's contexts ourselves
    public ICondition.IContext port_lib$getContext() {
        return new WrappedNeoConditionContext(this.kilt$asContextAware().getContext());
    }

    @Override
    public void injectContext(ICondition.IContext context, HolderLookup.Provider registryLookup) {
        this.kilt$asContextAware().injectContext(new WrappedFabricConditionContext(context), registryLookup);
    }

    // Fabric tests the conditions of all files before the listener gets them.
    @WrapMethod(method = "method_18790")
    private void kilt$testConditionsInContext(ResourceManager resourceManager, ProfilerFiller profiler, Object object, Operation<Void> original) {
        WrappedNeoCondition.withContext(this.kilt$asContextAware().getContext(), () -> original.call(resourceManager, profiler, object));
    }
}
