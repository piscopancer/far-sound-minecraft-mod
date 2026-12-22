package dev.farsound.mixin;

import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SoundEvent.class)
public interface SoundEventAccess {
    @Accessor("newSystem") boolean farSound$fixedRange();
}
