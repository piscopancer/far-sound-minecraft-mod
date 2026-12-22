package dev.farsound;

import java.io.IOException;
import java.nio.*;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;

/** Split decoder output without discarding oversized Vorbis frames. */
public final class AirStream implements AudioStream {
    public interface Samples {
        ByteBuffer farSound$data();
        AudioFormat farSound$format();
    }
    public static final class Target {
        public double metres, mask;
    }
    private final AudioStream stream;
    private final AudioFormat format;
    private final ByteBuffer output;
    private final AirFilter filter;
    private final Target target;
    private final boolean loop;
    private ByteBuffer pending;
    private boolean ended;

    public static boolean supported(AudioFormat f) {
        return AudioFormat.Encoding.PCM_SIGNED.equals(f.getEncoding()) && f.getSampleSizeInBits()==16
            && f.getChannels()>=1 && f.getChannels()<=2 && f.getFrameSize()==2*f.getChannels()
            && f.getSampleRate()>=8000 && f.getSampleRate()<=192000;
    }
    public AirStream(AudioStream stream, AudioFormat format, ByteBuffer samples, boolean loop, Target target) {
        this.stream=stream;
        this.format=format;
        this.target=target;
        this.loop=loop;
        pending=samples;
        int rate=(int)format.getSampleRate();
        filter=new AirFilter(rate,format.getChannels());
        // Channel copies each chunk into OpenAL before the next read.
        // Four queued chunks cover 0.8 seconds at normal pitch. Short clips
        // never need a scratch buffer larger than their entire PCM payload.
        int bytes=(rate/5)*format.getFrameSize();
        if(stream==null && !loop)bytes=Math.min(bytes,samples.remaining());
        output=ByteBuffer.allocateDirect(bytes)
            .order(format.isBigEndian()?ByteOrder.BIG_ENDIAN:ByteOrder.LITTLE_ENDIAN);
    }
    public AudioFormat getFormat() { return format; }
    public ByteBuffer read(int size) throws IOException {
        output.clear().limit(Math.min(size,output.capacity()));
        while (!ended && output.hasRemaining()) {
            if (pending==null || !pending.hasRemaining()) {
                if (stream!=null) pending=stream.read(output.remaining());
                else if (loop && pending!=null) pending.rewind();
                if (pending==null || !pending.hasRemaining()) { ended=true; break; }
            }
            int count=Math.min(output.remaining(),pending.remaining());
            output.put(output.position(),pending,pending.position(),count);
            output.position(output.position()+count);
            pending.position(pending.position()+count);
        }
        if (output.position()==0) return null;
        output.flip();
        filter.process(output,target.metres,target.mask);
        return output;
    }
    public void close() throws IOException { if (stream!=null) stream.close(); }
}
