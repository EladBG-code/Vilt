// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The access transformer of a mod can also open what NeoForge added to one of Minecraft's classes. In Vilt a mixin adds
 * those members, long after Fabric opened Minecraft's own, so they are opened here, when all mixins have changed the class.
 */
public final class AddedMembers implements IExtension {
    private static final Map<String, Set<String>> TO_OPEN = new ConcurrentHashMap<>();

    /** @param member A field's name, or a method's name and descriptor, or "*" for all fields and "*()" for all methods. */
    public static void open(String className, String member) {
        TO_OPEN.computeIfAbsent(className, name -> ConcurrentHashMap.newKeySet()).add(member);
    }

    @Override
    public void export(MixinEnvironment environment, String name, boolean force, ClassNode owner) {
        var members = TO_OPEN.get(owner.name);
        if (members == null || (owner.access & Opcodes.ACC_INTERFACE) != 0)
            return;

        for (FieldNode field : owner.fields) {
            if (members.contains(field.name) || members.contains("*"))
                field.access = open(field.access);
        }

        for (MethodNode method : owner.methods) {
            if (members.contains(method.name + method.desc) || (members.contains("*()") && !method.name.equals("<clinit>")))
                method.access = open(method.access);
        }
    }

    private static int open(int access) {
        return access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED | Opcodes.ACC_FINAL) | Opcodes.ACC_PUBLIC;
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
