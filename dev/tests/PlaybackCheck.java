import dev.farsound.*;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.openal.SOFTLoopback.*;
import org.lwjgl.openal.*;

public class PlaybackCheck {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void queue(int src,int count) {
        for(int i=0;i<count;i++) {
            int b=alGenBuffers();
            short[] pcm=new short[3000];
            for (int j=0;j<pcm.length;j++) pcm[j]=(short)(12000*Math.sin(j*.1));
            alBufferData(b,AL_FORMAT_MONO16,pcm,48000);
            alSourceQueueBuffers(src,b);
        }
    }
    static void drain(int src) {
        int n=alGetSourcei(src,AL_BUFFERS_PROCESSED);
        while(n-->0) alDeleteBuffers(alSourceUnqueueBuffers(src));
    }
    public static void main(String[] args) {
        long dev=alcLoopbackOpenDeviceSOFT((CharSequence)null);
        check(dev!=0);
        var caps=ALC.createCapabilities(dev);
        long ctx=alcCreateContext(dev,new int[]{ALC_FREQUENCY,48000,ALC_FORMAT_CHANNELS_SOFT,ALC_STEREO_SOFT,ALC_FORMAT_TYPE_SOFT,ALC_SHORT_SOFT,0});
        check(ctx!=0 && alcMakeContextCurrent(ctx));
        AL.createCapabilities(caps);
        int src=alGenSources();
        int air=EXTEfx.AL_AIR_ABSORPTION_FACTOR;
        AirControl control=new AirControl();
        alSource3f(src,AL_POSITION,7,2,1);
        alSourcef(src,air,1);
        control.apply(src,0);
        check(alGetSourcef(src,air)==0);
        alSourcef(src,air,2);
        control.apply(src,0);
        control.restore(src);
        check(alGetSourcef(src,air)==2);
        control.apply(src,4);
        alSourcef(src,air,3);
        control.restore(src);
        check(alGetSourcef(src,air)==3);
        float[] pos=new float[3];
        alGetSourcefv(src,AL_POSITION,pos);
        check(pos[0]==7 && pos[1]==2 && pos[2]==1);
        alSource3f(src,AL_POSITION,0,0,0);
        var recovery=new StreamRecovery();
        queue(src,4); alSourcePlay(src); recovery.start();
        short[] out=new short[48000];
        alcRenderSamplesSOFT(dev,out,24000);
        recovery.before(src); drain(src); queue(src,4);
        check(alGetSourcei(src,AL_SOURCE_STATE)==AL_STOPPED);
        System.out.println("Before recovery: STOPPED despite 4 fresh buffers");
        check(recovery.after(src));
        alcRenderSamplesSOFT(dev,out,4800);
        check(alGetSourcei(src,AL_SOURCE_STATE)==AL_PLAYING);
        int peak=0; for(int i=0;i<9600;i++) peak=Math.max(peak,Math.abs(out[i]));
        check(peak>1000);
        alSourcePause(src); recovery.before(src); check(!recovery.after(src));
        alSourcePlay(src);
        alcRenderSamplesSOFT(dev,out,24000);
        recovery.before(src); drain(src); check(!recovery.after(src));
        queue(src,4); alSourcePlay(src); recovery.stop(); alSourceStop(src);
        recovery.before(src); drain(src); queue(src,4); check(!recovery.after(src));
        alDeleteSources(src);
        check(alGetError()==AL_NO_ERROR);
        alcMakeContextCurrent(0); alcDestroyContext(ctx); alcCloseDevice(dev);
        System.out.println("PASS: OpenAL Soft loopback recovery, pause, EOF, explicit stop, air control");
    }
}
