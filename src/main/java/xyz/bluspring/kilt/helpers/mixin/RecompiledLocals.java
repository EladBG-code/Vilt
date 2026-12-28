// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraftforge.srgutils.IMappingFile;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.throwables.MixinError;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.util.Bytecode;
import org.spongepowered.asm.util.Locals;
import xyz.bluspring.kilt.loader.remap.KiltRemapper;

/**
 * Lets the mixins of NeoForge mods find the local variables that they find in NeoForge's own Minecraft.
 *
 * <p>Mixin learns which locals a place in a method has from the stack map frames. NeoForge ships every class it
 * patches as javac compiled it again, with frames that list each local in scope. The frames of Mojang's jar leave out
 * a local that is not read any more, so a mixin that asks for the second boolean of a method may find only one, and
 * the game stops with "Unable to find matching local".</p>
 *
 * <p>So for these mixins, and only in the classes that NeoForge recompiles, Mixin is asked once more with the frames
 * that javac would have written ({@link JavacFrames}). Its first answer stays wherever the second is not known to be
 * better, see {@link #merge}. The mixins of Fabric mods are written for Mojang's jar and are not touched.</p>
 */
public final class RecompiledLocals {
    /**
     * The Fabric Mixin compatibility version of NeoForge mods. For Mixin this is 0.14.0 like any number up to the next
     * version it knows, and here it tells which mod's mixin is asking.
     */
    public static final int COMPATIBILITY = FabricUtil.COMPATIBILITY_0_14_0 + 1;

    /** Mixin can't see the classes of mods, so {@code LocalsTransform} takes the function from Fabric Loader's object share. */
    public static final String SHARE_KEY = "kilt:recompiled_locals";

    private static final Logger LOGGER = LoggerFactory.getLogger("Vilt Locals");

    /**
     * The classes NeoForge recompiles, and by method (its name and descriptor) the types whose locals stand in another
     * order there, or with a minus before them the types that have no locals there. All in Mojang's names.
     */
    private static final Map<String, Map<String, Set<String>>> CLASSES = readClasses();

    private static final String REMOVED = "-";

    private RecompiledLocals() {
    }

    /** Has to run before the first mixin of a NeoForge mod is applied. */
    public static void install() {
        Function<Object[], LocalVariableNode[]> find = arguments ->
            find((LocalVariableNode[]) arguments[0], (ClassNode) arguments[1], (MethodNode) arguments[2], (AbstractInsnNode) arguments[3]);
        FabricLoader.getInstance().getObjectShare().put(SHARE_KEY, find);
    }

