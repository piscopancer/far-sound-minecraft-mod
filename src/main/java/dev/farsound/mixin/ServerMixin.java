package dev.farsound.mixin;

import dev.farsound.Acoustics;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ServerMixin {
    // Match the vanilla explosion broadcast boundary, without sending block updates.
    @Inject(method="explode", at=@At("RETURN"))
    private void farSound$blast(Entity source, DamageSource damage, ExplosionDamageCalculator calc,
            double x, double y, double z, float radius, boolean fire, Level.ExplosionInteraction interaction,
            ParticleOptions small, ParticleOptions large, Holder<SoundEvent> sound, CallbackInfoReturnable<Explosion> ci) {
        dev.farsound.Horizon.blast((ServerLevel)(Object)this,x,y,z,sound);
    }

    @WrapOperation(method={
        "playSeededSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
        "playSeededSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V"
    },require=2,at=@At(value="INVOKE",
        target="Lnet/minecraft/sounds/SoundEvent;getRange(F)F"))
    private float farSound$range(SoundEvent sound,float volume,Operation<Float> original) {
        float existing=original.call(sound,volume);
        boolean fixed=((SoundEventAccess)(Object)sound).farSound$fixedRange();
        return Acoustics.broadcastRange(existing,volume,fixed);
    }
}
