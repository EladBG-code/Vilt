// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import xyz.bluspring.kilt.helpers.EventListeners;
import xyz.bluspring.kilt.util.KiltHelper;

/**
 * Lets a handler of Vilt have a way for the mixins of NeoForge mods.
 *
 * <p>A handler mostly calls Minecraft's method where NeoForge has its own, so that the changes of Fabric mods to that call
 * count. Where a mixin of a NeoForge mod changes NeoForge's call, that one has to be on the way that is really taken:</p>
 *
 * <pre>{@code
 * if (OpenHandler.isOpen())
 *     engine.render(lightTexture, camera, partialTick, frustum, type -> true);
 * else
 *     original.call(engine, lightTexture, camera, partialTick);
 * }</pre>
 *
 * <p>A handler that asks {@link KiltHelper#hasMethodOverride} whether a mod has its own version of NeoForge's method needs
 * nothing more: the answer is yes there as well. So it is for one that asks {@link EventListeners} whether a mod listens.</p>
 */
public final class OpenHandler {
    private static final String OWNER = OpenHandler.class.getName().replace('.', '/');
    private static final String HELPER = "xyz/bluspring/kilt/util/KiltHelper";
    private static final String LISTENERS = EventListeners.class.getName().replace('.', '/');

    private OpenHandler() {
    }

    /**
     * Whether the code of the handler stands open in the method because a mixin of a NeoForge mod found its place there.
     * {@link InlinedCall} writes the true answer into the code.
     */
    public static boolean isOpen() {
        return false;
    }

    /** Whether the code asks here if it should go NeoForge's way. */
    static boolean isQuestion(AbstractInsnNode insn) {
        if (insn instanceof MethodInsnNode call)
            return call.owner.equals(OWNER) && call.name.equals("isOpen") || call.owner.equals(LISTENERS) && call.name.equals("any")
                || call.owner.equals(HELPER) && call.name.startsWith("hasMethodOverride");

        // Most of the calls to hasMethodOverride, once the build has bound them.
        return insn instanceof InvokeDynamicInsnNode call && call.bsm.getOwner().equals(HELPER) && call.bsm.getName().startsWith("bindMethodOverride");
    }

    /** The answer yes, in the place of the question. */
    static InsnList answer(AbstractInsnNode question) {
        InsnList code = new InsnList();
        String desc = question instanceof MethodInsnNode call ? call.desc : ((InvokeDynamicInsnNode) question).desc;
        int values = Type.getArgumentTypes(desc).length + (question.getOpcode() == Opcodes.INVOKEVIRTUAL ? 1 : 0);
        for (int i = 0; i < values; i++)
            code.add(new InsnNode(Opcodes.POP));
        code.add(new InsnNode(Opcodes.ICONST_1));
        return code;
    }
}
