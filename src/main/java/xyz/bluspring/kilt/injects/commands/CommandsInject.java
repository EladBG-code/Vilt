// TRACKED HASH: 9bcd5a80b0707b5a3fa5ef5bd41ac6501ade942b
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.commands;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.Util;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.server.command.CommandHelper;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.GameMethod;

import java.util.Map;

@Mixin(Commands.class)
public abstract class CommandsInject {
    @Shadow @Final private CommandDispatcher<CommandSourceStack> dispatcher;

    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    private void fillUsableCommands(CommandNode<CommandSourceStack> commands, CommandNode<SharedSuggestionProvider> copies, CommandSourceStack source, Map<CommandNode<CommandSourceStack>, CommandNode<SharedSuggestionProvider>> copied) {}

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/brigadier/CommandDispatcher;setConsumer(Lcom/mojang/brigadier/ResultConsumer;)V"))
    private void kilt$registerForgeCommands(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        EventHooks.onCommandRegister(this.dispatcher, selection, context);
    }

    @Inject(method = "performCommand", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/CommandSourceStack;getServer()Lnet/minecraft/server/MinecraftServer;", ordinal = 0), cancellable = true)
    private void kilt$callForgeCommandEvent(ParseResults<CommandSourceStack> parseResults, String command, CallbackInfo ci, @Local(argsOnly = true) LocalRef<ParseResults<CommandSourceStack>> parseResultsRef, @Local CommandSourceStack commandSourceStack) {
        CommandEvent event = new CommandEvent(parseResults);
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            if (event.getException() != null) {
                commandSourceStack.sendFailure(Component.literal(Util.describeError(event.getException())));
                LOGGER.error("'/{}' threw an exception", command, event.getException());
            }
            ci.cancel();
            return;
        }
        parseResultsRef.set(event.getParseResults());
    }

    // Kilt: A command that redirects to one that comes later, or to one that hangs on nothing, lost its redirect on the way
    //       to the client: Minecraft only finds the target among what it has copied so far. NeoForge's copy finds all.
    @WrapOperation(method = "sendCommands", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/Commands;fillUsableCommands(Lcom/mojang/brigadier/tree/CommandNode;Lcom/mojang/brigadier/tree/CommandNode;Lnet/minecraft/commands/CommandSourceStack;Ljava/util/Map;)V"))
    private void kilt$sendAllRedirects(Commands instance, CommandNode<CommandSourceStack> commands, CommandNode<SharedSuggestionProvider> copies, CommandSourceStack source, Map<CommandNode<CommandSourceStack>, CommandNode<SharedSuggestionProvider>> copied, Operation<Void> original) {
        if (GameMethod.isChanged()) {
            this.fillUsableCommands(commands, copies, source, copied);
            return;
        }

        CommandHelper.mergeCommandNode(commands, copies, copied, source, context -> 0, suggestions -> SuggestionProviders.safelySwap((SuggestionProvider<SharedSuggestionProvider>) (SuggestionProvider<?>) suggestions));
    }
}
