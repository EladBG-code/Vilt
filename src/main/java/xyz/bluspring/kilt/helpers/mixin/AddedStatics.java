// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.service.MixinService;
import org.spongepowered.asm.util.Annotations;
import org.spongepowered.asm.util.Bytecode;

/**
 * The static methods that NeoForge gave Minecraft's classes. The source of Vilt can't call them, since the compiler sees
 * Minecraft's class without them, so each stands in an interface as well: {@code EnchantmentHelperInjection} for
 * {@code EnchantmentHelper}. The mixins of NeoForge mods look for a call of the class.
 */
final class AddedStatics {
    private static final String INTERFACES = "xyz/bluspring/kilt/injections/";
    private static final String MIXINS = "xyz/bluspring/kilt/injects/";
    private static final Pattern END_OF_NAME = Pattern.compile("Injection(?=\\$|$)");

    /** The class that has a method, by the name and descriptor of the method, for each interface. */
    private static final Map<String, Map<String, String>> OWNERS = new ConcurrentHashMap<>();

    private AddedStatics() {
    }

    /** Lets a copied call of the interface call the class. */
    static void callClass(MethodInsnNode call) {
        if (call.getOpcode() != Opcodes.INVOKESTATIC || !call.owner.startsWith(INTERFACES))
            return;

        String owner = OWNERS.computeIfAbsent(call.owner, AddedStatics::readOwners).get(call.name + call.desc);
        if (owner != null) {
            call.owner = owner;
            call.itf = false;
        }
    }

    private static Map<String, String> readOwners(String injection) {
        String mixin = MIXINS + END_OF_NAME.matcher(injection.substring(INTERFACES.length())).replaceAll("Inject");
        Map<String, String> owners = new HashMap<>();
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(mixin, false, ClassReader.SKIP_CODE);
            AnnotationNode annotation = Annotations.getInvisible(node, Mixin.class);
            List<Type> targets = Annotations.getValue(annotation, "value", true);
            if (targets.size() == 1) {
                for (MethodNode method : node.methods) {
                    if (Bytecode.isStatic(method) && Annotations.getVisible(method, CreateStatic.class) != null)
                        owners.put(method.name + method.desc, targets.getFirst().getInternalName());
                }
            }
        } catch (Exception e) {
            // Not every interface has a mixin of the same name.
        }
        return owners;
    }
}
