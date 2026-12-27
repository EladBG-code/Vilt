// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.transform.mixin;

import java.util.function.BiPredicate;

import net.fabricmc.loader.api.FabricLoader;
import net.lenni0451.classtransform.annotations.CInline;
import net.lenni0451.classtransform.annotations.CTarget;
import net.lenni0451.classtransform.annotations.CTransformer;
import net.lenni0451.classtransform.annotations.injection.CRedirect;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import xyz.bluspring.kilt.helpers.mixin.MixinExtensionHelper;

/**
 * Where Mixin leaves out a mixin that extends something its target doesn't extend, {@link MixinExtensionHelper} knows
 * more: some classes get the super class they have in NeoForge from a mixin of Vilt.
 */
// The constant is inlined by javac. This code runs inside Mixin, where Vilt's classes don't exist.
@CTransformer(name = "org.spongepowered.asm.mixin.transformer.MixinInfo$SubType$Standard")
@SuppressWarnings("unchecked")
public class MixinInfoSubTypeTransform {
    @CInline
    @CRedirect(
        method = "validate",
        target = @CTarget(
            value = "INVOKE",
            target = "Lorg/spongepowered/asm/mixin/transformer/ClassInfo;hasSuperClass(Ljava/lang/String;Lorg/spongepowered/asm/mixin/transformer/ClassInfo$Traversal;)Z"
        )
    )
    private boolean kilt$hasSuperClass(ClassInfo target, String superClass, ClassInfo.Traversal traversal) {
        if (target.hasSuperClass(superClass, traversal))
            return true;

        Object hasSuperClass = FabricLoader.getInstance().getObjectShare().get(MixinExtensionHelper.HAS_SUPER_CLASS_KEY);
        return hasSuperClass != null && ((BiPredicate<Object, String>) hasSuperClass).test(target, superClass);
    }
}
