// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.llamalad7.mixinextras.injector.LateApplyingInjectorInfo;
import com.llamalad7.mixinextras.utils.CompatibilityHelper;
import com.llamalad7.mixinextras.utils.MixinInternals;
import com.llamalad7.mixinextras.wrapper.WrapperInjectionInfo;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import org.spongepowered.asm.mixin.injection.struct.InjectionInfo;
import org.spongepowered.asm.mixin.injection.struct.InjectionNodes.InjectionNode;
import org.spongepowered.asm.mixin.injection.struct.InjectorGroupInfo;
import org.spongepowered.asm.mixin.injection.struct.Target;
import org.spongepowered.asm.mixin.refmap.IReferenceMapper;
import org.spongepowered.asm.mixin.throwables.MixinError;
import org.spongepowered.asm.mixin.transformer.MixinTargetContext;
import org.spongepowered.asm.util.Annotations;
import org.spongepowered.asm.util.asm.MethodNodeEx;

/**
 * An injector of a mixin, such as an {@code @Inject}, that can look for its places in the class more than once. Mixin
 * reads an injector a single time, and MixinExtras changes the handler while it does.
 */
final class LateInjector {
    private static final List<String> LATE_TYPES = List.of("ModifyExpressionValue", "WrapWithCondition", "WrapOperation");

    final MixinTargetContext mixin;
    final MethodNode handler;

    /** The annotations in the mod's code. Mixin gets copies: it changes some values while it reads them, and can't read those again. */
    private final List<AnnotationNode> annotations;
    private final int index;
    private final String desc;
    private AnnotationNode annotation;

    /** What Mixin made of it, or null when it failed. Then there is a {@link #problem}. */
    @Nullable InjectionInfo info;
    @Nullable Throwable problem;
    boolean isApplied;

    /** The methods it wants to change, also when something is wrong with a place in them. */
    private List<Target> targets = List.of();

    /** The methods that MixinExtras added to the class for {@link #info}. */
    private List<MethodNode> addedMethods = List.of();

    LateInjector(MixinTargetContext mixin, MethodNode handler, AnnotationNode annotation) {
        this.mixin = mixin;
        this.handler = handler;
        this.annotations = List.copyOf(handler.visibleAnnotations);
        this.index = this.annotations.indexOf(annotation);
        this.desc = handler.desc;
        this.annotation = annotation;
    }

    /** Has Mixin look for the places in the class as it is now. */
    void find() {
        this.takeBack();
        List<MethodNode> methods = this.mixin.getTargetClassNode().methods;
        int count = methods.size();
        try {
            InjectionInfo info = InjectionInfo.parse(this.mixin, this.handler);
            if (info != null && info.isValid()) {
                this.targets = CompatibilityHelper.getTargets(info);
                info.prepare();
            }
            this.info = info;
        } catch (RuntimeException | MixinError e) {
            this.problem = e;
        }
        this.addedMethods = List.copyOf(methods.subList(count, methods.size()));
    }

    /** Leaves the handler as it was before {@link #find}. */
    void takeBack() {
        this.info = null;
        this.problem = null;
        this.targets = List.of();
        this.mixin.getTargetClassNode().methods.removeAll(this.addedMethods);
        this.addedMethods = List.of();
        this.handler.desc = this.desc;
        this.handler.visibleAnnotations = new ArrayList<>(this.annotations.stream().map(LateInjector::copy).toList());
        this.annotation = this.handler.visibleAnnotations.get(this.index);
    }

    private static AnnotationNode copy(AnnotationNode annotation) {
        AnnotationNode copy = new AnnotationNode(annotation.desc);
        annotation.accept(copy);
        // Mixin would only stop the game once the method runs, and here it has to know right away that the local variables don't fit.
        if (Annotations.getValue(copy, "locals", LocalCapture.class, LocalCapture.NO_CAPTURE) == LocalCapture.CAPTURE_FAILEXCEPTION)
            Annotations.setValue(copy, "locals", new String[] {Type.getDescriptor(LocalCapture.class), LocalCapture.CAPTURE_FAILHARD.name()});
        return copy;
    }

    /** Leaves the handler as a plain method, as Mixin does with every handler. */
    void finish() {
        this.handler.visibleAnnotations.remove(this.annotation);
        if (this.info != null)
            this.handler.visibleAnnotations.remove(this.info.getAnnotationNode());
    }

    /** Leaves the handler as a plain method for now, or for good. */
    void putAside() {
        this.takeBack();
        this.finish();
    }

    /** The methods it wants to change. */
    List<Target> targets() {
        return this.targets;
    }

    /** The places it found, by method. */
    Map<Target, List<InjectionNode>> places() {
        return this.info == null || !this.info.isValid() ? Map.of() : MixinInternals.getTargets(this.info);
    }

    int found() {
        return this.info == null ? 0 : countPlaces(this.info);
    }

    static int countPlaces(InjectionInfo info) {
        return info.isValid() ? MixinInternals.getTargets(info).values().stream().mapToInt(List::size).sum() : 0;
    }

    /** How many places it must find. Mixin stops the game when there are less. */
    int required() {
        Integer require = Annotations.getValue(this.injectorAnnotation(), "require");
        if (require != null && require > -1)
            return require;
        return this.isInGroup() ? 0 : this.mixin.getDefaultRequiredInjections();
    }

    /** Whether it counts together with other injectors, of which often only one has to find a place. */
    boolean isInGroup() {
        return Annotations.getInvisible(this.handler, Group.class) != null;
    }

    @Nullable InjectorGroupInfo group() {
        return this.isInGroup() ? this.mixin.getInjectorGroups().parseGroup(this.handler, this.mixin.getDefaultInjectorGroup()) : null;
    }

    /** The annotation in the mod's code. MixinExtras puts its own around it. */
    AnnotationNode injectorAnnotation() {
        AnnotationNode annotation = this.annotation;
        while (Annotations.getValue(annotation, "original") instanceof AnnotationNode original)
            annotation = original;
        return annotation;
    }

    /** Whether it names a method it wants to change without its parameters, so that it gets the first of that name. */
    boolean givesOnlyName(String name) {
        List<String> methods = Annotations.getValue(this.injectorAnnotation(), "method", true);
        IReferenceMapper names = this.mixin.getReferenceMapper();
        return methods.stream().map(method -> names.remap(this.mixin.getClassRef(), method)).anyMatch(method -> method.equals(name) || method.endsWith(';' + name));
    }

    /** The place of this kind of injector in the order in which MixinExtras applies its own ones, after all others. */
    int lateness() {
        InjectionInfo info = this.info;
        while (info instanceof WrapperInjectionInfo wrapper)
            info = wrapper.getDelegate();
        return info instanceof LateApplyingInjectorInfo late ? LATE_TYPES.indexOf(late.getLateInjectionType()) + 1 : 0;
    }

    /** Whether MixinExtras applies it only after all others. */
    boolean isLate() {
        return this.lateness() > 0;
    }

    @Override
    public String toString() {
        return MethodNodeEx.getName(this.handler) + " of " + this.mixin.getMixin().getConfig().getName() + ":" + this.mixin.getMixin().getName()
            + " from mod " + FabricUtil.getModId(this.mixin.getMixin().getConfig());
    }
}
