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
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import com.llamalad7.mixinextras.utils.MixinInternals;
import net.fabricmc.loader.api.FabricLoader;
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
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.injection.struct.InjectionInfo;
import org.spongepowered.asm.mixin.injection.struct.InjectionNodes.InjectionNode;
import org.spongepowered.asm.mixin.injection.struct.InjectorGroupInfo;
import org.spongepowered.asm.mixin.injection.struct.Target;
import org.spongepowered.asm.mixin.refmap.IMixinContext;
import org.spongepowered.asm.mixin.throwables.MixinError;
import org.spongepowered.asm.mixin.transformer.MixinTargetContext;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;
import xyz.bluspring.kilt.loader.remap.KiltRemapper;

/**
 * Finds the places that the mixins of NeoForge mods want in NeoForge's own code.
 *
 * <p>NeoForge patches Minecraft, and many of its mods change what these patches do: they aim at a call that only
 * NeoForge's version of a method has. In Vilt that call stands in a handler of one of Vilt's own mixins, so Mixin finds
 * nothing in the method and stops the game.</p>
 *
 * <p>So an injector that finds nothing waits here until all other mixins have changed the class. Then the code of Vilt's
 * handlers is put into the method where it is called ({@link OpenedMethod}), which makes the method look like
 * NeoForge's, and the injector looks for its place again. The handlers that nobody needed are closed again.</p>
 *
 * <p>An injector that finds nothing even then is left out, and the log says so. The game goes on.</p>
 */
public final class LateInjectors implements IExtension {
    /** Mixin can't see the classes of mods, so {@code MixinTargetContextTransform} takes the function from Fabric Loader's object share. */
    public static final String SHARE_KEY = "kilt:injectors";

    private static final Logger LOGGER = LoggerFactory.getLogger("Vilt Mixins");

    private static final String OWN_CLASSES = "xyz.bluspring.kilt.";

    /** The names Mixin gives to handlers, such as {@code wrapOperation$zza000$mod$name}. */
    private static final Pattern HANDLER = Pattern.compile("[a-zA-Z]+\\$[a-z]{3}[0-9a-z]{3}\\$.+");

    /** The extensions of MixinExtras that apply what its injectors have put off until the end. */
    private static final List<String> MIXIN_EXTRAS_QUEUES = List.of("LateInjectionApplicatorExtension", "SugarPostProcessingExtension");

    private static final Map<ITargetClassContext, List<LateInjector>> WAITING = Collections.synchronizedMap(new IdentityHashMap<>());

    /** The methods in which handlers stand open right now. */
    private static final Map<MethodNode, OpenedMethod> OPENED = Collections.synchronizedMap(new IdentityHashMap<>());

    private LateInjectors() {
    }

    /** Has to run after MixinExtras has started, and before the first mixin of Vilt or of a NeoForge mod is applied. */
    public static void install() {
        BiFunction<Object, List<MethodNode>, List<MethodNode>> prepare = (mixin, methods) -> prepare((MixinTargetContext) mixin, methods);
        FabricLoader.getInstance().getObjectShare().put(SHARE_KEY, prepare);
        MixinInternals.registerExtension(new LateInjectors(), true);
    }

