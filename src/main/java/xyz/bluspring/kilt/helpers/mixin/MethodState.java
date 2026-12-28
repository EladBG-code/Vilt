// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LocalVariableAnnotationNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import xyz.bluspring.kilt.loader.asm.EnumExtensionLoader;

/**
 * The code of a method at one moment, to go back to. The method and its list of instructions stay the same objects,
 * since Mixin holds on to both.
 */
final class MethodState {
    private final MethodNode method;
    private final AbstractInsnNode[] instructions;
    private final @Nullable List<TryCatchBlockNode> tryCatchBlocks;
    private final @Nullable List<LocalVariableNode> localVariables;
    private final @Nullable List<LocalVariableAnnotationNode> visibleAnnotations;
    private final @Nullable List<LocalVariableAnnotationNode> invisibleAnnotations;
    private final int maxLocals;
    private final int maxStack;

    MethodState(MethodNode method) {
        EnumExtensionLoader.fixSize(method.instructions);
        this.method = method;
        this.instructions = method.instructions.toArray();
        this.tryCatchBlocks = copy(method.tryCatchBlocks);
        this.localVariables = copy(method.localVariables);
        this.visibleAnnotations = method.visibleLocalVariableAnnotations;
        this.invisibleAnnotations = method.invisibleLocalVariableAnnotations;
        this.maxLocals = method.maxLocals;
        this.maxStack = method.maxStack;
    }

    void restore() {
        InsnList code = clear(this.method);
        for (AbstractInsnNode insn : this.instructions)
            code.add(insn);
        this.method.tryCatchBlocks = copy(this.tryCatchBlocks);
        this.method.localVariables = copy(this.localVariables);
        this.method.visibleLocalVariableAnnotations = this.visibleAnnotations;
        this.method.invisibleLocalVariableAnnotations = this.invisibleAnnotations;
        this.method.maxLocals = this.maxLocals;
        this.method.maxStack = this.maxStack;
    }

    /** Takes all code out of a method. The instructions can stand in another place after this. */
    static InsnList clear(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray())
            method.instructions.remove(insn);
        method.tryCatchBlocks = new ArrayList<>();
        method.localVariables = new ArrayList<>();
        method.visibleLocalVariableAnnotations = null;
        method.invisibleLocalVariableAnnotations = null;
        return method.instructions;
    }

    private static <T> @Nullable List<T> copy(@Nullable List<T> list) {
        return list == null ? null : new ArrayList<>(list);
    }
}
