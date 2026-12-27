// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.util.Annotations;
import org.spongepowered.asm.util.Bytecode;
import org.spongepowered.asm.util.Constants;
import org.spongepowered.asm.util.Locals;

/**
 * A method of the game that NeoForge gave more parameters.
 *
 * <p>In NeoForge the code is in the version with more parameters, and Minecraft's version only calls that one. In Vilt
 * it is the other way round: the code stays in Minecraft's version, where Fabric mods change it, and NeoForge's version,
 * which a mixin of Vilt adds, puts the additional arguments somewhere and calls Minecraft's.</p>
 *
 * <p>That is not enough for a mixin of a NeoForge mod that changes NeoForge's version. It wants to find the code there,
 * with all parameters, and its change is meant for every call, also of Minecraft's version. So for such a mixin the
 * two change places ({@link #move}), after all other mixins have done their work in Minecraft's version.</p>
 */
final class MovedMethod {
    /** The method that stands for NeoForge's constructor in the code of a {@link Forwarder}. */
    static final String CONSTRUCTOR = "kilt$this";

    private static final Logger LOGGER = LoggerFactory.getLogger("Vilt Mixins");

    final ClassNode owner;
    /** Minecraft's version. */
    final MethodNode plain;
    /** NeoForge's version. */
    final MethodNode extended;
    /** How Minecraft's version calls NeoForge's. */
    final MethodNode forwarder;

    /** Whether NeoForge's class has NeoForge's version before Minecraft's, or only that one. */
    private final boolean isFirst;
    /** The name of NeoForge's version in the running game. */
    private final String extendedName;
    private boolean isMoved;

    private MovedMethod(ClassNode owner, MethodNode plain, MethodNode extended, MethodNode forwarder, boolean isFirst) {
        this.owner = owner;
        this.plain = plain;
        this.extended = extended;
        this.forwarder = forwarder;
        this.isFirst = isFirst;
        this.extendedName = extended.name;
    }

    /** The methods of this class for which Vilt knows how the one version leads to the other. */
    static List<MovedMethod> findAll(ClassNode owner) {
        List<MovedMethod> found = new ArrayList<>();
        for (MethodNode forwarder : owner.methods) {
            AnnotationNode annotation = Annotations.getVisible(forwarder, Forwarder.class);
            if (annotation == null)
                continue;

            MethodInsnNode call = findForwardingCall(owner, forwarder);
            MethodNode extended = call == null ? null : Bytecode.findMethod(owner, call.name.equals(CONSTRUCTOR) ? Constants.CTOR : call.name, call.desc);
            String name = Annotations.getValue(annotation, "value");
            MethodNode plain = extended == null ? null : findPlain(owner, extended, forwarder, name == null ? extended.name : name);
            if (plain != null)
                found.add(new MovedMethod(owner, plain, extended, forwarder, Annotations.getValue(annotation, "first", Boolean.FALSE)));
            else
                LOGGER.error("{} in {} doesn't lead from Minecraft's version of a method to NeoForge's", forwarder.name, owner.name);
        }
        return found;
    }

