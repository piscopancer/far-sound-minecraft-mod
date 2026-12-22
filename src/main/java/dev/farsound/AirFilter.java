package dev.farsound;

import java.nio.ByteBuffer;

/** Per-voice shelving filters. All state belongs to the audio thread. */
public final class AirFilter {
    // Approximate temperate air. Incremental losses, dB/km above each corner.
    private static final double[] CORNERS = {650, 2300, 4900, 9300, 14300};
    private static final double[] LOSS = {4, 10, 52, 140, 180};
    private static final double[] MASK = {.6, 1.3, 1.8, 1.4, .9};
    private final int channels;
    private final Shelf[] shelves;
    private double path = -1, masking;
    private final double smooth;

    public AirFilter(int rate, int channels) {
        this.channels = channels;
        int n = 0;
        while (n < CORNERS.length && CORNERS[n] < .44*rate) n++;
        shelves = new Shelf[n];
        for (int i=0;i<n;i++) shelves[i] = new Shelf(2*Math.PI*CORNERS[i]/rate,channels);
        smooth = 1-Math.exp(-64.0/(rate*.035));
    }

    public void process(ByteBuffer pcm, double metres, double mask) {
        if (path < 0) { path = metres; masking = mask; }
        if (metres == 0 && mask == 0 && path == 0 && masking == 0) return;
        int frame = channels*2;
        for (int p=pcm.position(), end=pcm.limit(); p+frame<=end;) {
            path += smooth*(metres-path);
            masking += smooth*(mask-masking);
            for (int i=0;i<shelves.length;i++)
                shelves[i].set(Math.min(35, LOSS[i]*path/1000 + MASK[i]*masking));
            int stop = Math.min(end,p+64*frame);
            for (;p+frame<=stop;p+=frame) {
                for (int c=0;c<channels;c++) {
                    int offset = p+2*c;
                    double x = pcm.getShort(offset);
                    for (Shelf shelf : shelves) x = shelf.sample(x,c);
                    pcm.putShort(offset,(short)Math.clamp(Math.round(x),-32768,32767));
                }
            }
        }
    }

    // RBJ high shelf, slope 1. Two independent histories for stereo.
    private static final class Shelf {
        final double cos, sin;
        final double[] z1,z2;
        double b0,b1,b2,a1,a2,previous=-1;
        Shelf(double w,int channels) {
            cos=Math.cos(w); sin=Math.sin(w);
            z1=new double[channels]; z2=new double[channels];
        }
        void set(double db) {
            if (Math.abs(previous-db)<.0001) return;
            previous=db;
            double a=Math.pow(10,-db/40), plus=a+1, minus=a-1;
            double k=Math.sqrt(2*a)*sin, inv=1/(plus-minus*cos+k);
            b0=a*(plus+minus*cos+k)*inv;
            b1=-2*a*(minus+plus*cos)*inv;
            b2=a*(plus+minus*cos-k)*inv;
            a1=2*(minus-plus*cos)*inv;
            a2=(plus-minus*cos-k)*inv;
        }
        double sample(double x,int c) {
            double y=b0*x+z1[c];
            z1[c]=b1*x-a1*y+z2[c];
            z2[c]=b2*x-a2*y;
            return y;
        }
    }
}
