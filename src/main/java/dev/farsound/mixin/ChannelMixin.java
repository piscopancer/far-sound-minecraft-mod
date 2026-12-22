package dev.farsound.mixin;

import com.mojang.blaze3d.audio.*;
import dev.farsound.*;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.openal.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Channel.class)
abstract class ChannelMixin implements Acoustics.Output {
    @Shadow @Final private int source;
    @Shadow public abstract void attachBufferStream(AudioStream stream);
    @Unique private AirStream.Target farSound$target;
    @Unique private boolean farSound$filtered;
    @Unique private boolean farSound$active;
    @Unique private float farSound$air;
    @Unique private final AirControl farSound$control=new AirControl();
    @Unique private StreamRecovery farSound$recovery;
    @Unique private net.minecraft.resources.ResourceLocation farSound$traced;
    @Unique private long farSound$lastTrace;
    @Unique private int farSound$lastState;
    @Unique private boolean farSound$continuous;

    public void farSound$traceSound(net.minecraft.resources.ResourceLocation sound,boolean continuous,
        net.minecraft.world.phys.Vec3 pos,net.minecraft.world.phys.Vec3 ear){
        farSound$traced=sound;
        farSound$continuous=continuous;
        com.mojang.logging.LogUtils.getLogger().info(
            "[RecordTrace] Far channel={} start={} source={} ear={} distance={}",source,sound,pos,ear,pos.distanceTo(ear));
    }

    @Unique private void farSound$tracePlayback(){
        long now=System.nanoTime();
        if(!farSound$continuous && farSound$lastTrace!=0 && now-farSound$lastTrace<1_000_000_000L)return;
        int state=AL10.alGetSourcei(source,AL10.AL_SOURCE_STATE);
        if(state==farSound$lastState && now-farSound$lastTrace<250_000_000L)return;
        farSound$lastTrace=now;
        farSound$lastState=state;
        String label=switch(state){
            case AL10.AL_PLAYING -> "PLAYING";
            case AL10.AL_STOPPED -> "STOPPED";
            case AL10.AL_PAUSED -> "PAUSED";
            default -> "INITIAL";
        };
        com.mojang.logging.LogUtils.getLogger().info(
            "[RecordTrace] Far channel={} sound={} state={} queued={} processed={} gain={} pitch={} air={} mask={}",
            source,farSound$traced,label,AL10.alGetSourcei(source,AL10.AL_BUFFERS_QUEUED),
            AL10.alGetSourcei(source,AL10.AL_BUFFERS_PROCESSED),AL10.alGetSourcef(source,AL10.AL_GAIN),
            AL10.alGetSourcef(source,AL10.AL_PITCH),farSound$air,farSound$target==null?0:farSound$target.mask);
    }

    @Inject(method="stop",at=@At("HEAD"))
    private void farSound$stop(CallbackInfo ci) {
        if (farSound$recovery!=null) farSound$recovery.stop();
    }

    @Inject(method="destroy",at=@At("HEAD"))
    private void farSound$destroy(CallbackInfo ci) {
        if(farSound$traced!=null)com.mojang.logging.LogUtils.getLogger().info(
            "[RecordTrace] Far channel={} destroy={}",source,farSound$traced);
        farSound$recovery=null;
    }

    @Inject(method="updateStream",at=@At("HEAD"))
    private void farSound$beforeRefill(CallbackInfo ci) {
        if(farSound$traced!=null)farSound$tracePlayback();
        if (farSound$recovery!=null) farSound$recovery.before(source);
    }

    @Inject(method="updateStream",at=@At("RETURN"))
    private void farSound$afterRefill(CallbackInfo ci) {
        if (farSound$recovery!=null && farSound$recovery.after(source))
            com.mojang.logging.LogUtils.getLogger().info("Far Sound resumed an underrun on source {}",source);
    }

    @Inject(method="attachStaticBuffer",at=@At("HEAD"),cancellable=true)
    private void farSound$static(SoundBuffer buffer, CallbackInfo ci) {
        var samples=(AirStream.Samples)(Object)buffer;
        var pcm=samples.farSound$data();
        if (farSound$target==null || pcm==null || !pcm.hasRemaining()) return;
        boolean loop=AL10.alGetSourcei(source,AL10.AL_LOOPING)!=0;
        // Nearby short transients stay on the inexpensive native path.
        if (!loop && farSound$air<10 && farSound$target.metres<6 && farSound$target.mask==0 &&
            pcm.remaining()<samples.farSound$format().getFrameRate()*samples.farSound$format().getFrameSize()) return;
        if (loop) AL10.alSourcei(source,AL10.AL_LOOPING,AL10.AL_FALSE);
        attachBufferStream(new AirStream(null,samples.farSound$format(),pcm,loop,farSound$target));
        ci.cancel();
    }

    @ModifyVariable(method="attachBufferStream",at=@At("HEAD"),argsOnly=true)
    private AudioStream farSound$stream(AudioStream stream) {
        if (farSound$target==null || !AirStream.supported(stream.getFormat())) return stream;
        farSound$filtered=true;
        farSound$recovery=new StreamRecovery();
        return stream instanceof AirStream ? stream :
            new AirStream(stream,stream.getFormat(),null,false,farSound$target);
    }

    @Inject(method="play",at=@At("TAIL"),order=1100)
    private void farSound$afterFilters(CallbackInfo ci) {
        if(farSound$traced!=null)farSound$tracePlayback();
        if (farSound$recovery!=null) farSound$recovery.start();
        if (farSound$active && ALC.getCapabilities().ALC_EXT_EFX) {
            farSound$setAir();
        }
    }

    @Unique private void farSound$setAir() {
        if (ALC.getCapabilities().ALC_EXT_EFX)
            farSound$control.apply(source,farSound$filtered?0:farSound$air);
    }

    public void farSound$reset() {
        if (farSound$target==null) return;
        farSound$active=false;
        farSound$target.metres=farSound$target.mask=0;
        if (ALC.getCapabilities().ALC_EXT_EFX)
            farSound$control.restore(source);
    }

    public void farSound$apply(float reference,float radius,float air,double distance,double mask) {
        boolean first = farSound$target==null || !farSound$active;
        farSound$active=true;
        if (farSound$target==null) farSound$target=new AirStream.Target();
        farSound$target.metres=Math.max(0,distance-1)*air;
        farSound$target.mask=mask;
        farSound$air=Math.min(10f,air);
        AL10.alSourcei(source,AL10.AL_DISTANCE_MODEL,AL10.AL_INVERSE_DISTANCE_CLAMPED);
        AL10.alSourcef(source,AL10.AL_REFERENCE_DISTANCE,reference);
        AL10.alSourcef(source,AL10.AL_MAX_DISTANCE,Math.max(reference,radius));
        AL10.alSourcef(source,AL10.AL_ROLLOFF_FACTOR,1f);
        if (!first || farSound$filtered) farSound$setAir();
    }
}

