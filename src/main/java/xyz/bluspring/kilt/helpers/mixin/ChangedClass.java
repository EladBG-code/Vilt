// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.llamalad7.mixinextras.injector.LateApplyingInjectorInfo;
import com.llamalad7.mixinextras.utils.MixinInternals;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.injection.struct.InjectionInfo;
import org.spongepowered.asm.mixin.injection.struct.InjectionNodes.InjectionNode;
import org.spongepowered.asm.mixin.injection.struct.InjectorGroupInfo;
import org.spongepowered.asm.mixin.injection.struct.Target;
import org.spongepowered.asm.mixin.throwables.MixinError;
import org.spongepowered.asm.mixin.transformer.MixinTargetContext;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;
import xyz.bluspring.kilt.loader.remap.KiltRemapper;

/**
 * A class of the game while mixins change it, with the injectors of NeoForge mods that have to wait until all others
 * are done. {@link LateInjectors} tells why they wait.
 */
final class ChangedClass {
    private static final Logger LOGGER = LoggerFactory.getLogger("Vilt Mixins");

    private static final String OWN_CLASSES = "xyz.bluspring.kilt.";

    /** The names Mixin gives to handlers, such as {@code wrapOperation$zza000$mod$name}. */
    private static final Pattern HANDLER = Pattern.compile("[a-zA-Z]+\\$[a-z]{3}[0-9a-z]{3}\\$.+");

    /** The extensions of MixinExtras that apply what its injectors have put off until the end. */
    private static final List<String> MIXIN_EXTRAS_QUEUES = List.of("LateInjectionApplicatorExtension", "SugarPostProcessingExtension");

    private final ITargetClassContext context;
    private final ClassNode node;

    /** The methods that NeoForge gave more parameters, or null as long as no mixin of a NeoForge mod came along. */
    private @Nullable List<MovedMethod> movedMethods;

    /** The injectors that Mixin applies in their turn. */
    private final Map<InjectionInfo, LateInjector> ready = new IdentityHashMap<>();
    /** The injectors that wait. */
    private final List<LateInjector> waiting = new ArrayList<>();
    /** The methods in which handlers stand open right now. */
    private final Map<MethodNode, OpenedMethod> opened = new IdentityHashMap<>();

    ChangedClass(ITargetClassContext context) {
        this.context = context;
        this.node = context.getClassNode();
    }

    static boolean isOwn(String className) {
        return className.startsWith(OWN_CLASSES);
    }

    private static boolean isOwn(LateInjector injector) {
        return isOwn(injector.mixin.getMixin().getClassName());
    }

    /**
     * Looks for the places of a mixin's injectors. Those that find enough are left to Mixin, the others wait.
     *
     * @param methods the methods that the mixin adds to the class
     */
    void prepare(MixinTargetContext mixin, List<MethodNode> methods) {
        boolean isOwn = isOwn(mixin.getMixin().getClassName());
        List<LateInjector> late = new ArrayList<>();
        if (!isOwn)
            this.showAsNeoForge(true);

        for (MethodNode method : methods) {
            AnnotationNode annotation = InjectionInfo.getInjectorAnnotation(mixin.getMixin(), method);
            if (annotation == null)
                continue;

            LateInjector injector = new LateInjector(mixin, method, annotation);
            if (isOwn)
                injector.find();
            else
                this.find(injector);
            if (injector.found() < Math.max(injector.required(), 1) || !isOwn && this.findMoved(injector) != null)
                late.add(injector);
            else
                this.leaveToMixin(injector);
        }

        // Of a group that is content with what it found, nothing more is needed.
        List<LateInjector> unneeded = late.stream().filter(injector -> injector.found() == 0 && isContent(injector.group())).toList();
        late.removeAll(unneeded);
        unneeded.forEach(LateInjector::putAside);

        // Until it is their turn nobody else should take them for injectors, or count them.
        for (LateInjector injector : late) {
            InjectorGroupInfo group = injector.group();
            if (group != null)
                Internals.members(group).clear();
            if (isOwn)
                report(injector);
            else
                this.waiting.add(injector);
            injector.putAside();
        }

        if (!isOwn)
            this.showAsNeoForge(false);
    }

    /** Has an injector of a NeoForge mod look for its places, where a name alone stands for the same method as in NeoForge. */
    private void find(LateInjector injector) {
        List<MovedMethod> meant = this.movedMethods().stream().filter(moved -> moved.isMeantBy(injector)).toList();
        meant.forEach(moved -> Internals.addName(this.context, injector.mixin.getTargetMethod(moved.extended), moved.plain.name));
        meant.forEach(moved -> moved.takePlainName(true));
        try {
            injector.find();
        } finally {
            meant.forEach(moved -> moved.takePlainName(false));
            meant.forEach(moved -> Internals.removeName(this.context, moved.extended, moved.plain.name));
        }
    }

