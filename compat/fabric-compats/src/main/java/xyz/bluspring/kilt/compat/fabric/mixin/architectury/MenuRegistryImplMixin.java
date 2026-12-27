// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.architectury;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import dev.architectury.registry.menu.MenuRegistry;
import dev.architectury.registry.menu.fabric.MenuRegistryImpl;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import xyz.bluspring.kilt.compat.fabric.architectury.KiltArchitecturyApiCompat;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

@IfModLoaded("architectury")
@Pseudo
@Mixin(MenuRegistryImpl.class)
public abstract class MenuRegistryImplMixin {
    // On NeoForge this does nothing after the event, and some mods that have registered their screens there call it later all the same.
    @WrapMethod(method = "registerScreenFactory")
    private static <H extends AbstractContainerMenu, S extends Screen & MenuAccess<H>> void kilt$registerInEvent(MenuType<? extends H> type, MenuRegistry.ScreenFactory<H, S> factory, Operation<Void> original) {
        if (!KiltArchitecturyApiCompat.inEventOfNeoForgeMod(RegisterMenuScreensEvent.class, event -> event.register(type, factory::create))) {
            original.call(type, factory);
        }
    }
}
