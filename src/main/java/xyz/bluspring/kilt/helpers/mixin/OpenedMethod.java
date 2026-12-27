// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.util.Bytecode;
import org.spongepowered.asm.util.Constants;

/**
 * A method of the game in which the handlers of other mixins stand open: their code is in the method itself, where it
 * was called. So it looks as if the code had been written there, which is where NeoForge's patches have it.
 *
 * <p>A handler of MixinExtras' {@code @WrapOperation} calls what it wraps through an {@code Operation}. That call is
 * opened too, so what the method called at first is in the method again.</p>
 */
final class OpenedMethod {
    private static final String OPERATION = "/injector/wrapoperation/Operation";
    private static final String LOCALS = "/sugar/ref/Local";
    private static final String LOCAL_REFERENCES = "/sugar/impl/ref/";
    private static final String OPERATION_CALL = "([Ljava/lang/Object;)Ljava/lang/Object;";

    /** The JIT compiles no method of more than 8000 bytes, and what isn't needed any more is closed again anyway. */
    private static final int MAX_INSTRUCTIONS = 60_000;
    private static final int MAX_DEPTH = 24;

    final ClassNode owner;
    final MethodNode method;

    private final List<MovedMethod> movedMethods;

    private final List<InlinedCall> calls = new ArrayList<>();
    private final Map<LabelNode, InlinedCall> starts = new HashMap<>();
    /** Where the operation in a slot comes from. */
    private final Map<Integer, Operation> operations = new HashMap<>();

    /** What a wrap may call: the method that MixinExtras made for it, and the slots with what that takes besides the array. */
    private record Operation(MethodNode method, List<VarInsnNode> bound) {
    }

    OpenedMethod(ClassNode owner, MethodNode method, List<MovedMethod> movedMethods) {
        this.owner = owner;
        this.method = method;
        this.movedMethods = movedMethods;
    }

    /** Opens the calls of the wanted methods of this class, and those in their code, and so on. */
    void open(Predicate<MethodNode> wanted) {
        Map<String, MethodNode> methods = new HashMap<>();
        for (MethodNode candidate : this.owner.methods)
            methods.putIfAbsent(candidate.name + candidate.desc, candidate);

        Deque<InlinedCall> around = new ArrayDeque<>();
        AbstractInsnNode insn = this.method.instructions.getFirst();
        while (insn != null) {
            if (insn instanceof LabelNode label) {
                InlinedCall starting = this.starts.get(label);
                if (starting != null)
                    around.push(starting);
                else if (!around.isEmpty() && around.peek().end == label)
                    around.pop();
            } else if (insn instanceof MethodInsnNode call && around.size() < MAX_DEPTH && this.method.instructions.size() < MAX_INSTRUCTIONS) {
                InlinedCall opened = this.open(call, methods, wanted, around);
                if (opened != null) {
                    this.starts.put(opened.start, opened);
                    (around.isEmpty() ? this.calls : around.peek().inner).add(opened);
                    insn = opened.start;
                    continue;
                }
            }
            insn = insn.getNext();
        }
    }

    private @Nullable InlinedCall open(MethodInsnNode call, Map<String, MethodNode> methods, Predicate<MethodNode> wanted, Deque<InlinedCall> around) {
        if (isOperationCall(call))
            return around.isEmpty() ? null : this.openOperation(call, around.peek());

        MethodNode called = call.owner.equals(this.owner.name) ? methods.get(call.name + call.desc) : null;
        MethodNode forwarder = called == null ? null : this.findForwarder(called);
        MethodNode callee = forwarder == null ? called : forwarder;
        if (callee == null || callee == this.method || forwarder == null && !wanted.test(callee) || around.stream().anyMatch(open -> open.callee == callee))
            return null;

        Type[] arguments = Type.getArgumentTypes(callee.desc);
        boolean isStatic = Bytecode.isStatic(callee);
        Operation operation = this.findOperation(call, arguments, methods);
        InlinedCall opened = InlinedCall.put(this.owner, this.method, call, callee, null, arguments.length + (isStatic ? 0 : 1));
        if (opened != null && operation != null) {
            int slot = opened.firstSlot + (isStatic ? 0 : 1);
            for (Type argument : arguments) {
                if (isOperation(argument))
                    this.operations.put(slot, operation);
                slot += argument.getSize();
            }
        }
        return opened;
    }

