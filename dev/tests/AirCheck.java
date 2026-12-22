import dev.farsound.*;
import java.nio.*;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;

public class AirCheck {
    static void check(boolean yes) { if (!yes) throw new AssertionError(); }
    static double tone(int freq,double distance,double mask) {
        var b=ByteBuffer.allocate(48000*4).order(ByteOrder.nativeOrder());
        for(int i=0;i<48000;i++) b.putShort((short)(15000*Math.sin(i*2*Math.PI*freq/48000))).putShort((short)0);
        b.flip();
        new AirFilter(48000,2).process(b,distance,mask);
        double energy=0;
        for(int i=24000;i<48000;i++) {
            double sample=b.getShort(i*4);
            energy+=sample*sample;
            check(b.getShort(i*4+2)==0);
        }
        return 10*Math.log10(energy/12000/(15000*15000.0));
    }
    public static void main(String[] args) throws Exception {
        for(int freq:new int[]{100,1000,4000,8000,12000,16000}) {
            double near=tone(freq,5,0),far=tone(freq,100,0);
            System.out.printf("%d Hz: 5 m %.2f dB; 100 m %.2f dB%n",freq,near,far);
            check(far<=near+.01 && Math.abs(tone(freq,0,0))<.01);
            if(freq==100) check(far>-.1);
            if(freq==8000) check(far< -6 && far> -16);
        }
        double previous=0;
        for(int i=1;i<=2000;i++){
            double d=i*.1;
            double path=Math.max(0,d-1)*Acoustics.airAtDistance(100,d);
            check(path>=previous && path-previous<=1.001);
            previous=path;
        }
        for(int d:new int[]{10,20,40,80,144}){
            double old=(d-1)*Acoustics.air(100);
            double path=(d-1)*Acoustics.airAtDistance(100,d);
            double before=tone(8000,old,0), after=tone(8000,path,0);
            System.out.printf("%d blocks 8kHz %.2f -> %.2f dB%n",d,before,after);
            if(d<=20) check(before< -8 && after> -1.5);
            if(d>=80) check(after< -20);
        }
        for (float v : new float[]{.25f,1,2,4,8}) {
            float base=16*Math.max(1,v);
            float solo=Acoustics.broadcastRange(base,v,false);
            float spr=Acoustics.broadcastRange(base*4,v,false);
            check(solo==Math.min(base*4,256));
            check(spr==Math.max(solo,base*4));
        }
        check(Acoustics.broadcastRange(30,1,true)==120);
        check(Acoustics.broadcastRange(128,1,false)==128);
        System.out.println("PASS: standalone and SPR broadcast ranges");
        check(Acoustics.range(16,100)==64 && Acoustics.range(16,25)==16);
        check(Acoustics.blastRange(24,100)==384 && Acoustics.blastRange(24,50)==192);
        check(Acoustics.air(50)==5 && Acoustics.air(100)==10 && Acoustics.air(200)==20);
        check(Acoustics.doppler(100)==.5 && Acoustics.doppler(200)==1);
        check(Acoustics.maskedGain(1,Acoustics.masking(100,.1,1,1))==0);
        check(Acoustics.maskedGain(1,Acoustics.masking(100,.1,1,0))==1);
        check(Acoustics.masking(100,.25,.0625,1)==0);
        check(Acoustics.masking(5,.25,1,1)==0);
        check(tone(4000,100,1)<tone(4000,100,0)-2);
        var f=new AudioFormat(44100,16,1,true,false);
        var t=new AirStream.Target();
        ByteBuffer data=ByteBuffer.allocateDirect(22100).order(ByteOrder.LITTLE_ENDIAN);
        for(int i=0;i<11050;i++) data.putShort((short)i);
        data.flip();
        var input=new AudioStream(){
            int reads;
            public AudioFormat getFormat(){return f;}
            public ByteBuffer read(int size){return reads++==0?data.duplicate():ByteBuffer.allocate(0);}
            public void close(){}
        };
        for(var stream:new AirStream[]{new AirStream(input,f,null,false,t),new AirStream(null,f,data.duplicate(),false,t)}) {
            int n=0;
            for(ByteBuffer b;(b=stream.read(88200))!=null;) while(b.hasRemaining()) check(b.getShort()==n++);
            check(n==11050);
            stream.close();
        }
        var loop=new AirStream(null,f,data.duplicate(),true,t);
        int n=0;
        for(int j=0;j<20;j++) {
            ByteBuffer b=loop.read(88200);
            while(b.hasRemaining()) check(b.getShort()==n++%11050);
        }
        check(data.position()==0);
        System.out.println("PASS: stereo, masking, bypass, streaming, EOF, loop and shared PCM");
    }
}
