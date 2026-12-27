// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.regex.Pattern;

import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import org.spongepowered.asm.util.Annotations;

/**
 * NeoForge's code is in a class before the first mixin changes it. In Vilt it comes with a mixin too, one of its own or one
 * of Porting Lib, and a NeoForge mod's mixin can come before that. If the mod's takes a field or a method that only NeoForge
 * has for one of the class ({@code @Shadow} or {@code @Overwrite}), Mixin does not find it and stops the game. There, the
 * mixin that has it goes first.
 */
final class MixinOrder {
    /** In front of the names of methods that {@code @Implements} adds, or that a mixin calls something else for itself. */
    private static final Pattern PREFIX = Pattern.compile("^(kilt\\$[fij]|shadow)\\$");

    private MixinOrder() {
    }

    static void putNeoForgeFirst(ITargetClassContext context) {
        SortedSet<IMixinInfo> mixins = MixinFields.mixins(context);
        /* What the class does not have yet, with the lowest priority of the mixins that take it */
        Map<String, Integer> missing = new HashMap<>();
        for (IMixinInfo mixin : List.copyOf(mixins)) {
            if (FabricUtil.getCompatibility(mixin.getConfig()) == RecompiledLocals.COMPATIBILITY) {
                members(mixin.getClassNode(0), true).forEach(member -> missing.putIfAbsent(member, mixin.getPriority()));
                missing.keySet().removeAll(members(context.getClassNode(), false));
            } else if (!missing.isEmpty()) {
                members(mixin.getClassNode(0), false).stream()
                    .map(missing::get)
                    .filter(Objects::nonNull)
                    .min(Integer::compare)
                    .ifPresent(priority -> {
                        mixins.remove(mixin);
                        MixinFields.setPriority(mixin, priority - 1);
                        mixins.add(mixin);
                    });
            }
        }
    }

    /** The fields and methods that a class has, or the ones that a mixin takes for those of its target. */
    private static Set<String> members(ClassNode owner, boolean isTaken) {
        Set<String> members = new HashSet<>();
        for (FieldNode field : owner.fields) {
            if (isTaken(field) == isTaken)
                members.add(withoutPrefix(field.name) + ':' + field.desc);
        }
        for (MethodNode method : owner.methods) {
            if (isTaken(method) == isTaken)
                members.add(withoutPrefix(method.name) + method.desc);
        }
        return members;
    }

    private static boolean isTaken(FieldNode field) {
        return Annotations.getVisible(field, Shadow.class) != null;
    }

    private static boolean isTaken(MethodNode method) {
        return Annotations.getVisible(method, Shadow.class) != null || Annotations.getVisible(method, Overwrite.class) != null;
    }

    private static String withoutPrefix(String name) {
        return PREFIX.matcher(name).replaceFirst("");
    }
}