    /** Lets Mixin apply an injector in its turn, but {@link #run} sees to every step. */
    private void leaveToMixin(LateInjector injector) {
        InjectionInfo info = injector.info;
        injector.finish();
        this.ready.put(info, injector);
        Internals.injectors(injector.mixin).add(info);
        if (injector.isLate())
            ((LateApplyingInjectorInfo) info).wrap(new LateStep(injector, (LateApplyingInjectorInfo) info));
    }

    private static boolean isContent(@Nullable InjectorGroupInfo group) {
        if (group == null || group.getMembers().isEmpty())
            return false;
        return group.getMembers().stream().mapToInt(LateInjector::countPlaces).sum() >= group.getMinRequired();
    }

    /** Runs a step of an injector when Mixin wants to. If one of a NeoForge mod fails, it has to wait like those that find nothing. */
    void run(InjectionInfo info, Runnable step) {
        LateInjector injector = this.ready.get(info);
        if (injector == null)
            step.run();
        else if (injector.info == info) // Otherwise it has failed already.
            this.run(injector, step);
    }

    private void run(LateInjector injector, Runnable step) {
        if (this.attempt(injector, step))
            return;
        if (isOwn(injector))
            report(injector);
        else
            this.waiting.add(injector);
        injector.putAside();
    }

    /** What MixinExtras does for its own injectors only after all other mixins. */
    private final class LateStep implements LateApplyingInjectorInfo {
        private final LateInjector injector;
        private final LateApplyingInjectorInfo info;

        private LateStep(LateInjector injector, LateApplyingInjectorInfo info) {
            this.injector = injector;
            this.info = info;
        }

        @Override
        public void lateInject() {
            ChangedClass.this.run((InjectionInfo) this.info, this.info::lateInject);
        }

        @Override
        public void latePostInject() {
            ChangedClass.this.run((InjectionInfo) this.info, this.info::latePostInject);
        }

        @Override
        public void wrap(LateApplyingInjectorInfo outer) {
            this.info.wrap(outer);
        }

        @Override
        public String getLateInjectionType() {
            return this.info.getLateInjectionType();
        }

        @Override
        public String toString() {
            return this.injector.toString();
        }
    }

    /** Does what is left to do once all mixins have changed the class. */
    void finish() {
        this.applyQueues();
        if (!this.waiting.isEmpty() || this.movedMethods != null && this.movedMethods.stream().anyMatch(MovedMethod::isOverwritten))
            this.finishWaiting();
        this.markChanged();
    }

    private void finishWaiting() {
        Map<Target, Snapshot> untouched = new HashMap<>();
        try {
            this.applyWaiting(untouched);
        } catch (RuntimeException | MixinError e) {
            // Better without these changes than without the game.
            untouched.values().forEach(Snapshot::restore);
            this.waiting.forEach(injector -> injector.problem = e);
        }

        for (LateInjector injector : this.waiting) {
            if (injector.problem != null || !injector.isApplied) {
                report(injector);
                injector.putAside();
            } else {
                injector.finish();
            }
        }
    }

    /** Remembers which of NeoForge's methods are not as NeoForge has them, for {@link ChangedMethods}. */
    private void markChanged() {
        boolean isNeoForges = this.node.name.startsWith("net/neoforged/");
        Stream.concat(this.ready.values().stream(), this.waiting.stream().filter(injector -> injector.isApplied))
            .filter(injector -> !isOwn(injector))
            .flatMap(injector -> injector.targets().stream())
            .map(target -> target.method)
            .filter(method -> isNeoForges || mergedBy(method) != null && !isOwnHandler(method))
            .forEach(method -> ChangedMethods.add(this.node.name, method.name, method.desc));

        for (MethodNode method : this.node.methods) {
            if (isForeign(method) && !isHandler(method))
                ChangedMethods.add(this.node.name, method.name, method.desc);
        }
    }

    private void applyQueues() {
        for (IExtension extension : MixinInternals.getExtensions().getActiveExtensions()) {
            if (MIXIN_EXTRAS_QUEUES.contains(extension.getClass().getSimpleName()))
                extension.postApply(this.context);
        }
    }

