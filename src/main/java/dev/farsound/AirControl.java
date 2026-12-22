package dev.farsound;

import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.EXTEfx.AL_AIR_ABSORPTION_FACTOR;

/** Per-channel ownership of air absorption only. Never change spatial filters or sends. */
public final class AirControl {
    private float previous;
    private float applied = Float.NaN;

    public void apply(int source, float air) {
        float current = alGetSourcef(source, AL_AIR_ABSORPTION_FACTOR);
        if (current != applied) previous = current;
        if (current != air) alSourcef(source, AL_AIR_ABSORPTION_FACTOR, air);
        applied = air;
    }

    public void restore(int source) {
        if (!Float.isNaN(applied) && alGetSourcef(source, AL_AIR_ABSORPTION_FACTOR) == applied && previous != applied)
            alSourcef(source, AL_AIR_ABSORPTION_FACTOR, previous);
        applied = Float.NaN;
    }
}