    /** Where Minecraft's version of a method is called, NeoForge calls its own version, and that call is looked for. */
    private @Nullable MethodNode findForwarder(MethodNode called) {
        for (MovedMethod moved : this.movedMethods) {
            if (moved.plain == called && !called.name.equals(Constants.CTOR) && this.method != called && this.method != moved.extended)
                return moved.forwarder;
        }
        return null;
    }

    /**
     * Opens the call of the original in a wrap's handler. On the stack are the operation and the array of arguments.
     */
    private @Nullable InlinedCall openOperation(MethodInsnNode call, InlinedCall handler) {
        Operation operation = null;
        Type[] arguments = Type.getArgumentTypes(handler.callee.desc);
        int slot = handler.firstSlot + (Bytecode.isStatic(handler.callee) ? 0 : 1);
        for (Type argument : arguments) {
            if (isOperation(argument)) {
                if (operation != null)
                    return null; // Two operations, and no telling which one is called.
                operation = this.operations.get(slot);
                if (operation == null || hasOtherOperations(handler.callee, slot - handler.firstSlot))
                    return null;
            }
            slot += argument.getSize();
        }
        if (operation == null)
            return null;

        List<VarInsnNode> bound = operation.bound;
        InlinedCall opened = InlinedCall.put(this.owner, this.method, call, operation.method, (inlined, code) -> {
            int target = inlined.firstSlot + bound.stream().mapToInt(load -> sizeOf(load)).sum();
            code.add(new VarInsnNode(Opcodes.ASTORE, target));
            code.add(new InsnNode(Opcodes.POP));
            target = inlined.firstSlot;
            for (VarInsnNode load : bound) {
                code.add(new VarInsnNode(load.getOpcode(), load.var));
                code.add(new VarInsnNode(load.getOpcode() + (Opcodes.ISTORE - Opcodes.ILOAD), target));
                target += sizeOf(load);
            }
        }, 2);
        if (opened == null)
            return null;

        // A wrap around another wrap hands on the operation of the inner one.
        int target = opened.firstSlot;
        for (VarInsnNode load : bound) {
            Operation inner = this.operations.get(load.var);
            if (inner != null)
                this.operations.put(target, inner);
            target += sizeOf(load);
        }
        return opened;
    }

    /** Finds out what the operation does that a call hands to a handler, if there is one. */
    private @Nullable Operation findOperation(MethodInsnNode call, Type[] arguments, Map<String, MethodNode> methods) {
        AbstractInsnNode insn = previousArgument(call);
        for (int i = arguments.length - 1; i >= 0 && insn != null; i--) {
            if (isOperation(arguments[i])) {
                if (insn instanceof InvokeDynamicInsnNode lambda)
                    return this.readOperation(lambda, methods);
                if (insn instanceof VarInsnNode load && load.getOpcode() == Opcodes.ALOAD)
                    return this.operations.get(load.var);
                return null;
            }
            insn = findLoad(insn);
            if (insn == null)
                return null;
            insn = previousArgument(insn);
        }
        return null;
    }

    /**
     * Mixin and MixinExtras load every argument that comes after the operation from a slot. There it can be a reference to
     * a local, and what that holds is the argument.
     */
    private static @Nullable AbstractInsnNode findLoad(AbstractInsnNode argument) {
        AbstractInsnNode insn = argument.getOpcode() == Opcodes.CHECKCAST ? previous(argument) : argument;
        if (insn instanceof MethodInsnNode get && get.name.equals("get") && get.owner.contains(LOCALS))
            insn = previous(insn);
        return insn instanceof VarInsnNode load && load.getOpcode() <= Opcodes.ALOAD ? load : null;
    }

