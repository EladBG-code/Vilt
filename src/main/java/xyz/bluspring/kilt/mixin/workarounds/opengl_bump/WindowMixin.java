// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.opengl_bump;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.Kilt;

@Mixin(Window.class)
public abstract class WindowMixin {
    /**
     * The versions of OpenGL that came after Minecraft's own 3.2, the newest first.
     */
    @Unique
    private static final int[][] kilt$NEWER_VERSIONS = {{4, 6}, {4, 5}, {4, 4}, {4, 3}, {4, 2}, {4, 1}, {4, 0}, {3, 3}};

    // NeoForge's window has the newest version that the computer has, and its mods use what they find there. So a mod that knows 4.6 also runs on
    // a Mac, which ends at 4.1. Asking for a version that isn't there gives no window at all, so ask for the ones below it too, as NeoForge does.
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"))
    private long kilt$openWithNewerVersion(int width, int height, CharSequence title, long monitor, long share, Operation<Long> original) {
        var wanted = Kilt.Companion.getLoader().getOpenGlVersion();

        if (wanted == null)
            return original.call(width, height, title, monitor, share);

        // Minecraft stops the game at the first error, so it doesn't hear of one while there is another version to ask for.
        var stopsTheGame = GLFW.glfwSetErrorCallback(null);

        try {
            for (var version : kilt$NEWER_VERSIONS) {
                if (version[0] > wanted.getFirst() || (version[0] == wanted.getFirst() && version[1] > wanted.getSecond()))
                    continue;

                kilt$askForVersion(version[0], version[1]);
                var window = original.call(width, height, title, monitor, share);

                if (window != MemoryUtil.NULL)
                    return window;

                Kilt.Companion.getLogger().info("A mod knows OpenGL {}.{}, but this computer doesn't have it: {}", version[0], version[1], kilt$lastError());
            }
        } finally {
            GLFW.glfwSetErrorCallback(stopsTheGame);
        }

        kilt$askForVersion(3, 2);
        return original.call(width, height, title, monitor, share);
    }

    @Unique
    private static void kilt$askForVersion(int major, int minor) {
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, major);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, minor);
    }

    @Unique
    private static String kilt$lastError() {
        try (var stack = MemoryStack.stackPush()) {
            var description = stack.callocPointer(1);
            GLFW.glfwGetError(description);

            return MemoryUtil.memUTF8Safe(description.get(0));
        }
    }
}
