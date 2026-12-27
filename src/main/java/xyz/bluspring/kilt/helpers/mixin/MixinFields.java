// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;

import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.injection.struct.InjectionInfo;
import org.spongepowered.asm.mixin.injection.struct.InjectionNodes.InjectionNode;
import org.spongepowered.asm.mixin.injection.struct.InjectorGroupInfo;
import org.spongepowered.asm.mixin.injection.struct.Target;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.mixin.transformer.MixinTargetContext;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import org.spongepowered.asm.util.Locals;

/** What Mixin keeps to itself. */
final class MixinFields {
    private static final Field INJECTORS = field(MixinTargetContext.class, "injectors");
    private static final Field MEMBERS = field(InjectorGroupInfo.class, "members");
    private static final Field INJECTION_NODES = field(Target.class, "injectionNodes");
    private static final Field START = field(Target.class, "start");
    private static final Field END = field(Target.class, "end");
    private static final Field METHODS = field(ClassInfo.class, "methods");
    private static final Field INITIALISERS = field(ClassInfo.class, "initialisers");
    private static final Field MIXINS = field(ClassInfo.class, "mixins");
    private static final Field LOCALS = field(Locals.class, "calculatedLocalVariables");

    private MixinFields() {
    }

    /** The mixins that change a class, in the order in which they are applied. */
    static SortedSet<IMixinInfo> mixins(ITargetClassContext context) {
        return get(field(context.getClass(), "mixins"), context);
    }

    /** The mixins that have a class for their target, before any of them is applied. */
    static Set<IMixinInfo> mixins(ClassInfo info) {
        return get(MIXINS, info);
    }

    /** A mixin has to be out of every sorted set while this changes. */
    static void setPriority(IMixinInfo mixin, int priority) {
        set(field(mixin.getClass(), "priority"), mixin, priority);
    }

    static List<InjectionInfo> injectors(MixinTargetContext mixin) {
        return get(INJECTORS, mixin);
    }

    static List<InjectionInfo> members(InjectorGroupInfo group) {
        return get(MEMBERS, group);
    }

    static List<InjectionNode> injectionNodes(Target target) {
        return get(INJECTION_NODES, target);
    }

    /** The labels Mixin put at the ends of the method are not in it any more, so it has to make new ones. */
    static void forgetLabels(Target target) {
        set(START, target, null);
        set(END, target, null);
    }

    /** What Mixin knows about the code of these methods isn't true any more. */
    static void forgetTargets(ITargetClassContext context, MethodNode... methods) {
        for (MethodNode method : methods)
            targets(context).remove(method.name + method.desc);
    }

    /** Has Mixin take a method for the same one when it has another name for a while. */
    static void addName(ITargetClassContext context, Target target, String name) {
        targets(context).put(name + target.method.desc, target);
    }

    static void removeName(ITargetClassContext context, MethodNode method, String name) {
        targets(context).remove(name + method.desc);
    }

    static Set<ClassInfo.Method> methods(ClassInfo info, MethodNode method) {
        return get(method.name.startsWith("<") ? INITIALISERS : METHODS, info);
    }

    /** Mixin works out the locals without a name only once for each method. */
    static void forgetLocals(ClassNode owner, MethodNode method) {
        Map<String, List<LocalVariableNode>> locals = get(LOCALS, null);
        locals.remove(String.format("%s.%s%s", owner.name, method.name, method.desc));
    }

    /** The methods Mixin has looked at, by name and descriptor. */
    private static Map<String, Target> targets(ITargetClassContext context) {
        return get(field(context.getClass(), "targetMethods"), context);
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T get(Field field, @Nullable Object owner) {
        try {
            return (T) field.get(owner);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Field field, Object owner, @Nullable Object value) {
        try {
            field.set(owner, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
