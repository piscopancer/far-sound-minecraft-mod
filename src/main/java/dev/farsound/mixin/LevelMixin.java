package dev.farsound.mixin;

import dev.farsound.Client;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ClientLevel.class)
abstract class LevelMixin {
    // Replace the built-in thunder delay when the shared propagation model is active.
    @ModifyVariable(method="playSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZJ)V",
        at=@At("HEAD"), argsOnly=true, ordinal=0)
    private boolean farSound$delay(boolean vanilla) {
        return vanilla && !(Client.active() && Client.delay.get());
    }
}
