package dev.farsound.mixin;

import java.util.*;
import dev.farsound.*;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
abstract class EngineMixin {
    // Sample one start per sound ID in ten client ticks, with a bounded set
    // even when a mod generates many distinct events in the same frame.
    @Unique private final Map<net.minecraft.resources.ResourceLocation,Integer> farSound$samples=new HashMap<>();
    @Unique private int farSound$traceTick;

    @Unique private boolean farSound$sample(net.minecraft.resources.ResourceLocation sound){
        return farSound$samples.size()<4 && farSound$samples.putIfAbsent(sound,farSound$traceTick)==null;
    }

    @Shadow @Final private Map<SoundInstance,ChannelAccess.ChannelHandle> instanceToChannel;
    @Shadow @Final private Map<SoundInstance,Integer> queuedSounds;
    @Shadow public abstract void playDelayed(SoundInstance sound, int ticks);
    @Shadow protected abstract float calculateVolume(SoundInstance sound);
    @Shadow protected abstract float calculatePitch(SoundInstance sound);
    @Unique private final Map<SoundInstance,Vec3> farSound$previous = new IdentityHashMap<>();
    @Unique private Vec3 farSound$ear;
    @Unique private double farSound$total;

    @Unique private Vec3 farSound$listener() {
        return ((SoundEngine)(Object)this).getListenerTransform().position();
    }
    @Unique private static Vec3 farSound$pos(SoundInstance s) {
        return new Vec3(s.getX(), s.getY(), s.getZ());
    }
    @Unique private static boolean farSound$world(SoundInstance s) {
        return s != null && !s.isRelative() && s.getAttenuation() == SoundInstance.Attenuation.LINEAR;
    }

    @Inject(method="play", at=@At("HEAD"), cancellable=true)
    private void farSound$travel(SoundInstance s, CallbackInfo ci) {
        if (!Client.active() || !Client.delay.get() || !farSound$world(s) || queuedSounds.containsKey(s)) return;
        int ticks = (int)Math.round(20*farSound$listener().distanceTo(farSound$pos(s))/Client.speed.get());
        if (ticks > 0) {
            playDelayed(s, Math.min(1200,ticks));
            ci.cancel();
        }
    }

    @Inject(method="play", at=@At(value="INVOKE",target="Lnet/minecraft/client/sounds/ChannelAccess$ChannelHandle;execute(Ljava/util/function/Consumer;)V",ordinal=0,shift=At.Shift.AFTER))
    private void farSound$start(SoundInstance s, CallbackInfo ci) {
        if (Client.active() && farSound$world(s)) {
            var handle = instanceToChannel.get(s);
            if(handle==null)return;
            var sound=s.getLocation();
            boolean continuous=s.getSource()==net.minecraft.sounds.SoundSource.RECORDS ||
                sound.equals(net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value().getLocation());
            Vec3 ear=farSound$listener();
            if(continuous || farSound$sample(sound)){
                Vec3 pos=farSound$pos(s);
                handle.execute(c->((Acoustics.Output)c).farSound$traceSound(sound,continuous,pos,ear));
            }
            farSound$update(s,handle,ear,Vec3.ZERO);
        }
    }

    @Inject(method="stopAll", at=@At("HEAD"))
    private void farSound$clear(CallbackInfo ci) {
        farSound$samples.clear();
        farSound$previous.clear();
        farSound$ear = null;
        farSound$total = 0;
    }

    @Inject(method="tickNonPaused", at=@At("TAIL"))
    private void farSound$tick(CallbackInfo ci) {
        farSound$traceTick++;
        if(!farSound$samples.isEmpty())farSound$samples.values().removeIf(t->farSound$traceTick-t>=10);
        Vec3 ear = farSound$listener();
        Vec3 velocity = farSound$ear == null ? Vec3.ZERO : ear.subtract(farSound$ear).scale(20);
        farSound$ear = ear;
        farSound$total = 0;
        if (Client.active() && Client.masking.get()>0) {
            for (var entry : instanceToChannel.entrySet()) {
                var sound = entry.getKey();
                if (farSound$world(sound) && !entry.getValue().isStopped()) {
                    double level = farSound$level(sound,farSound$pos(sound).distanceTo(ear));
                    farSound$total += level*level;
                }
            }
        }
        farSound$previous.keySet().retainAll(instanceToChannel.keySet());
        for (var entry : instanceToChannel.entrySet()) {
            var s = entry.getKey();
            if (farSound$world(s) && !entry.getValue().isStopped()) {
                if (Client.active()) farSound$update(s,entry.getValue(),ear,velocity);
                else if (farSound$previous.remove(s) != null) {
                    float gain = calculateVolume(s), pitch = calculatePitch(s);
                    float radius = Math.max(1,s.getVolume())*s.getSound().getAttenuationDistance();
                    entry.getValue().execute(c -> {
                        c.linearAttenuation(radius);
                        ((Acoustics.Output)c).farSound$reset();
                        c.setVolume(gain);
                        c.setPitch(pitch);
                    });
                }
            }
        }
    }

    @Unique private double farSound$level(SoundInstance s,double distance) {
        float base = Math.max(1,s.getSound().getAttenuationDistance())*Math.max(1,s.getVolume());
        double ref = Math.clamp(base/6,1,16);
        float range = Acoustics.range(base,Client.reach.get());
        return calculateVolume(s)*Acoustics.fade(distance,HorizonUI.range(range,s))*ref/Math.max(ref,distance);
    }

    @Unique private void farSound$update(SoundInstance s, ChannelAccess.ChannelHandle handle, Vec3 ear, Vec3 velocity) {
        Vec3 pos = farSound$pos(s), old = farSound$previous.put(s,pos);
        Vec3 axis = pos.subtract(ear).normalize();
        double source = old == null ? 0 : pos.subtract(old).dot(axis)*20;
        double ratio = Acoustics.shift(velocity.dot(axis),source,Client.speed.get(),Acoustics.doppler(Client.doppler.get()));
        float pitch = (float)(calculatePitch(s)*ratio);
        float power = Math.max(1,s.getVolume());
        float base = Math.max(1,s.getSound().getAttenuationDistance())*power;
        float range = Acoustics.range(base,Client.reach.get());
        float radius = (float)HorizonUI.range(range,s);
        float gain = calculateVolume(s)*Acoustics.fade(pos.distanceTo(ear),radius);
        float ref = Math.clamp(base/6,1,16);
        double distance = pos.distanceTo(ear);
        float air = Acoustics.airAtDistance(Client.air.get(),distance);
        double own = gain*ref/Math.max(ref,distance);
        double total = old==null ? farSound$total+own*own : farSound$total;
        double mask = Acoustics.masking(distance,own,total,Client.masking.get()/100.0);
        handle.execute(c -> {
            ((Acoustics.Output)c).farSound$apply(ref,radius,air,distance,mask);
            c.setVolume(Acoustics.maskedGain(gain,mask));
            c.setPitch(pitch);
        });
    }
}