    private void applyWaiting(Map<Target, Snapshot> untouched) {
        this.showAsNeoForge(true);
        this.waiting.forEach(this::find);
        if (this.moveMethods())
            this.waiting.forEach(this::find);
        this.open(this.waiting, ChangedClass::isOwnHandler, untouched);

        // A handler of Vilt can be out of sight behind that of another mod, which wraps the same call.
        List<LateInjector> lost = this.waiting.stream().filter(injector -> injector.found() == 0).toList();
        if (!lost.isEmpty())
            this.open(lost, method -> isOwnHandler(method) || isHandler(method), untouched);

        Set<AbstractInsnNode> needed = Collections.newSetFromMap(new IdentityHashMap<>());
        for (LateInjector injector : this.waiting) {
            for (List<InjectionNode> places : injector.places().values()) {
                // What another mod does in its own handler is not what NeoForge does there.
                places.removeIf(place -> this.opened.values().stream().anyMatch(method -> method.isIn(place.getCurrentTarget(), ChangedClass::isForeign)));
                for (InjectionNode place : places)
                    needed.add(place.getCurrentTarget());
            }
        }
        this.opened.values().forEach(method -> method.closeUnless(needed));

        List<LateInjector> found = new ArrayList<>(this.waiting.stream().filter(injector -> injector.found() > 0).toList());
        found.sort(Comparator.<LateInjector>comparingInt(LateInjector::lateness).thenComparingInt(injector -> injector.info.getOrder()));
        Map<LateInjector, Set<Target>> changed = new HashMap<>();
        for (LateInjector injector : found)
            changed.put(injector, Set.copyOf(injector.places().keySet()));

        found.removeIf(injector -> !this.attempt(injector, injector.info::preInject));
        for (LateInjector injector : found) {
            injector.isApplied = this.attempt(injector, () -> {
                injector.info.inject();
                injector.info.postInject();
                this.applyQueues();
            });
        }

        for (Target target : untouched.keySet()) {
            try {
                check(this.node, target.method);
            } catch (AnalyzerException e) {
                untouched.get(target).restore();
                changed.forEach((injector, targets) -> {
                    if (injector.isApplied && targets.contains(target)) {
                        injector.isApplied = false;
                        injector.problem = e;
                    }
                });
            }
        }
    }

    private List<MovedMethod> movedMethods() {
        if (this.movedMethods == null)
            this.movedMethods = MovedMethod.findAll(this.node);
        return this.movedMethods;
    }

    /** The first method an injector wants to change that has got its code in another version of it. */
    private @Nullable MovedMethod findMoved(LateInjector injector) {
        for (MovedMethod moved : this.movedMethods()) {
            if (injector.targets().stream().anyMatch(target -> target.method == moved.extended))
                return moved;
        }
        return null;
    }

    /** Puts the code where NeoForge has it, for the methods that are wanted there. */
    private boolean moveMethods() {
        boolean hasMoved = false;
        for (MovedMethod moved : this.movedMethods()) {
            boolean isWanted = moved.isOverwritten()
                || this.waiting.stream().anyMatch(injector -> injector.targets().stream().anyMatch(target -> target.method == moved.extended));
            if (isWanted && moved.move()) {
                Internals.forgetTargets(this.context, moved.plain, moved.extended);
                hasMoved = true;
            }
        }
        return hasMoved;
    }

    /**
     * What NeoForge adds looks as if it had always been there, as long as this is on: of the methods with one name, a
     * mixin that names no parameters gets the same as in NeoForge, and one of low priority may change them.
     */
    private void showAsNeoForge(boolean isOn) {
        if (this.movedMethods == null) {
            for (MethodNode method : this.node.methods) {
                AnnotationNode merged = Annotations.getVisible(method, MixinMerged.class);
                if (merged != null && isOwn(Annotations.<String>getValue(merged, "mixin")) && !isOwnHandler(method))
                    merged.values.set(merged.values.indexOf("priority") + 1, Integer.MIN_VALUE);
            }
        }
        this.movedMethods().forEach(moved -> moved.putFirst(isOn));
    }

    /** Opens the wanted handlers in the methods these injectors want to change, and has them look for their places again. */
    private void open(List<LateInjector> injectors, Predicate<MethodNode> wanted, Map<Target, Snapshot> untouched) {
        for (LateInjector injector : injectors) {
            for (Target target : injector.targets()) {
                untouched.computeIfAbsent(target, method -> new Snapshot(this.node, method));
                this.opened.computeIfAbsent(target.method, method -> new OpenedMethod(this.node, method, this.movedMethods())).open(wanted);
            }
        }
        injectors.forEach(this::find);
    }

