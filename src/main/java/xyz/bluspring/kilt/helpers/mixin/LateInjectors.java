// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

import com.llamalad7.mixinextras.utils.MixinInternals;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ObjectShare;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.injection.struct.InjectionInfo;
import org.spongepowered.asm.mixin.refmap.IMixinContext;
import org.spongepowered.asm.mixin.transformer.MixinTargetContext;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

/**
 * Finds the places that the mixins of NeoForge mods want in NeoForge's own code.
 *
 * <p>NeoForge patches Minecraft, and many of its mods change what these patches do: they aim at a call that only
 * NeoForge's version of a method has. In Vilt that call stands in a handler of one of Vilt's own mixins, so Mixin finds
 * nothing in the method and stops the game.</p>
 *
 * <p>So an injector that finds nothing, or that can't be applied to what it found, waits until all other mixins have
 * changed the class. Then the code gets the form it has in NeoForge: where NeoForge gave a method more parameters, the
 * code moves into that version ({@link MovedMethod}), and the code of Vilt's handlers is put into the method where it is
 * called ({@link OpenedMethod}). The injector looks for its place again, and what nobody needed is closed again.</p>
 *
 * <p>An injector that finds nothing even then is left out, and the log says so. The game goes on.</p>
 */
public final class LateInjectors implements IExtension {
    /** Mixin can't see the classes of mods, so {@code MixinTargetContextTransform} takes the functions from Fabric Loader's object share. */
    public static final String PREPARE_KEY = "kilt:prepare_injectors";
    public static final String RUN_KEY = "kilt:run_injector";

    private static final Map<ClassNode, ChangedClass> CLASSES = Collections.synchronizedMap(new IdentityHashMap<>());

    private LateInjectors() {
    }

    /** Has to run after MixinExtras has started, and before the first mixin of Vilt or of a NeoForge mod is applied. */
    public static void install() {
        BiFunction<Object, List<MethodNode>, List<MethodNode>> prepare = (mixin, methods) -> prepare((MixinTargetContext) mixin, methods);
        BiConsumer<Object, String> run = (info, step) -> run((InjectionInfo) info, step);
        ObjectShare share = FabricLoader.getInstance().getObjectShare();
        share.put(PREPARE_KEY, prepare);
        share.put(RUN_KEY, run);
        MixinInternals.registerExtension(new LateInjectors(), true);
    }

    /**
     * Does for one mixin what Mixin's {@code prepareInjections} does, but for injectors that have to wait.
     *
     * @param methods the methods that the mixin adds to the class
     * @return the methods that are left for Mixin
     */
    private static List<MethodNode> prepare(MixinTargetContext mixin, List<MethodNode> methods) {
        if (!ChangedClass.isOwn(mixin.getMixin().getClassName()) && FabricUtil.getCompatibility((IMixinContext) mixin) != RecompiledLocals.COMPATIBILITY)
            return methods;

        CLASSES.computeIfAbsent(mixin.getTargetClassNode(), node -> new ChangedClass(mixin.getTarget())).prepare(mixin, methods);
        return List.of();
    }

    /** Runs a step of an injector for Mixin, which would stop the game if it failed. */
    private static void run(InjectionInfo info, String name) {
        Runnable step = switch (name) {
            case "preInject" -> info::preInject;
            case "inject" -> info::inject;
            case "postInject" -> info::postInject;
            default -> throw new IllegalArgumentException(name);
        };
        ChangedClass owner = info.getMixin() instanceof MixinTargetContext mixin ? CLASSES.get(mixin.getTargetClassNode()) : null;
        if (owner == null)
            step.run();
        else
            owner.run(info, step);
    }

    @Override
    public boolean checkActive(MixinEnvironment environment) {
        return true;
    }

    @Override
    public void preApply(ITargetClassContext context) {
        MixinOrder.putNeoForgeFirst(context);
    }

    @Override
    public void postApply(ITargetClassContext context) {
        ChangedClass owner = CLASSES.get(context.getClassNode());
        if (owner == null)
            return;
        try {
            owner.finish();
        } finally {
            CLASSES.remove(context.getClassNode());
        }
    }

    @Override
    public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {
    }

    /** Takes the locals of opened handlers out of an answer about the locals of the method they stand in. */
    static void hideNewLocals(ClassNode owner, MethodNode method, LocalVariableNode[] locals) {
        ChangedClass changed = CLASSES.get(owner);
        if (changed != null)
            changed.hideNewLocals(method, locals);
    }
}