    /**
     * Does for one mixin what Mixin's {@code prepareInjections} does, but for injectors that have to wait.
     *
     * @param methods the methods that the mixin adds to the class
     * @return the methods that are left for Mixin
     */
    private static List<MethodNode> prepare(MixinTargetContext mixin, List<MethodNode> methods) {
        boolean isOwn = isOwn(mixin.getClassRef().replace('/', '.'));
        if (!isOwn && FabricUtil.getCompatibility((IMixinContext) mixin) != RecompiledLocals.COMPATIBILITY)
            return methods;

        List<LateInjector> late = new ArrayList<>();
        List<InjectionInfo> injectors = Internals.injectors(mixin);
        for (MethodNode method : methods) {
            AnnotationNode annotation = InjectionInfo.getInjectorAnnotation(mixin.getMixin(), method);
            if (annotation == null)
                continue;

            LateInjector injector = new LateInjector(mixin, method, annotation);
            injector.find();
            if (injector.found() >= Math.max(injector.required(), 1)) {
                injectors.add(injector.info);
                injector.finish();
            } else {
                late.add(injector);
            }
        }

        // Of a group that is content with what it found, nothing more is needed.
        late.removeIf(injector -> {
            InjectorGroupInfo group = injector.group();
            if (group == null || group.getMembers().isEmpty())
                return false;
            int found = group.getMembers().stream().mapToInt(LateInjectors::countPlaces).sum();
            if (found < group.getMinRequired()) {
                Internals.members(group).clear();
                return false;
            }
            injector.takeBack();
            injector.finish();
            return true;
        });

        if (isOwn) {
            for (LateInjector injector : late) {
                report(injector);
                injector.takeBack();
                injector.finish();
            }
        } else if (!late.isEmpty()) {
            // Until it is their turn nobody else should take them for injectors.
            for (LateInjector injector : late) {
                injector.takeBack();
                injector.finish();
            }
            WAITING.computeIfAbsent(mixin.getTarget(), context -> new ArrayList<>()).addAll(late);
        }
        return List.of();
    }

    private static int countPlaces(InjectionInfo info) {
        return info.isValid() ? MixinInternals.getTargets(info).values().stream().mapToInt(List::size).sum() : 0;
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
        List<LateInjector> injectors = WAITING.remove(context);
        if (injectors == null)
            return;

        applyQueues(context);
        Map<Target, Snapshot> untouched = new HashMap<>();
        try {
            apply(context, injectors, untouched);
        } catch (RuntimeException | MixinError e) {
            // Better without these changes than without the game.
            untouched.values().forEach(Snapshot::restore);
            injectors.forEach(injector -> injector.problem = e);
        } finally {
            OPENED.clear();
        }

        for (LateInjector injector : injectors) {
            if (injector.problem != null || !injector.isApplied) {
                report(injector);
                injector.takeBack();
            }
            injector.finish();
        }
    }

    @Override
    public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {
    }

    private static void applyQueues(ITargetClassContext context) {
        for (IExtension extension : MixinInternals.getExtensions().getActiveExtensions()) {
            if (MIXIN_EXTRAS_QUEUES.contains(extension.getClass().getSimpleName()))
                extension.postApply(context);
        }
    }

