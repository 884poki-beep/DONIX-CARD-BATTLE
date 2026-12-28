package com.donix.cardbattle;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.io.*;
import java.util.Random;

/** Small original synthesized mechanical effects, generated locally. */
final class GachaSound {
    static final int COIN=0, HANDLE=1, CARD=2, RARE=3, FLIP=4, PAGE=5, JACKPOT=6;
    private static final int RATE=22050;
    private SoundPool pool;
    private final int[] samples=new int[7];
    private final boolean[] ready=new boolean[7];
    GachaSound(Context context){
        try{
            pool=new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            pool.setOnLoadCompleteListener((p,id,status)->{for(int i=0;i<samples.length;i++)if(samples[i]==id)ready[i]=status==0;});
            for(int i=0;i<samples.length;i++){
                File file=new File(context.getCacheDir(),"donix_gacha_se_v1_"+i+".wav");
                if(!file.isFile()||file.length()<44)write(file,i);
                samples[i]=pool.load(file.getAbsolutePath(),1);
            }
        }catch(Exception e){release();}
    }
    void play(int sound,int volume){if(pool!=null&&sound>=0&&sound<samples.length&&ready[sound]&&volume>0){
        float gain=Math.min(100,volume)/100f;pool.play(samples[sound],gain,gain,1,0,1f);
    }}
    void release(){if(pool!=null){pool.release();pool=null;}}
    private static double ring(double t,double start,double freq,double decay){
        double x=t-start;if(x<0)return 0;
        return Math.sin(2*Math.PI*freq*x)*Math.exp(-x*decay)*Math.min(1,x*900);
    }
    private static double burst(double t,double start,double length,double noise){
        double x=t-start;if(x<0||x>length)return 0;
        return noise*Math.min(1,x*1000)*Math.exp(-x*7/length);
    }
    private static void write(File file,int type)throws IOException{
        double seconds=type==COIN?.30:type==HANDLE?.48:type==CARD?.45:type==FLIP?.36:type==PAGE?.25:type==JACKPOT?1.05:.52;
        int size=(int)(RATE*seconds);Random rng=new Random(8123+type);double last=0;
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))){
            out.writeBytes("RIFF");le32(out,36+size*2);out.writeBytes("WAVEfmt ");le32(out,16);
            le16(out,1);le16(out,1);le32(out,RATE);le32(out,RATE*2);le16(out,2);le16(out,16);
            out.writeBytes("data");le32(out,size*2);
            for(int i=0;i<size;i++){
                double t=i/(double)RATE,noise=rng.nextDouble()*2-1,x=0;
                last=.74*last+.26*noise;
                if(type==COIN){
                    x=.32*ring(t,0,2180,22)+.18*ring(t,0,3310,30)+.20*ring(t,.085,1650,34)+.12*burst(t,.085,.045,noise);
                }else if(type==HANDLE){
                    for(int k=0;k<8;k++){double start=.018+k*.052;x+=.42*burst(t,start,.039,noise)+.20*ring(t,start,310+k*12,88);}
                    x+=.16*last*Math.sin(Math.PI*t/seconds);
                }else if(type==CARD){
                    double envelope=Math.min(1,t*45)*Math.max(0,1-t/.30);
                    x=.44*(noise-last)*envelope+.20*ring(t,.23,220,37)+.25*burst(t,.23,.12,noise);
                }else if(type==FLIP){
                    x=.35*(noise-last)*burst(t,.015,.14,1)+.22*(noise-last)*burst(t,.15,.13,1)+.15*ring(t,.19,380,35);
                }else if(type==PAGE){
                    x=.26*(noise-last)*burst(t,.01,.16,1)+.24*ring(t,.16,240,47)+.12*burst(t,.16,.07,noise);
                }else if(type==JACKPOT){
                    for(int k=0;k<6;k++){double[] notes={523.25,659.25,783.99,1046.5,1318.51,1567.98};x+=.15*ring(t,.07*k,notes[k],4)+.07*ring(t,.07*k,notes[k]*2,7);}
                    x+=.08*burst(t,0,.3,noise);
                }else{
                    x=.24*ring(t,0,880,7)+.22*ring(t,.09,1108.73,7)+.23*ring(t,.18,1318.51,6)+.16*ring(t,.27,1760,7);
                }
                double fade=Math.min(1,(seconds-t)*100);int sample=(int)(Math.max(-1,Math.min(1,x*fade))*28000);
                le16(out,sample);
            }
        }
    }
    private static void le16(DataOutputStream out,int v)throws IOException{out.writeByte(v);out.writeByte(v>>>8);}
    private static void le32(DataOutputStream out,int v)throws IOException{le16(out,v);le16(out,v>>>16);}
}