    /** Runs a step of an injector, and puts everything back if it fails. */
    private boolean attempt(LateInjector injector, Runnable step) {
        List<Snapshot> before = injector.places().keySet().stream().map(target -> new Snapshot(this.node, target)).toList();
        try {
            step.run();
            return true;
        } catch (RuntimeException | MixinError e) {
            before.forEach(Snapshot::restore);
            injector.problem = e;
            return false;
        }
    }

    private static void check(ClassNode owner, MethodNode method) throws AnalyzerException {
        int maxLocals = method.maxLocals;
        int maxStack = method.maxStack;
        try {
            new Analyzer<>(new BasicVerifier()).analyzeAndComputeMaxs(owner.name, method);
        } finally {
            method.maxLocals = maxLocals;
            method.maxStack = maxStack;
        }
    }

    private static void report(LateInjector injector) {
        String target = KiltRemapper.INSTANCE.unmapClass(injector.mixin.getTargetClassRef()).replace('/', '.');
        String problem = injector.problem == null ? "It found no place in the code." : injector.problem.getMessage();
        if (injector.required() <= injector.found() && injector.problem == null || injector.isInGroup())
            LOGGER.debug("Left out the change {} to {}. {}", injector, target, problem);
        else if (isOwn(injector))
            LOGGER.error("Vilt's own change {} to {} is left out, most likely because another mod changed the same code. NeoForge mods may miss it. {}", injector, target, problem);
        else
            LOGGER.error("The change {} to {} is left out, so something in that mod won't work. {}", injector, target, problem);
        LOGGER.debug("Why {} is left out", injector, injector.problem);
    }

    /** Vilt's handlers and the helpers they call, but not the methods that NeoForge adds: calls of those are looked for. */
    private static boolean isOwnHandler(MethodNode method) {
        String mixin = mergedBy(method);
        return mixin != null && isOwn(mixin) && (method.name.startsWith("kilt$") || method.name.contains("$kilt$"));
    }

    private static boolean isHandler(MethodNode method) {
        return mergedBy(method) != null && HANDLER.matcher(method.name).matches();
    }

    /** Whether the mixin of a mod added the method, or wrote it anew. */
    private static boolean isForeign(MethodNode method) {
        String mixin = mergedBy(method);
        return mixin != null && !isOwn(mixin);
    }

    /** The mixin that a method of a class comes from, or null when it is the class's own. */
    static @Nullable String mergedBy(MethodNode method) {
        return Annotations.getValue(Annotations.getVisible(method, MixinMerged.class), "mixin");
    }

    /** Takes the locals of opened handlers out of an answer about the locals of the method they stand in. */
    void hideNewLocals(MethodNode method, LocalVariableNode[] locals) {
        OpenedMethod opened = this.opened.get(method);
        if (opened != null)
            opened.hideNewLocals(locals);
    }

    /** Everything about a method and its class that an injector can change, to go back to. */
    private static final class Snapshot {
        private final ClassNode owner;
        private final Target target;
        private final List<MethodNode> methods;
        private final MethodState state;
        private final Map<InjectionNode, AbstractInsnNode> nodes = new IdentityHashMap<>();

        Snapshot(ClassNode owner, Target target) {
            this.owner = owner;
            this.target = target;
            this.methods = List.copyOf(owner.methods);
            this.state = new MethodState(target.method);
            for (InjectionNode node : Internals.injectionNodes(target))
                this.nodes.put(node, node.getCurrentTarget());
        }

        void restore() {
            this.owner.methods.retainAll(this.methods);
            this.state.restore();
            Internals.injectionNodes(this.target).retainAll(this.nodes.keySet());
            this.nodes.forEach(InjectionNode::replace);
            Internals.forgetLabels(this.target);
        }
    }

    /** What Mixin keeps to itself. */
    private static final class Internals {
        private static final Field INJECTORS = field(MixinTargetContext.class, "injectors");
        private static final Field MEMBERS = field(InjectorGroupInfo.class, "members");
        private static final Field INJECTION_NODES = field(Target.class, "injectionNodes");
        private static final Field START = field(Target.class, "start");
        private static final Field END = field(Target.class, "end");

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
        private static <T> T get(Field field, Object owner) {
            try {
                return (T) field.get(owner);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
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
            try {
                START.set(target, null);
                END.set(target, null);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /** The methods Mixin has looked at, by name and descriptor. */
        private static Map<String, Target> targets(ITargetClassContext context) {
            return get(field(context.getClass(), "targetMethods"), context);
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
    }
}