    private static @Nullable MethodInsnNode findForwardingCall(ClassNode owner, MethodNode forwarder) {
        MethodInsnNode found = null;
        for (AbstractInsnNode insn : forwarder.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner.name) && (call.name.equals(CONSTRUCTOR) || !call.name.contains("kilt$")))
                found = call;
        }
        return found;
    }

    private static @Nullable MethodNode findPlain(ClassNode owner, MethodNode extended, MethodNode forwarder, String name) {
        for (MethodNode method : owner.methods) {
            if (method != extended && method != forwarder && method.desc.equals(forwarder.desc)
                && Bytecode.isStatic(method) == Bytecode.isStatic(forwarder) && RecompiledLocals.mojangName(owner, method).equals(name))
                return method;
        }
        return null;
    }

    /** Whether a mixin of a mod wrote NeoForge's version anew. Then Minecraft's has to lead there as well. */
    boolean isOverwritten() {
        String mixin = ChangedClass.mergedBy(this.extended);
        return mixin != null && !ChangedClass.isOwn(mixin);
    }

    /**
     * Whether an injector gives a name without parameters that means NeoForge's version. The mod was converted, and there
     * such a name became the one of Minecraft's version, which NeoForge's doesn't have in the running game.
     */
    boolean isMeantBy(LateInjector injector) {
        return this.isFirst && !this.plain.name.equals(this.extendedName) && injector.givesOnlyName(this.plain.name);
    }

    /** Gives NeoForge's version the name of Minecraft's in the running game, or takes it away again. */
    void takePlainName(boolean isOn) {
        this.extended.name = isOn ? this.plain.name : this.extendedName;
    }

    /** Puts NeoForge's version where it is in NeoForge's class, or behind Minecraft's version again. */
    void putFirst(boolean isOn) {
        if (!this.isFirst)
            return;
        this.owner.methods.remove(this.extended);
        this.owner.methods.add(this.owner.methods.indexOf(this.plain) + (isOn ? 0 : 1), this.extended);
    }

    /**
     * Puts the code of Minecraft's version into NeoForge's, and has Minecraft's version call that one.
     *
     * @return whether it is so now. If something goes wrong both stay as they are.
     */
    boolean move() {
        if (this.isMoved)
            return true;

        MethodState plainState = new MethodState(this.plain);
        MethodState extendedState = new MethodState(this.extended);
        List<ClassInfo.FrameData> plainFrames = frameData(this.owner, this.plain);
        List<ClassInfo.FrameData> extendedFrames = frameData(this.owner, this.extended);
        List<ClassInfo.FrameData> plainFramesBefore = List.copyOf(plainFrames);
        List<ClassInfo.FrameData> extendedFramesBefore = List.copyOf(extendedFrames);
        try {
            for (MethodNode method : List.of(this.plain, this.extended, this.forwarder))
                JavacFrames.expand(this.owner, method);

            MethodInsnNode call = this.findCall();
            if (call != null)
                new Move(call).run();
            // Without that call NeoForge's version has code of its own, and Minecraft's only has to lead there.
            this.forward();
            for (MethodNode method : List.of(this.plain, this.extended)) {
                new Analyzer<>(new BasicVerifier()).analyzeAndComputeMaxs(this.owner.name, method);
                Internals.forgetLocals(this.owner, method);
            }
            updateFrameData(this.owner, this.plain, plainFrames);
            updateFrameData(this.owner, this.extended, extendedFrames);
            this.isMoved = true;
        } catch (RuntimeException | AnalyzerException e) {
            plainState.restore();
            extendedState.restore();
            replace(plainFrames, plainFramesBefore);
            replace(extendedFrames, extendedFramesBefore);
            LOGGER.error("Failed to put the code of {}.{}{} into NeoForge's version of that method", this.owner.name, this.plain.name, this.plain.desc, e);
        }
        return this.isMoved;
    }

    /** The one call of Minecraft's version in NeoForge's. */
    private @Nullable MethodInsnNode findCall() {
        MethodInsnNode found = null;
        for (AbstractInsnNode insn : this.extended.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(this.owner.name) && call.name.equals(this.plain.name) && call.desc.equals(this.plain.desc)) {
                if (found != null)
                    throw new IllegalStateException("It is called more than once there");
                found = call;
            }
        }
        return found;
    }

    /** Gives Minecraft's version the code that calls NeoForge's. */
    private void forward() {
        Map<LabelNode, LabelNode> labels = copyLabels(this.forwarder);
        InsnList code = MethodState.clear(this.plain);
        for (AbstractInsnNode insn : this.forwarder.instructions) {
            AbstractInsnNode copy = insn.clone(labels);
            if (copy instanceof MethodInsnNode call && call.name.equals(CONSTRUCTOR) && call.owner.equals(this.owner.name))
                copy = new MethodInsnNode(Opcodes.INVOKESPECIAL, call.owner, Constants.CTOR, call.desc, false);
            code.add(copy);
        }
        for (TryCatchBlockNode block : this.forwarder.tryCatchBlocks)
            this.plain.tryCatchBlocks.add(copy(block, labels));
        if (this.forwarder.localVariables != null) {
            for (LocalVariableNode local : this.forwarder.localVariables)
                this.plain.localVariables.add(copy(local, labels, local.index));
        }
        this.plain.maxLocals = this.forwarder.maxLocals;
        this.plain.maxStack = this.forwarder.maxStack;
    }

    /** What Mixin knows about the frames of a method. It has not heard of the constructors that Vilt adds. */
    private static List<ClassInfo.FrameData> frameData(ClassNode owner, MethodNode method) {
        ClassInfo info = ClassInfo.forName(owner.name);
        ClassInfo.Method known = info.findMethod(method, method.access | ClassInfo.INCLUDE_INITIALISERS);
        if (known == null || known.getFrames() == null) {
            Set<ClassInfo.Method> methods = Internals.methods(info, method);
            methods.remove(known);
            known = info.new Method(method);
            methods.add(known);
        }
        return known.getFrames();
    }

    private static void updateFrameData(ClassNode owner, MethodNode method, List<ClassInfo.FrameData> frameData) {
        List<FrameNode> frames = new ArrayList<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof FrameNode frame)
                frames.add(frame);
        }
        replace(frameData, JavacFrames.describe(owner, method, frames, frames.stream().map(frame -> frame.local).toList()));
    }

    private static <T> void replace(List<T> list, Collection<T> content) {
        list.clear();
        list.addAll(content);
    }

    private static Map<LabelNode, LabelNode> copyLabels(MethodNode method) {
        Map<LabelNode, LabelNode> labels = new HashMap<>();
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof LabelNode label)
                labels.put(label, new LabelNode());
        }
        return labels;
    }

    private static TryCatchBlockNode copy(TryCatchBlockNode block, Map<LabelNode, LabelNode> labels) {
        return new TryCatchBlockNode(labels.get(block.start), labels.get(block.end), labels.get(block.handler), block.type);
    }

    private static LocalVariableNode copy(LocalVariableNode local, Map<LabelNode, LabelNode> labels, int slot) {
        LabelNode start = labels.get(local.start);
        LabelNode end = labels.get(local.end);
        // Mixin leaves out the locals that other mixins added, which it knows by this class.
        return local instanceof Locals.SyntheticLocalVariableNode
            ? new Locals.SyntheticLocalVariableNode(local.name, local.desc, local.signature, start, end, slot)
            : new LocalVariableNode(local.name, local.desc, local.signature, start, end, slot);
    }

    /**
     * Puts the code of Minecraft's version into the place of its call in NeoForge's version.
     *
     * <p>The parameters are NeoForge's. Behind them come the locals of Minecraft's version, so that every one has the
     * slot it has in NeoForge. What NeoForge's version has besides, as Vilt wrote it, comes last and is hidden from
     * mixins.</p>
     */
    private final class Move {
        private final MethodInsnNode call;
        private final MethodNode plain = MovedMethod.this.plain;
        private final MethodNode extended = MovedMethod.this.extended;
        private final int plainParameters = Bytecode.getFirstNonArgLocalIndex(this.plain);
        private final int extendedParameters = Bytecode.getFirstNonArgLocalIndex(this.extended);
        private final Map<LabelNode, LabelNode> plainLabels = copyLabels(this.plain);
        private final Map<LabelNode, LabelNode> extendedLabels = copyLabels(this.extended);

        /** Where the parameters of Minecraft's version are in NeoForge's, by slot. */
        private final int[] parameters = new int[this.plainParameters];
        /** The first slot that mixins don't get to see. */
        private final int hiddenSlots = this.extendedParameters + this.plain.maxLocals - this.plainParameters;
        private int ownSlots = this.hiddenSlots;
        /** The hidden slots with the types of what is in them. */
        private final Map<Integer, String> hidden = new TreeMap<>();

        Move(MethodInsnNode call) {
            this.call = call;
        }

        void run() throws AnalyzerException {
            InsnList arguments = this.placeArguments();
            List<AbstractInsnNode> tail = this.findTail();

            InsnList code = new InsnList();
            LabelNode start = new LabelNode();
            LabelNode rest = new LabelNode();
            LabelNode end = new LabelNode();
            code.add(start);
            for (AbstractInsnNode insn = this.extended.instructions.getFirst(); insn != this.call; insn = insn.getNext())
                code.add(this.copyOwn(insn, this.extendedLabels));
            code.add(arguments);
            if (!this.hidden.isEmpty())
                code.add(this.forgetSlots());
            this.copyCode(code, tail, rest);
            code.add(end);

            // The code comes before the blocks that are around it, since the first block that fits is taken.
            List<TryCatchBlockNode> blocks = new ArrayList<>();
            for (TryCatchBlockNode block : this.plain.tryCatchBlocks)
                blocks.add(copy(block, this.plainLabels));
            InsnList own = this.extended.instructions;
            for (TryCatchBlockNode block : this.extended.tryCatchBlocks) {
                blocks.add(copy(block, this.extendedLabels));
                if (own.indexOf(block.start) < own.indexOf(this.call) && own.indexOf(this.call) < own.indexOf(block.end))
                    blocks.add(new TryCatchBlockNode(rest, end, this.extendedLabels.get(block.handler), block.type));
            }

            // Java refuses a class with a block around nothing.
            blocks.removeIf(block -> isEmpty(block.start, block.end));

            List<LocalVariableNode> locals = this.copyLocals(start, end);
            int maxStack = this.extended.maxStack + this.plain.maxStack + 2;
            int maxLocals = this.ownSlots + Math.max(0, this.extended.maxLocals - this.extendedParameters);

            MethodState.clear(this.extended).add(code);
            this.extended.tryCatchBlocks = blocks;
            this.extended.localVariables = locals;
            this.extended.maxLocals = maxLocals;
            this.extended.maxStack = maxStack;
        }

        private static boolean isEmpty(LabelNode start, LabelNode end) {
            for (AbstractInsnNode insn = start; insn != null && insn != end; insn = insn.getNext()) {
                if (insn.getOpcode() >= 0)
                    return false;
            }
            return true;
        }

        /** Finds a place for each parameter, and writes the code that takes the arguments from the stack. */
        private InsnList placeArguments() throws AnalyzerException {
            Frame<SourceValue>[] frames = new Analyzer<>(new SourceInterpreter()).analyzeAndComputeMaxs(MovedMethod.this.owner.name, this.extended);
            Frame<SourceValue> frame = frames[this.extended.instructions.indexOf(this.call)];
            Type[] types = Type.getArgumentTypes(this.plain.desc);
            int first = Bytecode.isStatic(this.plain) ? 0 : 1;
            if (frame == null || frame.getStackSize() != types.length + first)
                throw new IllegalStateException("Something else is on the stack where it is called");

            Set<Integer> stored = new HashSet<>();
            for (AbstractInsnNode insn : this.extended.instructions) {
                if (insn instanceof VarInsnNode variable && variable.getOpcode() >= Opcodes.ISTORE)
                    stored.add(variable.var);
                else if (insn instanceof IincInsnNode increment)
                    stored.add(increment.var);
            }

            // An argument that is just a parameter handed on stays where it is.
            InsnList stores = new InsnList();
            int slot = first;
            for (int i = 0; i < types.length; i++) {
                VarInsnNode load = this.findLoad(frame.getStack(first + i), types[i], stored);
                AbstractInsnNode take;
                if (load != null) {
                    this.parameters[slot] = load.var;
                    take = new InsnNode(types[i].getSize() == 2 ? Opcodes.POP2 : Opcodes.POP);
                } else {
                    this.parameters[slot] = this.ownSlots;
                    this.hidden.put(this.ownSlots, types[i].getDescriptor());
                    take = new VarInsnNode(types[i].getOpcode(Opcodes.ISTORE), this.ownSlots);
                    this.ownSlots += types[i].getSize();
                }
                stores.insert(take);
                slot += types[i].getSize();
            }
            if (first == 1)
                stores.add(new InsnNode(Opcodes.POP));

            // Where all are, the loads would only be in the way of a mixin that counts them.
            if (this.ownSlots == this.hiddenSlots && this.removeLoads(types.length + first))
                return new InsnList();
            return stores;
        }

        private @Nullable VarInsnNode findLoad(SourceValue value, Type type, Set<Integer> stored) {
            if (value.insns.size() == 1 && value.insns.iterator().next() instanceof VarInsnNode load
                && load.getOpcode() == type.getOpcode(Opcodes.ILOAD) && load.var < this.extendedParameters && !stored.contains(load.var)
                && type.equals(this.parameterType(load.var)))
                return load;
            return null;
        }

        private @Nullable Type parameterType(int wanted) {
            int slot = Bytecode.isStatic(this.extended) ? 0 : 1;
            for (Type type : Type.getArgumentTypes(this.extended.desc)) {
                if (slot == wanted)
                    return type;
                slot += type.getSize();
            }
            return null;
        }

        /** Takes the loads of the arguments out of the copy, if they stand right before the call. */
        private boolean removeLoads(int count) {
            List<AbstractInsnNode> loads = new ArrayList<>();
            for (AbstractInsnNode insn = this.call.getPrevious(); insn != null && loads.size() < count; insn = insn.getPrevious()) {
                if (insn instanceof VarInsnNode load && load.getOpcode() <= Opcodes.ALOAD)
                    loads.add(insn);
                else if (insn.getOpcode() >= 0)
                    return false;
            }
            if (loads.size() < count)
                return false;
            // Only the copy goes without them: these are put back with everything else if the move fails.
            loads.forEach(this.extended.instructions::remove);
            return true;
        }

        /** The code after the call, if it goes straight to a return. Every return of Minecraft's version gets a copy. */
        private @Nullable List<AbstractInsnNode> findTail() {
            List<AbstractInsnNode> tail = new ArrayList<>();
            for (AbstractInsnNode insn = this.call.getNext(); insn != null; insn = insn.getNext()) {
                if (insn instanceof FrameNode || insn instanceof JumpInsnNode || insn instanceof TableSwitchInsnNode
                    || insn instanceof LookupSwitchInsnNode || insn.getOpcode() == Opcodes.ATHROW)
                    return null;
                tail.add(insn);
                if (InlinedCall.isReturn(insn))
                    return this.shorten(tail);
            }
            return null;
        }

        /**
         * A result that is only put aside until the return can wait on the stack. Mixin works out the locals of a place
         * from all code before it, so a store of a local that is not NeoForge's would lead it astray.
         */
        private List<AbstractInsnNode> shorten(List<AbstractInsnNode> tail) {
            List<AbstractInsnNode> code = tail.stream().filter(insn -> insn.getOpcode() >= 0).toList();
            if (code.size() < 3 || !(code.getFirst() instanceof VarInsnNode store) || store.getOpcode() < Opcodes.ISTORE
                || !(code.get(code.size() - 2) instanceof VarInsnNode load) || load.getOpcode() > Opcodes.ALOAD || load.var != store.var)
                return tail;
            for (AbstractInsnNode insn : code) {
                if (insn != store && insn != load && insn instanceof VarInsnNode variable && variable.var == store.var)
                    return tail;
            }
            return tail.stream().filter(insn -> insn != store && insn != load).toList();
        }

        /** Copies the code of Minecraft's version, and in the place of its last return all that follows the call. */
        private void copyCode(InsnList code, @Nullable List<AbstractInsnNode> tail, LabelNode rest) {
            AbstractInsnNode lastReturn = this.plain.instructions.getLast();
            while (lastReturn != null && !InlinedCall.isReturn(lastReturn))
                lastReturn = lastReturn.getPrevious();
            if (lastReturn == null)
                throw new IllegalStateException("It never returns");

            LabelNode done = new LabelNode();
            for (AbstractInsnNode insn : this.plain.instructions) {
                if (insn == lastReturn) {
                    code.add(done);
                    for (AbstractInsnNode own = this.call.getNext(); own != null; own = own.getNext())
                        code.add(this.copyOwn(own, this.extendedLabels));
                    code.add(rest);
                } else if (InlinedCall.isReturn(insn)) {
                    if (tail == null)
                        code.add(new JumpInsnNode(Opcodes.GOTO, done));
                    else
                        this.copyTail(code, tail);
                } else if (insn instanceof FrameNode frame) {
                    code.add(this.copyFrame(frame));
                } else {
                    AbstractInsnNode copy = insn.clone(this.plainLabels);
                    if (copy instanceof VarInsnNode variable)
                        variable.var = this.placeOf(variable.var);
                    else if (copy instanceof IincInsnNode increment)
                        increment.var = this.placeOf(increment.var);
                    code.add(copy);
                }
            }
        }

        private void copyTail(InsnList code, List<AbstractInsnNode> tail) {
            Map<LabelNode, LabelNode> labels = new HashMap<>();
            for (AbstractInsnNode insn : tail) {
                if (insn instanceof LabelNode label)
                    labels.put(label, new LabelNode());
            }
            for (AbstractInsnNode insn : tail) {
                if (!(insn instanceof LineNumberNode))
                    code.add(this.copyOwn(insn, labels));
            }
        }

        /**
         * Once Mixin has seen a store it shows whatever was in the slots up to that one, until a frame tells all. So
         * after a store to one of the last slots there has to be such a frame.
         */
        private FrameNode forgetSlots() {
            Object[] locals = JavacFrames.initial(MovedMethod.this.owner, this.extended).toArray();
            return new FrameNode(Opcodes.F_FULL, locals.length, locals, 0, new Object[0]);
        }

        /** The slot in NeoForge's version for one of Minecraft's version. */
        private int placeOf(int slot) {
            return slot < this.plainParameters ? this.parameters[slot] : slot - this.plainParameters + this.extendedParameters;
        }

        /** Copies an instruction that NeoForge's version had already. Its locals go behind all others. */
        private AbstractInsnNode copyOwn(AbstractInsnNode insn, Map<LabelNode, LabelNode> labels) {
            if (insn instanceof FrameNode frame) {
                FrameNode copy = (FrameNode) frame.clone(labels);
                copy.local = JavacFrames.initial(MovedMethod.this.owner, this.extended);
                return copy;
            }

            AbstractInsnNode copy = insn.clone(labels);
            if (copy instanceof VarInsnNode variable && variable.var >= this.extendedParameters) {
                variable.var += this.ownSlots - this.extendedParameters;
                Type type = switch (variable.getOpcode()) {
                    case Opcodes.ILOAD, Opcodes.ISTORE -> Type.INT_TYPE;
                    case Opcodes.LLOAD, Opcodes.LSTORE -> Type.LONG_TYPE;
                    case Opcodes.FLOAD, Opcodes.FSTORE -> Type.FLOAT_TYPE;
                    case Opcodes.DLOAD, Opcodes.DSTORE -> Type.DOUBLE_TYPE;
                    default -> Type.getType(Object.class);
                };
                this.hidden.put(variable.var, type.getDescriptor());
            } else if (copy instanceof IincInsnNode increment && increment.var >= this.extendedParameters) {
                increment.var += this.ownSlots - this.extendedParameters;
            }
            return copy;
        }

        private FrameNode copyFrame(FrameNode frame) {
            Object[] before = new Object[this.plain.maxLocals + 1];
            Arrays.fill(before, Opcodes.TOP);
            JavacFrames.place(frame.local, before);

            Object[] slots = new Object[this.hiddenSlots + 1];
            Arrays.fill(slots, Opcodes.TOP);
            JavacFrames.place(JavacFrames.initial(MovedMethod.this.owner, this.extended), slots);
            for (int slot = 0; slot < this.plain.maxLocals; slot += JavacFrames.size(before[slot])) {
                int place = this.placeOf(slot);
                if (place < this.hiddenSlots)
                    slots[place] = before[slot] instanceof LabelNode label ? this.plainLabels.get(label) : before[slot];
            }

            FrameNode copy = (FrameNode) frame.clone(this.plainLabels);
            copy.local = JavacFrames.list(slots);
            return copy;
        }

        private List<LocalVariableNode> copyLocals(LabelNode start, LabelNode end) {
            List<LocalVariableNode> locals = new ArrayList<>();
            boolean[] named = new boolean[this.extendedParameters];
            if (this.extended.localVariables != null) {
                for (LocalVariableNode local : this.extended.localVariables) {
                    if (local.index < this.extendedParameters) {
                        locals.add(new LocalVariableNode(local.name, local.desc, local.signature, start, end, local.index));
                        named[local.index] = true;
                    }
                }
            }
            int slot = 0;
            if (!Bytecode.isStatic(this.extended)) {
                if (!named[slot])
                    locals.add(new LocalVariableNode("this", Type.getObjectType(MovedMethod.this.owner.name).getDescriptor(), null, start, end, slot));
                slot++;
            }
            for (Type type : Type.getArgumentTypes(this.extended.desc)) {
                if (!named[slot])
                    locals.add(new LocalVariableNode("arg" + slot, type.getDescriptor(), null, start, end, slot));
                slot += type.getSize();
            }

            if (this.plain.localVariables != null) {
                for (LocalVariableNode local : this.plain.localVariables) {
                    if (local.index >= this.plainParameters)
                        locals.add(copy(local, this.plainLabels, this.placeOf(local.index)));
                }
            }
            this.hidden.forEach((hiddenSlot, type) ->
                locals.add(new Locals.SyntheticLocalVariableNode("kilt$" + hiddenSlot, type, null, start, end, hiddenSlot)));
            return locals;
        }
    }

    /** What Mixin keeps to itself. */
    private static final class Internals {
        private static final Field METHODS = field(ClassInfo.class, "methods");
        private static final Field INITIALISERS = field(ClassInfo.class, "initialisers");
        private static final Field LOCALS = field(Locals.class, "calculatedLocalVariables");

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
        private static <T> T get(Field field, @Nullable Object owner) {
            try {
                return (T) field.get(owner);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        static Set<ClassInfo.Method> methods(ClassInfo info, MethodNode method) {
            return get(method.name.startsWith("<") ? INITIALISERS : METHODS, info);
        }

        /** Mixin works out the locals without a name only once for each method. */
        static void forgetLocals(ClassNode owner, MethodNode method) {
            Map<String, List<LocalVariableNode>> locals = get(LOCALS, null);
            locals.remove(String.format("%s.%s%s", owner.name, method.name, method.desc));
        }
    }
}
