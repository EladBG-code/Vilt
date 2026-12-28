// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.mapped_registry_aliases;

import net.fabricmc.fabric.api.event.registry.FabricRegistry;
import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.BaseMappedRegistry;
import org.spongepowered.asm.mixin.*;
import xyz.bluspring.kilt.loader.KiltLoader;
import xyz.bluspring.kilt.workarounds.MappedRegistryWorkaround;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

@SuppressWarnings("NonExtendableApiUsage")
@Mixin(value = MappedRegistry.class, priority = 1050)
@Implements(@Interface(iface = MappedRegistryWorkaround.class, prefix = "kilt$i$"))
public abstract class MappedRegistryMixin implements FabricRegistry {

    @Unique
    private static final MethodHandle kilt$super$addAlias;

    @Shadow private boolean frozen;

    static {
        try {
            // https://stackoverflow.com/a/15674467
            //noinspection JavaLangInvokeHandleSignature
            kilt$super$addAlias = MethodHandles.lookup().findSpecial(
                BaseMappedRegistry.class, "addAlias",
                MethodType.methodType(Void.TYPE, ResourceLocation.class, ResourceLocation.class),
                MappedRegistry.class
            );
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    // A mod that changed its ID adds aliases from the old one, which no mod has any more. And NeoForge takes them while
    // the registries are frozen too, as they are when its mods are constructed. Fabric API would stop the game then.
    @Intrinsic(displace = true)
    public void kilt$i$addAlias(ResourceLocation old, ResourceLocation newId) {
        var loader = KiltLoader.Companion.getInstance();

        if (this.frozen || loader.hasMod(old.getNamespace()) || loader.hasMod(newId.getNamespace())) {
            try {
                //noinspection JavaLangInvokeHandleSignature
                kilt$super$addAlias.invoke(this, old, newId);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        } else {
            addAlias(old, newId);
        }
    }

}
