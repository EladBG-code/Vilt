// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.util.Bytecode;
import org.spongepowered.asm.util.Locals;

/**
 * Works out the stack map frames that javac would have written for a method of Mojang's jar.
 *
 * <p>A frame of javac lists every local that is in scope. In Mojang's jar, which went through another tool after
 * javac, a frame lists a local only as long as some later instruction still reads it.</p>
 */
final class JavacFrames {
    private JavacFrames() {
    }

    /** What a method starts with: {@code this} and the arguments. */
    static List<Object> initial(ClassNode owner, MethodNode method) {
        List<Object> locals = new ArrayList<>();
        if (!Bytecode.isStatic(method))
            locals.add(owner.name);
        for (Type argument : Type.getArgumentTypes(method.desc))
            locals.add(element(argument));
        return locals;
    }

    /**
     * The locals that javac would have listed in a frame: what the variable table has in scope there, on top of what
     * the frame lists itself. Only the frame knows the locals javac makes for its own use, such as a loop's iterator.
     *
     * @param frame an expanded frame of the method
     */
    static List<Object> locals(ClassNode owner, MethodNode method, FrameNode frame) {
        Object[] slots = new Object[method.maxLocals + 1];
        Arrays.fill(slots, Opcodes.TOP);
        place(frame.local, slots);

        boolean beforeSuper = slots[0] == Opcodes.UNINITIALIZED_THIS;
        place(initial(owner, method), slots);
        if (beforeSuper)
            slots[0] = Opcodes.UNINITIALIZED_THIS;

        InsnList code = method.instructions;
        int position = code.indexOf(frame);
        int firstLocal = Bytecode.getFirstNonArgLocalIndex(method);
        for (LocalVariableNode local : method.localVariables) {
            // Mixin's own entries are for the locals that other mixins added.
            if (local.index < firstLocal || local instanceof Locals.SyntheticLocalVariableNode)
                continue;
            if (code.indexOf(local.start) <= position && position < code.indexOf(local.end))
                slots[local.index] = element(Type.getType(local.desc));
        }

        int size = slots.length;
        while (size > 0 && slots[size - 1] == Opcodes.TOP)
            size--;

        List<Object> locals = new ArrayList<>();
        for (int slot = 0; slot < size; slot += size(slots[slot]))
            locals.add(slots[slot]);
        return locals;
    }

    private static void place(List<Object> locals, Object[] slots) {
        int slot = 0;
        for (Object local : locals) {
            slots[slot] = local;
            slot += size(local);
        }
    }

    private static int size(Object element) {
        return element == Opcodes.LONG || element == Opcodes.DOUBLE ? 2 : 1;
    }

    private static Object element(Type type) {
        return switch (type.getSort()) {
            case Type.BOOLEAN, Type.BYTE, Type.CHAR, Type.SHORT, Type.INT -> Opcodes.INTEGER;
            case Type.FLOAT -> Opcodes.FLOAT;
            case Type.LONG -> Opcodes.LONG;
            case Type.DOUBLE -> Opcodes.DOUBLE;
            default -> type.getInternalName();
        };
    }

    /** A frame as a class file holds it, where it tells only what changed since the one before. Mixin reads that too. */
    static FrameNode compress(List<Object> before, List<Object> now, FrameNode frame) {
        int stack = frame.stack == null ? 0 : frame.stack.size();
        int added = now.size() - before.size();
        int common = Math.min(before.size(), now.size());

        if (before.subList(0, common).equals(now.subList(0, common))) {
            if (added == 0 && stack == 0)
                return new FrameNode(Opcodes.F_SAME, 0, null, 0, null);
            if (added == 0 && stack == 1)
                return new FrameNode(Opcodes.F_SAME1, 0, null, 1, frame.stack.toArray());
            if (added > 0 && added < 4 && stack == 0)
                return new FrameNode(Opcodes.F_APPEND, added, now.subList(common, now.size()).toArray(), 0, null);
            if (added < 0 && added > -4 && stack == 0)
                return new FrameNode(Opcodes.F_CHOP, -added, null, 0, null);
        }
        return new FrameNode(Opcodes.F_FULL, now.size(), now.toArray(), stack, stack == 0 ? new Object[0] : frame.stack.toArray());
    }
}
