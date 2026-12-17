package io.github.jumperonjava.imaginebook.mixin;

import io.github.jumperonjava.imaginebook.compat.BookCommand;
import io.github.jumperonjava.imaginebook.util.PageCommand;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Catches {@code /imaginebook} and {@code /ibook} before they are sent: they are handled on the client
 * ({@link BookCommand}) and never reach the server. Every other command passes untouched.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientCommandMixin {
    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void imaginebook$localCommand(String command, CallbackInfo ci) {
        if (!PageCommand.handles(command)) return;
        ci.cancel();
        BookCommand.run(command);
    }
}
