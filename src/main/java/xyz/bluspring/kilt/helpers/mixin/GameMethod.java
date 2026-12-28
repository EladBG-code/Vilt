// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * NeoForge gave some of Minecraft's methods more parameters, for example the side that a fire comes from. The mixins of
 * its mods look for NeoForge's version and those of Fabric mods for Minecraft's, so Vilt has both, each with all of its
 * code. NeoForge's does the work as long as no mod changes Minecraft's. It asks that at its start:
 *
 * <pre>{@code
 * if (GameMethod.isChanged()) {
 *     this.checkBurnOut(level, pos, chance, random, age); // Minecraft's
 *     return;
 * }
 * }</pre>
 *
 * <p>The question is about the first method of the same class that is called after it. The answer takes its place in the
 * code once all mixins have changed the class.</p>
 */
public final class GameMethod implements IExtension {
    /** Porting Lib is a part of Vilt, and what it adds is in NeoForge's versions too. */
    private static final List<String> OWN_MIXINS = List.of("xyz.bluspring.kilt.", "io.github.fabricators_of_create.porting_lib.");

    /** Whether a mixin of another mod changes the method that is called next. */
    public static boolean isChanged() {
        return true;
    }

    /**
     * Whether a mixin of a Fabric mod changes this method of the same class. For methods that NeoForge no longer calls:
     * what the mods of NeoForge do to them has no effect there.
     */
    public static <T> boolean isChangedByFabricMod(Consumer<T> method) {
        return true;
    }

    /** The same for a method with two parameters. */
    public static <T, U> boolean isChangedByFabricMod(BiConsumer<T, U> method) {
        return true;
    }

    /** The same for a method with more parameters: it is the one that this calls. */
    public static boolean isChangedByFabricMod(Runnable call) {
        return true;
    }

    /** The last step of all: MixinExtras puts its wrappers in when the mixins are done, after or before any other extension. */
    @Override
    public void export(MixinEnvironment environment, String name, boolean force, ClassNode owner) {
        for (MethodNode method : owner.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(Type.getInternalName(GameMethod.class))) {
                    boolean isChanged;
                    if (call.name.equals("isChanged")) {
                        isChanged = isChanged(owner, findNext(owner, call), GameMethod::isAnotherMods, new HashSet<>());
                    } else {
                        MethodNode referenced = findReferenced(owner, call);
                        if (referenced != null && call.desc.startsWith("(Ljava/lang/Runnable;)"))
                            referenced = findNext(owner, referenced.instructions.getFirst());

                        isChanged = isChanged(owner, referenced, mixin -> isFabricMods(owner, mixin), new HashSet<>());
                        method.instructions.insertBefore(call, new InsnNode(Opcodes.POP));
                    }

                    var answer = new InsnNode(isChanged ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
                    method.instructions.set(call, answer);
                    insn = answer;
                }
            }
        }
    }

    private static MethodNode findNext(ClassNode owner, AbstractInsnNode from) {
        for (AbstractInsnNode insn = from.getNext(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner.name))
                return find(owner, call.name, call.desc);
        }

        return null;
    }

    /** The method whose reference is the last one before this. */
    private static MethodNode findReferenced(ClassNode owner, AbstractInsnNode from) {
        for (AbstractInsnNode insn = from.getPrevious(); insn != null; insn = insn.getPrevious()) {
            if (insn instanceof InvokeDynamicInsnNode reference) {
                for (Object argument : reference.bsmArgs) {
                    if (argument instanceof Handle handle)
                        return find(owner, handle.getName(), handle.getDesc());
                }
            }
        }

        return null;
    }

    private static MethodNode find(ClassNode owner, String name, String descriptor) {
        for (MethodNode method : owner.methods) {
            if (method.name.equals(name) && method.desc.equals(descriptor))
                return method;
        }

        return null;
    }

    /** Whatever a mixin does to a method, in the end the method calls the mixin's own, or passes it on inside a wrapper. */
    private static boolean isChanged(ClassNode owner, MethodNode method, Predicate<String> isMods, Set<MethodNode> seen) {
        if (method == null || isFrom(isMods, method))
            return true;

        if (!seen.add(method))
            return false;

        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode call) {
                if (call.owner.equals(owner.name) && leadsToMod(owner, find(owner, call.name, call.desc), isMods, seen))
                    return true;
            } else if (insn instanceof InvokeDynamicInsnNode lambda) {
                for (Object argument : lambda.bsmArgs) {
                    if (argument instanceof Handle handle && handle.getOwner().equals(owner.name) && leadsToMod(owner, find(owner, handle.getName(), handle.getDesc()), isMods, seen))
                        return true;
                }
            }
        }

        return false;
    }

    private static boolean leadsToMod(ClassNode owner, MethodNode called, Predicate<String> isMods, Set<MethodNode> seen) {
        if (called == null)
            return false;

        // What @WrapMethod wraps is moved into a method of its own.
        boolean isPart = (called.access & Opcodes.ACC_SYNTHETIC) != 0 || called.name.contains("$mixinextras$wrapped$");
        return isFrom(isMods, called) || (isPart && isChanged(owner, called, isMods, seen));
    }

    private static boolean isFrom(Predicate<String> isMods, MethodNode method) {
        AnnotationNode merged = Annotations.getVisible(method, MixinMerged.class);
        return merged != null && isMods.test(Annotations.getValue(merged, "mixin"));
    }

    private static boolean isAnotherMods(String mixin) {
        return OWN_MIXINS.stream().noneMatch(mixin::startsWith);
    }

    private static boolean isFabricMods(ClassNode owner, String mixin) {
        return isAnotherMods(mixin) && ClassInfo.forName(owner.name).getAppliedMixins().stream()
            .filter(applied -> applied.getClassName().equals(mixin))
            .noneMatch(applied -> FabricUtil.getCompatibility(applied.getConfig()) == RecompiledLocals.COMPATIBILITY);
    }

    @Override
    public boolean checkActive(MixinEnvironment environment) {
        return true;
    }

    @Override
    public void preApply(ITargetClassContext context) {
    }

    @Override
    public void postApply(ITargetClassContext context) {
    }
}
