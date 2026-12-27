// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;
import org.spongepowered.asm.util.Bytecode;

/**
 * A call that has made place for the code of the method it calls. The caller does the same as before, and
 * {@link #undo} puts the call back.
 *
 * <p>The code gets local variables of its own, behind those of the caller. The stack map frames of the called method
 * are left out, since Mixin writes every class with new ones.</p>
 */
final class InlinedCall {
    final MethodNode caller;
    final MethodInsnNode call;
    final MethodNode callee;

    /** The first and the last instruction of the code. Both only mark the place. */
    final LabelNode start = new LabelNode();
    final LabelNode end = new LabelNode();

    /** The local variables of the code: the callee's slot 0 is the caller's {@code firstSlot}. */
    final int firstSlot;
    final int endSlot;

    /** The calls in this code that made place in the same way. */
    final List<InlinedCall> inner = new ArrayList<>();

    private final Map<LabelNode, LabelNode> labels = new HashMap<>();
    private final List<TryCatchBlockNode> tryCatchBlocks = new ArrayList<>();
    private final List<LocalVariableNode> localVariables = new ArrayList<>();

    private InlinedCall(MethodNode caller, MethodInsnNode call, MethodNode callee, int slots) {
        this.caller = caller;
        this.call = call;
        this.callee = callee;
        this.firstSlot = caller.maxLocals;
        this.endSlot = this.firstSlot + slots;
    }

    /**
     * @param arguments writes the instructions that take the arguments of the call from the stack into the slots of the
     *                  callee's parameters, or null for a plain call of the callee
     * @param taken     how many values these take from the stack
     * @return null when the code can't stand in the caller, which is unchanged then
     */
    static @Nullable InlinedCall put(ClassNode owner, MethodNode caller, MethodInsnNode call, MethodNode callee, @Nullable ArgumentWriter arguments, int taken) {
        if ((callee.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_SYNCHRONIZED)) != 0 || !endsClean(owner, callee))
            return null;

        // A handler of an exception finds nothing on the stack, so what waits there below the arguments is kept in locals.
        List<Type> waiting = List.of();
        if (!callee.tryCatchBlocks.isEmpty()) {
            waiting = findWaiting(owner, caller, call, taken);
            if (waiting == null)
                return null;
        }

        Type result = Type.getReturnType(callee.desc);
        int slots = callee.maxLocals + (waiting.isEmpty() ? 0 : result.getSize() + waiting.stream().mapToInt(Type::getSize).sum());

        InlinedCall inlined = new InlinedCall(caller, call, callee, slots);
        InsnList code = inlined.copyCode(arguments == null ? InlinedCall::takeArguments : arguments, result, waiting);
        inlined.copyTables();