    private @Nullable Operation readOperation(InvokeDynamicInsnNode lambda, Map<String, MethodNode> methods) {
        if (lambda.bsmArgs.length < 2 || !(lambda.bsmArgs[1] instanceof Handle handle) || !handle.getOwner().equals(this.owner.name))
            return null;
        MethodNode method = methods.get(handle.getName() + handle.getDesc());
        if (method == null || !method.name.startsWith("mixinextras$bridge$"))
            return null;

        Type[] captured = Type.getArgumentTypes(lambda.desc);
        List<VarInsnNode> bound = new ArrayList<>();
        AbstractInsnNode insn = lambda;
        for (int i = captured.length - 1; i >= 0; i--) {
            insn = previous(insn);
            if (!(insn instanceof VarInsnNode load) || load.getOpcode() != captured[i].getOpcode(Opcodes.ILOAD))
                return null;
            bound.add(0, load);
            if (isOperation(captured[i]) && !this.operations.containsKey(load.var)) {
                Operation inner = this.findStoredOperation(load, methods);
                if (inner != null)
                    this.operations.put(load.var, inner);
            }
        }
        return new Operation(method, bound);
    }

    /** An outer wrap takes the arguments of the inner one from the stack, its operation too, and keeps them in slots. */
    private @Nullable Operation findStoredOperation(VarInsnNode load, Map<String, MethodNode> methods) {
        boolean isStored = false;
        for (AbstractInsnNode insn = previous(load); insn != null && !(insn instanceof JumpInsnNode); insn = previous(insn)) {
            if (insn instanceof VarInsnNode store && store.getOpcode() == Opcodes.ASTORE && store.var == load.var)
                isStored = true;
            else if (isStored && insn instanceof InvokeDynamicInsnNode lambda && isOperation(Type.getReturnType(lambda.desc)))
                return this.readOperation(lambda, methods);
        }
        return null;
    }

    /** Whether some operation in a handler could be another one than its parameter. */
    private static boolean hasOtherOperations(MethodNode handler, int slot) {
        for (AbstractInsnNode insn : handler.instructions) {
            if (insn instanceof VarInsnNode store && store.getOpcode() == Opcodes.ASTORE && store.var == slot
                || insn instanceof InvokeDynamicInsnNode lambda && isOperation(Type.getReturnType(lambda.desc))
                || insn instanceof MethodInsnNode call && isOperation(Type.getReturnType(call.desc)))
                return true;
        }
        return false;
    }

    /**
     * What stands before an argument of a handler's call. In between MixinExtras prepares the references that hand the
     * locals of the method on: it stores a new one, or loads one and a local, and calls {@code init}.
     */
    private static @Nullable AbstractInsnNode previousArgument(AbstractInsnNode insn) {
        AbstractInsnNode previous = previous(insn);
        while (true) {
            if (previous instanceof MethodInsnNode init && init.name.equals("init") && init.owner.contains(LOCAL_REFERENCES)
                && previous(init) instanceof VarInsnNode local && previous(local) instanceof VarInsnNode reference)
                previous = previous(reference);
            else if (previous instanceof VarInsnNode store && store.getOpcode() == Opcodes.ASTORE
                && previous(store) instanceof MethodInsnNode init && init.name.equals(Constants.CTOR) && init.owner.contains(LOCAL_REFERENCES)
                && previous(init) instanceof InsnNode dup && previous(dup) instanceof TypeInsnNode reference)
                previous = previous(reference);
            else
                return previous;
        }
    }

    private static @Nullable AbstractInsnNode previous(AbstractInsnNode insn) {
        do {
            insn = insn.getPrevious();
        } while (insn != null && insn.getOpcode() < 0);
        return insn;
    }

    private static int sizeOf(VarInsnNode load) {
        return load.getOpcode() == Opcodes.LLOAD || load.getOpcode() == Opcodes.DLOAD ? 2 : 1;
    }

    private static boolean isOperation(Type type) {
        return type.getSort() == Type.OBJECT && type.getInternalName().endsWith(OPERATION);
    }