    private static Map<String, Map<String, Set<String>>> readClasses() {
        Map<String, Map<String, Set<String>>> classes = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
            RecompiledLocals.class.getResourceAsStream("/recompiled_locals.txt"), StandardCharsets.UTF_8))) {
            Map<String, Set<String>> methods = null;
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] parts = line.trim().split("\t");
                if (parts[0].equals("c"))
                    classes.put(parts[1], methods = new HashMap<>());
                else if (parts[0].equals("m"))
                    methods.put(parts[1] + parts[2], Set.of(Arrays.copyOfRange(parts, 3, parts.length)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return classes;
    }

    /**
     * @param plain what Mixin found by itself
     * @return the locals before the instruction, by slot, as {@link Locals#getLocalsAt} gives them
     */
    private static LocalVariableNode[] find(LocalVariableNode[] plain, ClassNode owner, MethodNode method, AbstractInsnNode node) {
        LateInjectors.hideNewLocals(owner, method, node, plain);
        Map<String, Set<String>> methods = CLASSES.get(KiltRemapper.INSTANCE.unmapClass(owner.name));
        if (methods == null)
            return plain;

        try {
            Set<String> types = changedTypes(methods, owner, method);
            hideRemovedLocals(plain, method, types);
            LocalVariableNode[] recompiled = findRecompiled(owner, method, node);
            if (recompiled == null)
                return plain;
            LateInjectors.hideNewLocals(owner, method, node, recompiled);
            hideRemovedLocals(recompiled, method, types);

            LocalVariableNode[] merged = merge(plain, recompiled, method, types);
            if (LOGGER.isDebugEnabled() && !describe(plain).equals(describe(merged)))
                LOGGER.debug("{}.{}{} at instruction {}: {} instead of {}", owner.name, method.name, method.desc,
                    method.instructions.indexOf(node), describe(merged), describe(plain));
            return merged;
        } catch (RuntimeException | MixinError e) {
            // Without this answer, Mixin does what it does without Vilt.
            LOGGER.warn("Failed to work out the recompiled locals of {}.{}{}", owner.name, method.name, method.desc, e);
            return plain;
        }
    }

    /** The types that the table has for a method, in the names the game runs with. */
    private static Set<String> changedTypes(Map<String, Set<String>> methods, ClassNode owner, MethodNode method) {
        if (methods.isEmpty())
            return Set.of();

        String descriptor = KiltRemapper.INSTANCE.remapDescriptor(method.desc, true);
        Set<String> types = new HashSet<>();
        for (String type : methods.getOrDefault(mojangName(owner, method) + descriptor, Set.of())) {
            boolean isRemoved = type.startsWith(REMOVED);
            types.add((isRemoved ? REMOVED : "") + KiltRemapper.INSTANCE.remapDescriptor(isRemoved ? type.substring(1) : type));
        }
        return types;
    }

    /** Takes out the locals that NeoForge's patch removed. A mixin that takes the locals in a row would get them for others. */
    private static void hideRemovedLocals(LocalVariableNode[] locals, MethodNode method, Set<String> types) {
        for (int slot = Bytecode.getFirstNonArgLocalIndex(method); slot < locals.length; slot++) {
            if (locals[slot] != null && types.contains(REMOVED + locals[slot].desc) && method.localVariables.contains(locals[slot]))
                locals[slot] = null;
        }
    }

    /** The name that Mojang gave a method of the game. */
    static String mojangName(ClassNode owner, MethodNode method) {
        // In a development environment the game runs with Mojang's names, and this mapping doesn't know its classes.
        IMappingFile.IClass mapping = KiltRemapper.INSTANCE.getIntermediaryMojMapping().getClass(owner.name);
        return mapping == null ? method.name : mapping.remapMethod(method.name, method.desc);
    }

    /** Mixin's answer for the same method with the frames of javac, or null when it has none that can be exchanged. */
    private static LocalVariableNode[] findRecompiled(ClassNode owner, MethodNode method, AbstractInsnNode node) {
        List<FrameNode> frames = new ArrayList<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof FrameNode frame) {
                if (frame.type != Opcodes.F_NEW && frame.type != Opcodes.F_FULL)
                    return null;
                frames.add(frame);
            }
        }
        if (frames.isEmpty())
            return null;

        List<List<Object>> javacLocals = new ArrayList<>();
        for (FrameNode frame : frames)
            javacLocals.add(JavacFrames.locals(owner, method, frame));

        // Both the method and what Mixin knows about it have javac's frames for the length of one question.
        List<ClassInfo.FrameData> frameData = ClassInfo.forName(owner.name).findMethod(method, method.access | ClassInfo.INCLUDE_INITIALISERS).getFrames();
        List<ClassInfo.FrameData> originalData = List.copyOf(frameData);
        List<List<Object>> originalLocals = new ArrayList<>();
        try {
            frameData.clear();
            frameData.addAll(JavacFrames.describe(owner, method, frames, javacLocals));
            for (int i = 0; i < frames.size(); i++) {
                originalLocals.add(frames.get(i).local);
                frames.get(i).local = javacLocals.get(i);
            }
            return Locals.getLocalsAt(owner, method, node, FabricUtil.COMPATIBILITY_0_14_0);
        } finally {
            for (int i = 0; i < originalLocals.size(); i++)
                frames.get(i).local = originalLocals.get(i);
            frameData.clear();
            frameData.addAll(originalData);
        }
    }

    /**
     * Takes the recompiled answer type by type, since mixins count the locals of one type. The plain answer stays for
     * a type of which it shows more locals, so that no local is lost, and for a type whose locals NeoForge's patch put
     * in another order, where the count would lead to another local.
     */
    private static LocalVariableNode[] merge(LocalVariableNode[] plain, LocalVariableNode[] recompiled, MethodNode method, Set<String> reorderedTypes) {
        // Locals that javac made for its own use have no name in the method, and Mixin may show one longer than it
        // should. Such a local must not hide a named one, nor become a second local of a type that had one.
        for (int slot = Bytecode.getFirstNonArgLocalIndex(method); slot < recompiled.length; slot++) {
            LocalVariableNode local = recompiled[slot];
            if (local == null || method.localVariables.contains(local))
                continue;
            if (plain[slot] != null && method.localVariables.contains(plain[slot]))
                recompiled[slot] = plain[slot];
            else if (plain[slot] == null && count(plain, local.desc) > 0)
                recompiled[slot] = null;
        }

        LocalVariableNode[] merged = new LocalVariableNode[plain.length];
        for (int slot = 0; slot < merged.length; slot++) {
            if (recompiled[slot] != null && isRecompiledBetter(plain, recompiled, recompiled[slot].desc, reorderedTypes))
                merged[slot] = recompiled[slot];
            else if (plain[slot] != null && !isRecompiledBetter(plain, recompiled, plain[slot].desc, reorderedTypes))
                merged[slot] = plain[slot];
        }
        return merged;
    }

    private static boolean isRecompiledBetter(LocalVariableNode[] plain, LocalVariableNode[] recompiled, String type, Set<String> reorderedTypes) {
        return !reorderedTypes.contains(type) && count(recompiled, type) >= count(plain, type);
    }

    private static int count(LocalVariableNode[] locals, String type) {
        int count = 0;
        for (LocalVariableNode local : locals) {
            if (local != null && local.desc.equals(type))
                count++;
        }
        return count;
    }

    private static String describe(LocalVariableNode[] locals) {
        List<String> names = new ArrayList<>();
        for (int slot = 0; slot < locals.length; slot++) {
            if (locals[slot] != null)
                names.add(slot + " " + locals[slot].name + " " + locals[slot].desc);
        }
        return names.toString();
    }
}
