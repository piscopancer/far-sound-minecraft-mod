package dev.farsound.mixin;

import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;
import com.mojang.blaze3d.audio.SoundBuffer;
import dev.farsound.AirStream;
import org.spongepowered.asm.mixin.*;

@Mixin(SoundBuffer.class)
abstract class BufferMixin implements AirStream.Samples {
    @Shadow @Final private AudioFormat format;
    @Shadow private ByteBuffer data;
    @Unique private ByteBuffer farSound$pcm;

    public ByteBuffer farSound$data() {
        if (farSound$pcm==null && data!=null && AirStream.supported(format))
            farSound$pcm=data.asReadOnlyBuffer().slice();
        return farSound$pcm==null ? null : farSound$pcm.duplicate();
    }
    public AudioFormat farSound$format() { return format; }
}