    private static boolean isOperationCall(MethodInsnNode call) {
        return call.getOpcode() == Opcodes.INVOKEINTERFACE && call.name.equals("call") && call.desc.equals(OPERATION_CALL) && call.owner.endsWith(OPERATION);
    }

    /** Closes every handler whose code holds none of these instructions. */
    void closeUnless(Set<AbstractInsnNode> needed) {
        Set<InlinedCall> kept = new HashSet<>();
        this.walk((insn, around) -> {
            if (needed.contains(insn))
                kept.addAll(around);
        });
        closeUnless(this.calls, kept);
    }

    private static void closeUnless(List<InlinedCall> calls, Set<InlinedCall> kept) {
        for (InlinedCall call : List.copyOf(calls)) {
            if (kept.contains(call)) {
                closeUnless(call.inner, kept);
            } else {
                call.undo();
                calls.remove(call);
            }
        }
    }

    /** Whether an instruction belongs to the code of such a method, and not to that of one in it. */
    boolean isIn(AbstractInsnNode wanted, Predicate<MethodNode> method) {
        boolean[] isIn = new boolean[1];
        this.walk((insn, around) -> {
            if (insn == wanted && !around.isEmpty() && method.test(around.peek().callee))
                isIn[0] = true;
        });
        return isIn[0];
    }

    /** Goes through all instructions, with the handlers around each, the innermost first. */
    private void walk(BiConsumer<AbstractInsnNode, Deque<InlinedCall>> visitor) {
        Deque<InlinedCall> around = new ArrayDeque<>();
        for (AbstractInsnNode insn : this.method.instructions) {
            if (insn instanceof LabelNode label && this.starts.containsKey(label))
                around.push(this.starts.get(label));
            visitor.accept(insn, around);
            if (!around.isEmpty() && around.peek().end == insn)
                around.pop();
        }
    }

    /** All that stand open, the outer ones before those in them. */
    List<InlinedCall> openCalls() {
        List<InlinedCall> all = new ArrayList<>(this.calls);
        for (int i = 0; i < all.size(); i++)
            all.addAll(all.get(i).inner);
        return all;
    }

    /**
     * Takes the locals of the handlers out of the answer to a question about the method's locals. One of a type that the
     * method itself has nowhere there can stay: NeoForge has it in the method, and a mixin that asks for it means that one.
     *
     * <p>The answer can still have a local of the method whose block has ended. In NeoForge's code another one would be in its
     * slot by now, but the locals of the handlers have slots of their own. So one of them that is in use comes before it.</p>
     */
    void hideNewLocals(LocalVariableNode[] locals, AbstractInsnNode place) {
        List<InlinedCall> open = this.openCalls();
        Map<String, Integer> best = new HashMap<>();
        for (boolean isInUse : new boolean[] {true, false}) {
            for (boolean isNew : new boolean[] {false, true}) {
                for (int slot = 0; slot < locals.length; slot++) {
                    if (locals[slot] != null && this.isInUse(locals[slot], place) == isInUse && isNewSlot(open, slot) == isNew)
                        best.putIfAbsent(locals[slot].desc, slot);
                }
            }
        }

        for (int slot = 0; slot < locals.length; slot++) {
            if (locals[slot] == null)
                continue;
            int bestSlot = best.get(locals[slot].desc);
            if (slot != bestSlot && (isNewSlot(open, slot) || isNewSlot(open, bestSlot)))
                locals[slot] = null;
        }
    }

    private boolean isInUse(LocalVariableNode local, AbstractInsnNode place) {
        if (local.start == null)
            return true; // Mixin gives no range for `this` and the parameters.
        InsnList code = this.method.instructions;
        return code.indexOf(local.start) <= code.indexOf(place) && code.indexOf(place) < code.indexOf(local.end);
    }

    private static boolean isNewSlot(List<InlinedCall> open, int slot) {
        return open.stream().anyMatch(call -> slot >= call.firstSlot && slot < call.endSlot);
    }
}
