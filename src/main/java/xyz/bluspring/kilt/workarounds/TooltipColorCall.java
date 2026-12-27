// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * NeoForge asks its mods for the colours of a tooltip in the middle of {@code GuiGraphics.renderTooltipInternal}, and
 * the mixins of some mods look for that very call there (Relics takes the colours for its own frame from it). A call
 * made from a mixin's handler is not in the method, so it's put into the method itself, before any mixin looks at it.
 * What it gives is kept by {@link xyz.bluspring.kilt.injections.client.gui.GuiGraphicsInjection#kilt$setTooltipColors},
 * for when the background is drawn right after.
 */
public final class TooltipColorCall {
    private static final String COLORS = "Lnet/neoforged/neoforge/client/event/RenderTooltipEvent$Color;";

    private TooltipColorCall() {}

    public static void addTo(ClassNode guiGraphics) {
        // The one place where the drawing of the background is handed over: this, x, y, width and height.
        var backgroundDesc = "(L" + guiGraphics.name + ";IIII)Ljava/lang/Runnable;";

        for (MethodNode method : guiGraphics.methods) {
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof InvokeDynamicInsnNode background && background.desc.equals(backgroundDesc)) {
                    addBefore(guiGraphics, method, background);
                    return;
                }
            }
        }
    }

    private static void addBefore(ClassNode guiGraphics, MethodNode method, InvokeDynamicInsnNode background) {
        // this (whose drawManaged gets it), this, x, y, width, height
        var loads = new VarInsnNode[6];
        AbstractInsnNode insn = background;

        for (int i = loads.length - 1; i >= 0; i--) {
            insn = insn.getPrevious();

            if (!(insn instanceof VarInsnNode load) || load.getOpcode() != (i < 2 ? Opcodes.ALOAD : Opcodes.ILOAD))
                return; // Another mod got here first. The colours are then asked for when the background is drawn.

            loads[i] = load;
        }

        var stack = minecraftClass("class_1799");
        var font = Type.getArgumentTypes(method.desc)[0].getDescriptor();

        var call = new InsnList();
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));

        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        call.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, guiGraphics.name, "kilt$getTooltipStack", "()" + stack, false));
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        call.add(new VarInsnNode(Opcodes.ILOAD, loads[2].var));
        call.add(new VarInsnNode(Opcodes.ILOAD, loads[3].var));
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        call.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, guiGraphics.name, "kilt$getTooltipFont", "()" + font, false));
        call.add(new VarInsnNode(Opcodes.ALOAD, 2)); // the lines of the tooltip
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/neoforged/neoforge/client/ClientHooks", "onRenderTooltipColor", "(" + stack + "L" + guiGraphics.name + ";II" + font + "Ljava/util/List;)" + COLORS, false));

        call.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, guiGraphics.name, "kilt$setTooltipColors", "(" + COLORS + ")V", false));

        method.instructions.insertBefore(loads[0], call);
        method.maxStack = Math.max(method.maxStack, 7);
    }

    private static String minecraftClass(String intermediary) {
        return "L" + FabricLoader.getInstance().getMappingResolver().mapClassName("intermediary", "net.minecraft." + intermediary).replace('.', '/') + ";";
    }
}