        caller.instructions.insertBefore(call, code);
        caller.instructions.remove(call);
        if (caller.tryCatchBlocks == null)
            caller.tryCatchBlocks = new ArrayList<>();
        if (caller.localVariables == null)
            caller.localVariables = new ArrayList<>();
        // The code comes before the blocks that are around it, since the first block that fits is taken.
        caller.tryCatchBlocks.addAll(0, inlined.tryCatchBlocks);
        caller.localVariables.addAll(inlined.localVariables);
        caller.maxLocals += slots;
        caller.maxStack += callee.maxStack + 2;
        return inlined;
    }

    /** Puts the call back in the place of the code. */
    void undo() {
        InsnList code = this.caller.instructions;
        code.insertBefore(this.start, this.call);
        for (AbstractInsnNode insn = this.start; ; ) {
            AbstractInsnNode next = insn.getNext();
            code.remove(insn);
            if (insn == this.end)
                break;
            insn = next;
        }
        this.removeTables();
    }

    private void removeTables() {
        this.caller.tryCatchBlocks.removeAll(this.tryCatchBlocks);
        this.caller.localVariables.removeAll(this.localVariables);
        for (InlinedCall call : this.inner)
            call.removeTables();
    }

    private InsnList copyCode(ArgumentWriter arguments, Type result, List<Type> waiting) {
        InsnList code = new InsnList();
        code.add(this.start);
        arguments.write(this, code);

        int resultSlot = this.firstSlot + this.callee.maxLocals;
        int waitingSlot = resultSlot + result.getSize();
        int slot = this.endSlot;
        for (int i = waiting.size() - 1; i >= 0; i--) {
            slot -= waiting.get(i).getSize();
            code.add(new VarInsnNode(waiting.get(i).getOpcode(Opcodes.ISTORE), slot));
        }

        for (AbstractInsnNode insn : this.callee.instructions) {
            if (insn instanceof LabelNode label)
                this.labels.put(label, new LabelNode());
        }

        LabelNode done = new LabelNode();
        for (AbstractInsnNode insn : this.callee.instructions) {
            if (insn instanceof FrameNode)
                continue;
            if (isReturn(insn)) {
                code.add(new JumpInsnNode(Opcodes.GOTO, done));
                continue;
            }
            if (insn instanceof MethodInsnNode question && OpenHandler.isQuestion(question)) {
                code.add(OpenHandler.answer(question));
                continue;
            }
            AbstractInsnNode copy = insn.clone(this.labels);
            if (copy instanceof VarInsnNode variable)
                variable.var += this.firstSlot;
            else if (copy instanceof IincInsnNode increment)
                increment.var += this.firstSlot;
            else if (copy instanceof MethodInsnNode call)
                AddedStatics.callClass(call);
            code.add(copy);
        }
        code.add(done);

        if (!waiting.isEmpty()) {
            if (result != Type.VOID_TYPE)
                code.add(new VarInsnNode(result.getOpcode(Opcodes.ISTORE), resultSlot));
            for (Type type : waiting) {
                code.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), waitingSlot));
                waitingSlot += type.getSize();
            }
            if (result != Type.VOID_TYPE)
                code.add(new VarInsnNode(result.getOpcode(Opcodes.ILOAD), resultSlot));
        }

        // An error after this point belongs to the caller's own line again.
        for (AbstractInsnNode insn = this.call; insn != null; insn = insn.getPrevious()) {
            if (insn instanceof LineNumberNode line) {
                LabelNode label = new LabelNode();
                code.add(label);
                code.add(new LineNumberNode(line.line, label));
                break;
            }
        }
        code.add(this.end);
        return code;
    }

    private void copyTables() {
        for (TryCatchBlockNode block : this.callee.tryCatchBlocks) {
            this.tryCatchBlocks.add(new TryCatchBlockNode(this.labels.get(block.start), this.labels.get(block.end),
                this.labels.get(block.handler), block.type));
        }

        // Mixin asks for the type of every local that is written, and would work it out for the whole method if it were missing.
        int slot = this.firstSlot;
        if (!Bytecode.isStatic(this.callee))
            this.localVariables.add(new LocalVariableNode("this", "Ljava/lang/Object;", null, this.start, this.end, slot++));
        int number = 0;
        for (Type argument : Type.getArgumentTypes(this.callee.desc)) {
            this.localVariables.add(new LocalVariableNode("arg" + number++, argument.getDescriptor(), null, this.start, this.end, slot));
            slot += argument.getSize();
        }
        if (this.callee.localVariables != null) {
            for (LocalVariableNode local : this.callee.localVariables) {
                if (this.firstSlot + local.index >= slot)
                    this.localVariables.add(new LocalVariableNode(local.name, local.desc, null,
                        this.labels.get(local.start), this.labels.get(local.end), this.firstSlot + local.index));
            }
        }
    }

    private static void takeArguments(InlinedCall inlined, InsnList code) {
        Type[] arguments = Type.getArgumentTypes(inlined.callee.desc);
        boolean isStatic = Bytecode.isStatic(inlined.callee);
        int slot = inlined.firstSlot + (isStatic ? 0 : 1);
        for (Type argument : arguments)
            slot += argument.getSize();
        for (int i = arguments.length - 1; i >= 0; i--) {
            slot -= arguments[i].getSize();
            code.add(new VarInsnNode(arguments[i].getOpcode(Opcodes.ISTORE), slot));
        }
        if (!isStatic)
            code.add(new VarInsnNode(Opcodes.ASTORE, inlined.firstSlot));
    }

    /** Whether nothing but the result is on the stack wherever the method returns, as with all code of javac. */
    private static boolean endsClean(ClassNode owner, MethodNode method) {
        try {
            Frame<BasicValue>[] frames = analyze(owner, method);
            int size = Type.getReturnType(method.desc) == Type.VOID_TYPE ? 0 : 1;
            int index = 0;
            for (AbstractInsnNode insn : method.instructions) {
                Frame<BasicValue> frame = frames[index++];
                if (insn.getOpcode() == Opcodes.RET || frame != null && isReturn(insn) && frame.getStackSize() != size)
                    return false;
            }
            return true;
        } catch (AnalyzerException e) {
            return false;
        }
    }

    /** The types of what is on the stack below the arguments of a call, or null when this can't be told. */
    private static @Nullable List<Type> findWaiting(ClassNode owner, MethodNode caller, MethodInsnNode call, int taken) {
        try {
            Frame<BasicValue> frame = analyze(owner, caller)[caller.instructions.indexOf(call)];
            if (frame == null)
                return null;
            List<Type> waiting = new ArrayList<>();
            for (int i = 0; i < frame.getStackSize() - taken; i++) {
                Type type = frame.getStack(i).getType();
                if (type == null)
                    return null;
                waiting.add(type);
            }
            return waiting;
        } catch (AnalyzerException e) {
            return null;
        }
    }

    /** What is on the stack and in the locals before each instruction. The sizes of the method only ever grow by this. */
    static Frame<BasicValue>[] analyze(ClassNode owner, MethodNode method) throws AnalyzerException {
        int maxLocals = method.maxLocals;
        int maxStack = method.maxStack;
        if (method.tryCatchBlocks == null) // MixinExtras makes such methods.
            method.tryCatchBlocks = new ArrayList<>();
        try {
            return new Analyzer<>(new BasicInterpreter()).analyzeAndComputeMaxs(owner.name, method);
        } finally {
            method.maxLocals = Math.max(maxLocals, method.maxLocals);
            method.maxStack = Math.max(maxStack, method.maxStack);
        }
    }

    static boolean isReturn(AbstractInsnNode insn) {
        return insn instanceof InsnNode && insn.getOpcode() >= Opcodes.IRETURN && insn.getOpcode() <= Opcodes.RETURN;
    }

    @FunctionalInterface
    interface ArgumentWriter {
        void write(InlinedCall inlined, InsnList code);
    }
}
