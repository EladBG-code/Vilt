// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.transform.mixin;

import java.util.List;
import java.util.function.BiFunction;

import net.fabricmc.loader.api.FabricLoader;
import net.lenni0451.classtransform.annotations.CInline;
import net.lenni0451.classtransform.annotations.CTarget;
import net.lenni0451.classtransform.annotations.CTransformer;
import net.lenni0451.classtransform.annotations.injection.CModifyExpressionValue;
import xyz.bluspring.kilt.helpers.mixin.LateInjectors;

/** Where Mixin starts to look for the places of a mixin's injectors, {@link LateInjectors} does it for the mixins it knows. */
@CTransformer(name = "org.spongepowered.asm.mixin.transformer.MixinTargetContext")
public class MixinTargetContextTransform {
    @CInline
    @CModifyExpressionValue(
        method = "prepareInjections()V",
        target = @CTarget(
            value = "GETFIELD",
            target = "Lorg/spongepowered/asm/mixin/transformer/MixinTargetContext;mergedMethods:Ljava/util/List;"
        )
    )
    @SuppressWarnings("unchecked")
    private List<Object> kilt$prepareInjectors(List<Object> methods) {
        // The constant is inlined by javac. This code runs inside Mixin, where Vilt's classes don't exist.
        Object prepare = FabricLoader.getInstance().getObjectShare().get(LateInjectors.SHARE_KEY);
        if (prepare == null)
            return methods;

        return ((BiFunction<Object, List<Object>, List<Object>>) prepare).apply(this, methods);
    }
}
