// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.transform.mixin;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

import net.fabricmc.loader.api.FabricLoader;
import net.lenni0451.classtransform.annotations.CInline;
import net.lenni0451.classtransform.annotations.CTarget;
import net.lenni0451.classtransform.annotations.CTransformer;
import net.lenni0451.classtransform.annotations.injection.CModifyExpressionValue;
import net.lenni0451.classtransform.annotations.injection.CRedirect;
import org.spongepowered.asm.mixin.injection.struct.InjectionInfo;
import xyz.bluspring.kilt.helpers.mixin.LateInjectors;

/**
 * Where Mixin starts to look for the places of a mixin's injectors, and where it applies them, {@link LateInjectors}
 * does it for the mixins it knows.
 */
// The constants are inlined by javac. This code runs inside Mixin, where Vilt's classes don't exist.
@CTransformer(name = "org.spongepowered.asm.mixin.transformer.MixinTargetContext")
@SuppressWarnings("unchecked")
public class MixinTargetContextTransform {
    @CInline
    @CModifyExpressionValue(
        method = "prepareInjections()V",
        target = @CTarget(
            value = "GETFIELD",
            target = "Lorg/spongepowered/asm/mixin/transformer/MixinTargetContext;mergedMethods:Ljava/util/List;"
        )
    )
    private List<Object> kilt$prepareInjectors(List<Object> methods) {
        Object prepare = FabricLoader.getInstance().getObjectShare().get(LateInjectors.PREPARE_KEY);
        if (prepare == null)
            return methods;

        return ((BiFunction<Object, List<Object>, List<Object>>) prepare).apply(this, methods);
    }

    @CInline
    @CRedirect(
        method = "applyPreInjections()V",
        target = @CTarget(value = "INVOKE", target = "Lorg/spongepowered/asm/mixin/injection/struct/InjectionInfo;preInject()V")
    )
    private void kilt$preInject(InjectionInfo injector) {
        Object run = FabricLoader.getInstance().getObjectShare().get(LateInjectors.RUN_KEY);
        if (run == null)
            injector.preInject();
        else
            ((BiConsumer<Object, String>) run).accept(injector, "preInject");
    }

    @CInline
    @CRedirect(
        method = "applyInjections(I)V",
        target = @CTarget(value = "INVOKE", target = "Lorg/spongepowered/asm/mixin/injection/struct/InjectionInfo;inject()V")
    )
    private void kilt$inject(InjectionInfo injector) {
        Object run = FabricLoader.getInstance().getObjectShare().get(LateInjectors.RUN_KEY);
        if (run == null)
            injector.inject();
        else
            ((BiConsumer<Object, String>) run).accept(injector, "inject");
    }

    @CInline
    @CRedirect(
        method = "applyInjections(I)V",
        target = @CTarget(value = "INVOKE", target = "Lorg/spongepowered/asm/mixin/injection/struct/InjectionInfo;postInject()V")
    )
    private void kilt$postInject(InjectionInfo injector) {
        Object run = FabricLoader.getInstance().getObjectShare().get(LateInjectors.RUN_KEY);
        if (run == null)
            injector.postInject();
        else
            ((BiConsumer<Object, String>) run).accept(injector, "postInject");
    }
}
