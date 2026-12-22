package dev.farsound;

public final class Acoustics {
    public interface Output {
        void farSound$traceSound(net.minecraft.resources.ResourceLocation sound,boolean continuous,
        net.minecraft.world.phys.Vec3 pos,net.minecraft.world.phys.Vec3 ear);
        void farSound$apply(float reference, float radius, float air, double distance, double mask);
        void farSound$reset();
    }

    // UI 100% preserves the former 400% range and 1000% absorption.
    public static float range(float base, int percent) {
        return Math.max(base,Math.min(FarSound.RANGE,base*percent/25f));
    }

    // Other mods can already expand SoundEvent.getRange. Do not multiply that
    // expansion again. Explicit fixed ranges keep Far Sound's original policy.
    public static float broadcastRange(float existing,float volume,boolean fixed) {
        float base=fixed ? existing : 16f*Math.max(1f,volume);
        return Math.max(existing,range(base,100));
    }

    public static double blastRange(int chunks, int percent) {
        return Math.max(64,chunks*16*percent/100.0);
    }

    public static float air(int percent) { return percent/10f; }
    // Keep detail nearby. Integrate a smoothstep in absorption per metre
    // between 20 and 80 blocks, then retain the full long-range slope.
    public static float airAtDistance(int percent,double distance) {
        double path=Math.max(0,distance-1);
        double x=Math.clamp((distance-20)/60,0,1);
        double extra=60*x*x*x*(1-.5*x)+Math.max(0,distance-80);
        return (float)(air(percent)*(.05+.95*extra/Math.max(1,path)));
    }

    public static double doppler(int percent) { return percent/200.0; }

    public static double masking(double distance, double own, double total, double strength) {
        double background = Math.sqrt(Math.max(0,total-own*own));
        double ratio = Math.min(1,background/(Math.max(.01,own)*3));
        double x = Math.clamp((distance-8)/64,0,1);
        return strength*ratio*x*x*(3-2*x);
    }

    public static float maskedGain(float gain, double mask) {
        return gain*(float)(1-mask*mask*mask);
    }

    public static float fade(double distance, double radius) {
        double x = Math.clamp((radius-distance)/(.35*radius), 0, 1);
        return (float)(x*x*(3-2*x));
    }

    public static double shift(double listener, double source, double speed, double strength) {
        // Positive velocity points from listener to source. Ignore teleports.
        if (Math.max(Math.abs(listener),Math.abs(source)) > 120) return 1;
        double ratio = (speed + listener)/(speed + source);
        return Math.clamp(1 + strength*(ratio-1), .65, 1.55);
    }
}

