// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.transform.mixin;

import java.util.function.Function;

import net.fabricmc.loader.api.FabricLoader;
import net.lenni0451.classtransform.annotations.CInline;
import net.lenni0451.classtransform.annotations.CLocalVariable;
import net.lenni0451.classtransform.annotations.CTarget;
import net.lenni0451.classtransform.annotations.CTransformer;
import net.lenni0451.classtransform.annotations.injection.CModifyExpressionValue;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import xyz.bluspring.kilt.helpers.mixin.RecompiledLocals;

/** All of Mixin's and MixinExtras' questions about locals pass here. Those of NeoForge mods go on to {@link RecompiledLocals}. */
@CTransformer(name = "org.spongepowered.asm.util.Locals")
public class LocalsTransform {
    @CInline
    @CModifyExpressionValue(
        method = "getLocalsAt(Lorg/objectweb/asm/tree/ClassNode;Lorg/objectweb/asm/tree/MethodNode;Lorg/objectweb/asm/tree/AbstractInsnNode;I)[Lorg/objectweb/asm/tree/LocalVariableNode;",
        target = @CTarget(
            value = "INVOKE",
            target = "Lorg/spongepowered/asm/util/Locals;getLocalsAt(Lorg/objectweb/asm/tree/ClassNode;Lorg/objectweb/asm/tree/MethodNode;Lorg/objectweb/asm/tree/AbstractInsnNode;Lorg/spongepowered/asm/util/Locals$Settings;I)[Lorg/objectweb/asm/tree/LocalVariableNode;"
        )
    )
    @SuppressWarnings("unchecked")
    private static LocalVariableNode[] kilt$findRecompiledLocals(
        LocalVariableNode[] locals,
        @CLocalVariable(index = 0) ClassNode owner,
        @CLocalVariable(index = 1) MethodNode method,
        @CLocalVariable(index = 2) AbstractInsnNode node,
        @CLocalVariable(index = 3) int compatibility
    ) {
        // The two constants are inlined by javac. This code runs inside Mixin, where Vilt's classes don't exist.
        if (compatibility != RecompiledLocals.COMPATIBILITY)
            return locals;

        Object find = FabricLoader.getInstance().getObjectShare().get(RecompiledLocals.SHARE_KEY);
        if (find == null)
            return locals;

        return ((Function<Object[], LocalVariableNode[]>) find).apply(new Object[] { locals, owner, method, node });
    }
}
