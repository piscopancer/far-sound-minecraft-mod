package dev.farsound;

import static org.lwjgl.openal.AL10.*;

/** Runs on the sound executor around Channel.updateStream. */
public final class StreamRecovery {
    private boolean playing, drained;
    public void start() { playing=true; }
    public void stop() { playing=false; drained=false; }

    public void before(int source) {
        drained=playing && alGetSourcei(source,AL_SOURCE_STATE)==AL_STOPPED;
    }

    public boolean after(int source) {
        // Vanilla has unqueued the consumed buffers and attempted to decode more.
        // On true EOF nothing is queued. Never replay a paused or explicitly stopped voice.
        if (!drained) return false;
        drained=false;
        if (!playing || alGetSourcei(source,AL_BUFFERS_QUEUED)==0 ||
            alGetSourcei(source,AL_SOURCE_STATE)!=AL_STOPPED) return false;
        alSourcePlay(source);
        return alGetSourcei(source,AL_SOURCE_STATE)==AL_PLAYING;
    }
}