    private static void apply(ITargetClassContext context, List<LateInjector> injectors, Map<Target, Snapshot> untouched) {
        ClassNode owner = context.getClassNode();
        for (LateInjector injector : injectors)
            injector.find();
        open(owner, injectors, LateInjectors::isOwnHandler, untouched);

        // A handler of Vilt can be out of sight behind that of another mod, which wraps the same call.
        List<LateInjector> lost = injectors.stream().filter(injector -> injector.found() == 0).toList();
        if (!lost.isEmpty())
            open(owner, lost, method -> isOwnHandler(method) || isHandler(method), untouched);

        Set<AbstractInsnNode> needed = Collections.newSetFromMap(new IdentityHashMap<>());
        for (LateInjector injector : injectors) {
            for (List<InjectionNode> places : injector.places().values()) {
                // What another mod does in its own handler is not what NeoForge does there.
                places.removeIf(place -> OPENED.values().stream().anyMatch(method -> method.isIn(place.getCurrentTarget(), LateInjectors::isForeignHandler)));
                for (InjectionNode place : places)
                    needed.add(place.getCurrentTarget());
            }
        }
        OPENED.values().forEach(method -> method.closeUnless(needed));

        List<LateInjector> found = new ArrayList<>(injectors.stream().filter(injector -> injector.found() > 0).toList());
        found.sort(Comparator.<LateInjector>comparingInt(LateInjector::lateness).thenComparingInt(injector -> injector.info.getOrder()));
        Map<LateInjector, Set<Target>> changed = new HashMap<>();
        for (LateInjector injector : found)
            changed.put(injector, Set.copyOf(injector.places().keySet()));

        found.removeIf(injector -> !attempt(context, injector, injector.info::preInject));
        for (LateInjector injector : found) {
            injector.isApplied = attempt(context, injector, () -> {
                injector.info.inject();
                injector.info.postInject();
                applyQueues(context);
            });
        }

        for (Target target : untouched.keySet()) {
            try {
                check(owner, target.method);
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

    /** Opens the wanted handlers in the methods these injectors want to change, and has them look for their places again. */
    private static void open(ClassNode owner, List<LateInjector> injectors, Predicate<MethodNode> wanted, Map<Target, Snapshot> untouched) {
        for (LateInjector injector : injectors) {
            for (Target target : injector.targets()) {
                untouched.computeIfAbsent(target, method -> new Snapshot(owner, method));
                OPENED.computeIfAbsent(target.method, method -> new OpenedMethod(owner, method)).open(wanted);
            }
        }
        injectors.forEach(LateInjector::find);
    }

    /** Runs a step of an injector, and puts everything back if it fails. */
    private static boolean attempt(ITargetClassContext context, LateInjector injector, Runnable step) {
        List<Snapshot> before = injector.places().keySet().stream().map(target -> new Snapshot(context.getClassNode(), target)).toList();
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
        else if (isOwn(injector.mixin.getMixin().getClassName()))
            LOGGER.error("Vilt's own change {} to {} is left out, most likely because another mod changed the same code. NeoForge mods may miss it. {}", injector, target, problem);
        else
            LOGGER.error("The change {} to {} is left out, so something in that mod won't work. {}", injector, target, problem);
        LOGGER.debug("Why {} is left out", injector, injector.problem);
    }

    private static boolean isOwn(String className) {
        return className.startsWith(OWN_CLASSES);
    }

    /** Vilt's handlers and the helpers they call, but not the methods that NeoForge adds: calls of those are looked for. */
    private static boolean isOwnHandler(MethodNode method) {
        String mixin = mergedBy(method);
        return mixin != null && isOwn(mixin) && (method.name.startsWith("kilt$") || method.name.contains("$kilt$"));
    }

    private static boolean isHandler(MethodNode method) {
        return mergedBy(method) != null && HANDLER.matcher(method.name).matches();
    }

    private static boolean isForeignHandler(MethodNode method) {
        String mixin = mergedBy(method);
        return mixin != null && !isOwn(mixin);
    }

    private static String mergedBy(MethodNode method) {
        return Annotations.getValue(Annotations.getVisible(method, MixinMerged.class), "mixin");
    }

    /** Takes the locals of opened handlers out of an answer about the locals of the method they stand in. */
    static void hideNewLocals(MethodNode method, LocalVariableNode[] locals) {
        OpenedMethod opened = OPENED.get(method);
        if (opened != null)
            opened.hideNewLocals(locals);
    }

    /** Everything about a method and its class that an injector can change, to go back to. */
    private static final class Snapshot {
        private final ClassNode owner;
        private final Target target;
        private final List<MethodNode> methods;
        private final AbstractInsnNode[] instructions;
        private final List<?> tryCatchBlocks;
        private final List<LocalVariableNode> localVariables;
        private final int maxLocals;
        private final int maxStack;
        private final Map<InjectionNode, AbstractInsnNode> nodes = new IdentityHashMap<>();

        Snapshot(ClassNode owner, Target target) {
            MethodNode method = target.method;
            this.owner = owner;
            this.target = target;
            this.methods = List.copyOf(owner.methods);
            this.instructions = method.instructions.toArray();
            this.tryCatchBlocks = List.copyOf(method.tryCatchBlocks);
            this.localVariables = method.localVariables == null ? List.of() : List.copyOf(method.localVariables);
            this.maxLocals = method.maxLocals;
            this.maxStack = method.maxStack;
            for (InjectionNode node : Internals.injectionNodes(target))
                this.nodes.put(node, node.getCurrentTarget());
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        void restore() {
            MethodNode method = this.target.method;
            this.owner.methods.retainAll(this.methods);
            for (AbstractInsnNode insn : method.instructions.toArray())
                method.instructions.remove(insn);
            for (AbstractInsnNode insn : this.instructions)
                method.instructions.add(insn);
            method.tryCatchBlocks.clear();
            ((List) method.tryCatchBlocks).addAll(this.tryCatchBlocks);
            if (method.localVariables != null) {
                method.localVariables.clear();
                method.localVariables.addAll(this.localVariables);
            }
            method.maxLocals = this.maxLocals;
            method.maxStack = this.maxStack;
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
    }
}
