package com.donix.cardbattle;

import android.app.AlertDialog;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.widget.*;
import java.io.*;
import org.json.*;
import android.util.AtomicFile;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Original synthesized effects and user-selected looping music. */
final class BattleAudio {
    static final int ATTACK=0,BEAM=1,SLASH=2,GUARD=3,DODGE=4,SPECIAL=5,HIT=6,DESTROY=7,START=8,WIN=9,STOP=10,LOSE=11;
    static final int PICK_MUSIC=37, RATE=22050;
    static final String AUDIO_JSON="battle_audio.json", AUDIO_FILE="mobile_bgm.bin", LOCAL="local";
    static final long MAX_MUSIC=200L*1024*1024;
    boolean importingMusic;
    final MainActivity a;final SharedPreferences prefs;
    final Handler main=new Handler(Looper.getMainLooper());final ExecutorService worker=Executors.newSingleThreadExecutor();
    final int[] samples=new int[12];final boolean[] ready=new boolean[12];
    SoundPool pool;MediaPlayer music;boolean prepared,loading,closed,foreground=true,battle,preview,focus;
    TextView musicLabel;int bgmVolume,seVolume;String uri,name;final AudioManager manager;
    final AudioManager.OnAudioFocusChangeListener focusListener=change->{
        if(change==AudioManager.AUDIOFOCUS_GAIN){focus=true;updateMusic();}
        else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){if(music!=null&&prepared)music.setVolume(bgmVolume/300f,bgmVolume/300f);}
        else {focus=false;pauseMusic();if(pool!=null)pool.autoPause();}
    };
    BattleAudio(MainActivity a){
        this.a=a;prefs=a.getSharedPreferences("mobile_battle_audio",Context.MODE_PRIVATE);
        bgmVolume=clamp(prefs.getInt("bgmVolume",55));seVolume=clamp(prefs.getInt("seVolume",80));uri=prefs.getString("uri","");name=prefs.getString("name","");
        manager=(AudioManager)a.getSystemService(Context.AUDIO_SERVICE);
        if(new File(a.store,AUDIO_JSON).isFile())reloadFromStore();
    }
    int clamp(int x){return Math.max(0,Math.min(100,x));}
    void save(){
        prefs.edit().putInt("bgmVolume",bgmVolume).putInt("seVolume",seVolume).putString("uri",uri).putString("name",name).apply();
        // Legacy external URIs remain in preferences until a new import or restore.
        if(uri.isEmpty()||LOCAL.equals(uri))try{writeAtomic(new File(a.store,AUDIO_JSON),backupSettings());}catch(Exception e){a.toast("音量設定を保存できません");}
    }
    byte[] backupSettings()throws Exception{return new JSONObject().put("bgmVolume",bgmVolume).put("seVolume",seVolume).put("name",name).put("hasBgm",!uri.isEmpty()).toString().getBytes("UTF-8");}
    boolean hasMusic(){return !uri.isEmpty();}
    static void writeAtomic(File f,byte[] bytes)throws IOException{
        AtomicFile af=new AtomicFile(f);FileOutputStream out=null;try{out=af.startWrite();out.write(bytes);af.finishWrite(out);}catch(IOException e){if(out!=null)af.failWrite(out);throw e;}
    }
    static JSONObject readSettings(File dir)throws Exception{
        try(InputStream in=new AtomicFile(new File(dir,AUDIO_JSON)).openRead()){
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Audio settings too large");out.write(b,0,n);}
            JSONObject j=new JSONObject(out.toString("UTF-8"));
            if(!j.has("hasBgm")||!j.has("bgmVolume")||!j.has("seVolume"))throw new IOException("Invalid audio settings");
            return j;
        }
    }
    static void validateBackup(File dir)throws Exception{
        File meta=new File(dir,AUDIO_JSON),track=new File(dir,AUDIO_FILE);
        if(!meta.exists()){if(track.exists())throw new IOException("Missing audio settings");return;}
        JSONObject j=readSettings(dir);boolean has=j.getBoolean("hasBgm");
        if(has!=track.isFile()||(has&&(track.length()==0||track.length()>MAX_MUSIC)))throw new IOException("Invalid BGM data");
    }
    void reloadFromStore(){
        stopBattle();bgmVolume=55;seVolume=80;uri="";name="";
        if(new File(a.store,AUDIO_JSON).isFile())try{JSONObject j=readSettings(a.store);bgmVolume=clamp(j.optInt("bgmVolume",55));seVolume=clamp(j.optInt("seVolume",80));if(j.optBoolean("hasBgm")&&new File(a.store,AUDIO_FILE).isFile()){uri=LOCAL;name=j.optString("name","BGM");}}catch(Exception ignored){}
        prefs.edit().putInt("bgmVolume",bgmVolume).putInt("seVolume",seVolume).putString("uri",uri).putString("name",name).apply();refreshLabel();
    }
    File musicForBackup()throws Exception{
        if(uri.isEmpty())return null;
        if(LOCAL.equals(uri)){File f=new File(a.store,AUDIO_FILE);if(!f.isFile()||f.length()==0||f.length()>MAX_MUSIC)throw new IOException("BGM missing");return f;}
        // For settings from v0.5.4, package the actual source bytes, not an unusable URI.
        File tmp=File.createTempFile("bgm-backup-",".bin",a.getCacheDir());
        try(InputStream in=a.getContentResolver().openInputStream(Uri.parse(uri));OutputStream out=new FileOutputStream(tmp)){
            if(in==null)throw new IOException("BGM missing");a.copy(in,out,MAX_MUSIC);
        }catch(Exception e){tmp.delete();throw e;}
        if(tmp.length()==0){tmp.delete();throw new IOException("BGM empty");}return tmp;
    }
    static void copyAtomic(MainActivity a,InputStream in,File target)throws IOException{
        if(in==null)throw new IOException("Missing audio file");AtomicFile af=new AtomicFile(target);FileOutputStream out=null;
        try{out=af.startWrite();a.copy(in,out,MAX_MUSIC);if(out.getChannel().position()==0)throw new IOException("Empty BGM");af.finishWrite(out);}catch(IOException e){if(out!=null)af.failWrite(out);throw e;}
    }
    boolean addBackup(File staged)throws Exception{
        if(!new File(staged,AUDIO_JSON).isFile()||hasMusic())return false;
        JSONObject j=readSettings(staged);
        if(j.optBoolean("hasBgm"))try(InputStream in=new FileInputStream(new File(staged,AUDIO_FILE))){copyAtomic(a,in,new File(a.store,AUDIO_FILE));}
        writeAtomic(new File(a.store,AUDIO_JSON),j.toString().getBytes("UTF-8"));return true;
    }
    void prepare(){
        if(closed||pool!=null||loading)return;loading=true;
        worker.execute(()->{
            File[] files=new File[samples.length];
            try{for(int i=0;i<files.length;i++){File f=new File(a.getCacheDir(),"donix_battle_se_v1_"+i+".wav");if(!f.isFile()||f.length()<44){File tmp=new File(f.getPath()+".tmp");write(tmp,i);if(!tmp.renameTo(f))throw new IOException("SE cache");}files[i]=f;}}
            catch(Exception e){main.post(()->loading=false);return;}
            main.post(()->{loading=false;if(closed)return;try{
                pool=new SoundPool.Builder().setMaxStreams(5).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
                pool.setOnLoadCompleteListener((p,id,status)->{if(p!=pool)return;for(int i=0;i<samples.length;i++)if(samples[i]==id)ready[i]=status==0;});
                for(int i=0;i<files.length;i++)samples[i]=pool.load(files[i].getPath(),1);
            }catch(Exception e){if(pool!=null)pool.release();pool=null;}});
        });
    }
    boolean wantAudio(){return foreground&&(battle||preview)&&!closed;}
    boolean acquire(){if(focus)return true;if(manager==null){focus=true;return true;}focus=manager.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;return focus;}
    void play(int id){
        if(closed||!foreground||seVolume==0||id<0||id>=samples.length)return;
        prepare();if(!acquire()||pool==null||!ready[id])return;
        float gain=seVolume/100f;pool.play(samples[id],gain,gain,1,0,1f);
    }
    void startBattle(){battle=true;preview=false;prepare();updateMusic();play(START);}
    void stopBattle(){battle=false;preview=false;releaseMusic();abandon();}
    void abandon(){if(pool!=null)pool.autoPause();if(manager!=null&&focus)manager.abandonAudioFocus(focusListener);focus=false;}
    void foreground(boolean active){foreground=active;if(!active){pauseMusic();abandon();}else if(wantAudio())updateMusic();}
    void pauseMusic(){if(music!=null&&prepared)try{if(music.isPlaying())music.pause();}catch(Exception ignored){}}
    void releaseMusic(){MediaPlayer p=music;music=null;prepared=false;if(p!=null){try{p.release();}catch(Exception ignored){}}}
    void updateMusic(){
        if(importingMusic||!wantAudio()||uri.isEmpty()||bgmVolume==0){pauseMusic();return;}
        if(!acquire())return;
        if(music!=null){if(prepared)try{music.setVolume(bgmVolume/100f,bgmVolume/100f);if(!music.isPlaying())music.start();}catch(Exception e){releaseMusic();}return;}
        try{MediaPlayer p=new MediaPlayer();music=p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            if(LOCAL.equals(uri))p.setDataSource(new File(a.store,AUDIO_FILE).getAbsolutePath());else p.setDataSource(a,Uri.parse(uri));p.setLooping(true);
            p.setOnPreparedListener(m->{if(m!=music)return;prepared=true;updateMusic();});
            p.setOnErrorListener((m,w,e)->{if(m==music){releaseMusic();a.toast("BGMを再生できません。音楽ファイルを選び直してください");}return true;});p.prepareAsync();
        }catch(Exception e){releaseMusic();a.toast("BGMを開けません。音楽ファイルを選び直してください");}
    }
    void select(){if(importingMusic){a.toast("BGMを取り込み中です");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("audio/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);a.startActivityForResult(i,PICK_MUSIC);}
    void receive(Intent result){
        Uri u=result.getData();if(u==null||importingMusic)return;
        importingMusic=true;releaseMusic();a.toast("BGMファイルを取り込み中");
        worker.execute(()->{
            String title="選択した音楽";
            try(Cursor c=a.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))title=c.getString(0);}catch(Exception ignored){}
            File temp=null;try{
                temp=File.createTempFile("bgm-import-",".bin",a.getCacheDir());
                try(InputStream in=a.getContentResolver().openInputStream(u);OutputStream out=new FileOutputStream(temp)){if(in==null)throw new IOException("Missing source");a.copy(in,out,MAX_MUSIC);}
                if(temp.length()==0)throw new IOException("Empty BGM");
                MediaMetadataRetriever probe=new MediaMetadataRetriever();try{probe.setDataSource(temp.getPath());if(!"yes".equalsIgnoreCase(probe.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)))throw new IOException("No audio");}finally{probe.release();}
                try(InputStream in=new FileInputStream(temp)){copyAtomic(a,in,new File(a.store,AUDIO_FILE));}
                final String label=title;main.post(()->{importingMusic=false;uri=LOCAL;name=label;save();if(!closed){refreshLabel();a.toast("BGMを保存しました（バックアップ対象）");updateMusic();}});
            }catch(Exception e){main.post(()->{importingMusic=false;if(!closed){a.toast("BGMを取り込めません。対応音楽形式・200MB以内をご確認ください");updateMusic();}});}
            finally{if(temp!=null)temp.delete();}
        });
    }
    void refreshLabel(){if(musicLabel!=null)musicLabel.setText(uri.isEmpty()?"BGM：未設定":"BGM："+name);}
    void settings(){
        prepare();LinearLayout panel=a.vertical();panel.setPadding(a.dp(15),a.dp(8),a.dp(15),a.dp(8));
        musicLabel=a.text("",15,a.WHITE);panel.addView(musicLabel);refreshLabel();
        a.button(panel,"BGMファイルを選択（MP3 / WAV など）",this::select);
        slider(panel,"BGM音量",true);slider(panel,"効果音音量",false);
        a.button(panel,"BGM試聴 / 停止",()->{if(uri.isEmpty()){a.toast("先にBGMを選択してください");return;}if(battle){if(music!=null&&prepared&&music.isPlaying())pauseMusic();else updateMusic();}else{preview=!preview;if(preview)updateMusic();else{releaseMusic();abandon();}}});
        a.button(panel,"効果音を試聴",()->play(SPECIAL));
        a.button(panel,"BGM設定を解除",()->{if(importingMusic){a.toast("BGMを取り込み中です");return;}String old=uri;uri="";name="";preview=false;releaseMusic();save();new File(a.store,AUDIO_FILE).delete();if(!old.isEmpty()&&!LOCAL.equals(old))try{a.getContentResolver().releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}refreshLabel();});
        AlertDialog d=new AlertDialog.Builder(a).setTitle("MOBILE BATTLE 音楽・効果音").setView(panel).setPositiveButton("完了",null).create();
        d.setOnDismissListener(x->{musicLabel=null;preview=false;if(!battle){releaseMusic();abandon();}else updateMusic();});d.show();
    }
    void slider(LinearLayout panel,String label,boolean bgm){
        int v=bgm?bgmVolume:seVolume;TextView text=a.text(label+" "+v+"%",15,a.GOLD);panel.addView(text);
        SeekBar bar=new SeekBar(a);bar.setMax(100);bar.setProgress(v);panel.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int value,boolean user){if(bgm){bgmVolume=value;updateMusic();}else seVolume=value;text.setText(label+" "+value+"%");}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){save();}});
    }
    void close(){closed=true;stopBattle();if(pool!=null){pool.release();pool=null;}worker.shutdownNow();}
    static void le16(DataOutputStream o,int x)throws IOException{o.writeByte(x);o.writeByte(x>>>8);}
    static void le32(DataOutputStream o,int x)throws IOException{le16(o,x);le16(o,x>>>16);}
    static double tone(double t,double f){return Math.sin(2*Math.PI*f*t);}
    static void write(File file,int type)throws IOException{
        double seconds=type==DESTROY?1.15:type==SPECIAL?.92:type==WIN?.82:type==LOSE?.65:.34;int n=(int)(RATE*seconds);
        Random rng=new Random(12021+type);double low=0,phase=0;
        try(DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))){
            o.writeBytes("RIFF");le32(o,36+n*2);o.writeBytes("WAVEfmt ");le32(o,16);le16(o,1);le16(o,1);le32(o,RATE);le32(o,RATE*2);le16(o,2);le16(o,16);o.writeBytes("data");le32(o,n*2);
            for(int i=0;i<n;i++){double t=i/(double)RATE,q=t/seconds,noise=rng.nextDouble()*2-1;low=.87*low+.13*noise;double env=Math.min(1,t*160)*Math.pow(Math.max(0,1-q),1.4),x=0;
                switch(type){
                    case ATTACK: x=(.45*noise+.40*tone(t,100))*env*Math.exp(-q*2);break;
                    case BEAM: phase+=2*Math.PI*(1350-1050*q)/RATE;x=(.55*Math.sin(phase)+.12*noise)*env;break;
                    case SLASH: x=(.42*(noise-low)+.27*tone(t,750+900*q))*env;break;
                    case GUARD: x=(.34*tone(t,420)+.26*tone(t,760)+.15*noise)*env;break;
                    case DODGE: phase+=2*Math.PI*(300+1600*q)/RATE;x=(.25*Math.sin(phase)+.38*(noise-low))*env;break;
                    case SPECIAL: phase+=2*Math.PI*(240+1800*Math.min(1,q*2))/RATE;x=(.27*Math.sin(phase)+.23*tone(t,85)+.33*low)*env;break;
                    case HIT: x=(.6*low+.38*tone(t,70))*env;break;
                    case DESTROY: x=(.83*low+.35*tone(t,45)+.18*noise)*env*(.7+.3*tone(t,13));break;
                    case START: case WIN: case LOSE: int step=Math.min(3,(int)(q*4));double[] freqs=type==LOSE?new double[]{659,523,440,330}:new double[]{523,659,784,1047};x=.45*tone(t,freqs[step])*Math.min(1,(q*4-step)*20)*env;break;
                    case STOP: x=.45*tone(t,1100)*env*Math.exp(-q*5);break;
                }
                le16(o,(int)(Math.max(-1,Math.min(1,x))*29000));
            }
        }
    }
}
