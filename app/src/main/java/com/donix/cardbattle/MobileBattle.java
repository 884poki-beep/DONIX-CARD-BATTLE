package com.donix.cardbattle;

import android.animation.*;
import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.util.LruCache;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.*;
import org.json.*;
import com.donix.cardbattle.CardRules.Card;

/** Five paired hangar slots and a turn-based team battle. */
final class MobileBattle {
    final MainActivity a;
    final BattleDialogue dialogues=new BattleDialogue();
    static final int SLOTS=5,ATTACK=1,GUARD=2,DODGE=3,SPECIAL=4;
    static final int CYAN=0xff57e6e1,RED=0xffff7771,STEEL=0xff22343d;
    final Card[] mechs=new Card[SLOTS],pilots=new Card[SLOTS];
    final Unit[] allies=new Unit[SLOTS],enemies=new Unit[SLOTS];
    final LruCache<String,Bitmap> art=new LruCache<String,Bitmap>(12*1024*1024){
        @Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}
    };
    final ExecutorService thumbnails=Executors.newFixedThreadPool(2);
    final ExecutorService setupWorker=Executors.newSingleThreadExecutor();
    final java.util.concurrent.ThreadPoolExecutor pickerWorker=new java.util.concurrent.ThreadPoolExecutor(2,2,0L,java.util.concurrent.TimeUnit.MILLISECONDS,new java.util.concurrent.LinkedBlockingDeque<Runnable>(24),new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
    final ExecutorService previewWorker=Executors.newSingleThreadExecutor();
    final IdentityHashMap<Card,Integer> types=new IdentityHashMap<>();
    volatile int setupGeneration;int pickerGeneration;
    final Handler main=new Handler(Looper.getMainLooper());
    final HashSet<String> pendingArt=new HashSet<>(),missingArt=new HashSet<>();
    volatile int imageGeneration=0;
    String scope=null,log="",special="";int stage=0,turn,selected,target,animationToken,cardMode=0;
    boolean cardOnly(){return cardMode!=0;}
    int slotCount(){return cardMode==1?1:SLOTS;}
    String modeTitle(){return cardMode==1?"CARD BATTLE 1 VS 1":cardMode==5?"CARD BATTLE 5 VS 5":"MOBILE BATTLE";}
    boolean busy,finished,won;Hangar field;LinearLayout actions;TextView logView,battleTitle;BattleGame.TimingGauge gauge;ValueAnimator animation;
    MobileBattle(MainActivity a){this.a=a;}
    String scopeLabel(){return scope==null?"全アルバム":scope;}
    boolean inScope(Card c){return scope==null||scope.equals(c.series);}
    boolean owned(Card c){return c!=null&&a.cards.contains(c)&&a.gacha.count(c)>0;}
    int typeOf(Card c){Integer kind=types.get(c);if(kind==null){kind=MobileRules.type(c);types.put(c,kind);}return kind;}
    void cancel(){setupGeneration++;pickerGeneration++;types.clear();pickerWorker.getQueue().clear();if(a.battleAudio!=null)a.battleAudio.stopBattle();animationToken++;imageGeneration++;pendingArt.clear();missingArt.clear();busy=false;if(gauge!=null)gauge.running=false;gauge=null;if(animation!=null){animation.removeAllListeners();animation.cancel();animation=null;}stage=0;field=null;actions=null;logView=null;battleTitle=null;Arrays.fill(allies,null);Arrays.fill(enemies,null);art.evictAll();}
    void destroyResources(){cancel();thumbnails.shutdownNow();setupWorker.shutdownNow();pickerWorker.shutdownNow();previewWorker.shutdownNow();}
    void screen(String title){a.screen(modeTitle()+" / "+title,false);a.root.setBackgroundColor(0xff10191e);a.root.setPadding(a.dp(3),a.dp(8),a.dp(3),a.dp(8));}
    void menu(){cardMode=0;scopeMenu();}
    void cardBattleMenu(){
        cancel();a.battleGame.cancel();a.gacha.leaveBook();cardMode=5;stage=5;screen("対戦形式");
        a.label(a.body,"パイロットなし・カード単体で戦うバトル",18,CYAN);
        a.label(a.body,"機体・人物・その他のカードを問わず、入手済みカードで編成できます。能力低下はありません。",14,a.WHITE);
        a.button(a.body,"5対5 / TEAM BATTLE",()->{cardMode=5;scopeMenu();});
        a.button(a.body,"1対1 / SINGLE BATTLE",()->{cardMode=1;scopeMenu();});
        a.button(a.body,"ホーム",a::home);
    }
    void scopeMenu(){
        cancel();a.battleGame.cancel();a.gacha.leaveBook();stage=1;screen("アルバム選択");
        if(cardOnly()){
            a.battleAudio.prepare();a.label(a.body,slotCount()+"対"+slotCount()+" / パイロットなし",18,CYAN);
            a.label(a.body,"シリーズを選択すると敵・味方ともにそのアルバムのカードのみ。全アルバムではシリーズ混合で対戦します。",14,a.WHITE);
            TreeMap<String,Integer> counts=new TreeMap<>();int all=0;for(Card c:a.cards){int owned=a.gacha.count(c)>0?1:0;counts.put(c.series,counts.getOrDefault(c.series,0)+owned);all+=owned;}
            Button global=a.button(a.body,"全アルバムで対戦 / 入手 "+all+" 種類",()->open(null));global.setEnabled(all>=slotCount());
            a.label(a.body,"シリーズ限定",16,a.GOLD);
            for(Map.Entry<String,Integer> e:counts.entrySet()){String name=e.getKey();Button b=a.button(a.body,name+" / 入手 "+e.getValue()+" 種類",()->open(name));b.setEnabled(e.getValue()>=slotCount());}
            a.label(a.body,"出撃には異なる入手済みカードが"+slotCount()+"種類必要です。",13,a.MUTED);
            a.button(a.body,"BGM・効果音設定",()->a.battleAudio.settings());a.button(a.body,"対戦形式を変更",this::cardBattleMenu);a.button(a.body,"ホーム",a::home);return;
        }
        a.label(a.body,"機体とパイロットを組み合わせる最大5対5の部隊戦",17,CYAN);
        a.label(a.body,"名前・OCRの文字情報から自動分類。判定が違う場合はカード分類で修正できます。",14,a.WHITE);
        a.battleAudio.prepare();a.button(a.body,"BGM・効果音設定",()->a.battleAudio.settings());a.button(a.body,"全アルバムから編成",()->open(null));
        TreeMap<String,int[]> counts=new TreeMap<>();
        for(Card c:a.cards){int[] v=counts.get(c.series);if(v==null){v=new int[3];counts.put(c.series,v);}if(a.gacha.count(c)>0){int type=typeOf(c);v[type==MobileRules.MECH?0:type==MobileRules.PILOT?1:2]++;}}
        for(Map.Entry<String,int[]> e:counts.entrySet()){String n=e.getKey();int[] v=e.getValue();a.button(a.body,n+"  機体"+v[0]+" / PILOT "+v[1],()->open(n));}
        a.button(a.body,"ホーム",a::home);
    }
    Card find(String id,int type){if(id==null||id.isEmpty())return null;for(Card c:a.cards)if(c.id.equals(id)&&owned(c)&&inScope(c)&&(cardOnly()||typeOf(c)==type))return c;return null;}
    void open(String n){
        scope=n;Arrays.fill(mechs,null);Arrays.fill(pilots,null);JSONArray stored=a.gacha.mobileFormation(n,cardMode);HashSet<String> used=new HashSet<>();
        for(int i=0;i<slotCount();i++){JSONObject v=stored.optJSONObject(i);if(v==null)continue;Card m=find(v.optString("mech"),MobileRules.MECH),p=cardOnly()?null:find(v.optString("pilot"),MobileRules.PILOT);if(m!=null&&used.add(m.id))mechs[i]=m;if(p!=null&&used.add(p.id))pilots[i]=p;}
        formation();
    }
    void sanitize(){HashSet<String> used=new HashSet<>();for(int i=0;i<SLOTS;i++){if(i>=slotCount()||!owned(mechs[i])||!inScope(mechs[i])||(!cardOnly()&&typeOf(mechs[i])!=MobileRules.MECH)||!used.add(mechs[i].id))mechs[i]=null;if(cardOnly()||!owned(pilots[i])||!inScope(pilots[i])||typeOf(pilots[i])!=MobileRules.PILOT||!used.add(pilots[i].id))pilots[i]=null;}}
    boolean saveFormation(){
        JSONArray arr=new JSONArray();try{for(int i=0;i<slotCount();i++)arr.put(new JSONObject().put("mech",mechs[i]==null?"":mechs[i].id).put("pilot",pilots[i]==null?"":pilots[i].id));}catch(JSONException e){return false;}
        return a.gacha.saveMobileFormation(scope,cardMode,arr);
    }
    void formation(){
        setupGeneration++;a.battleAudio.stopBattle();busy=false;stage=2;sanitize();screen("編成 / "+scopeLabel());
        a.label(a.body,cardOnly()?slotCount()+"対"+slotCount()+" / "+(scope==null?"シリーズ混合":"シリーズ限定")+" / パイロットなし":"上段：機体　下段：パイロット　同じ列で搭乗",14,CYAN);
        for(int i=0;i<SLOTS;i++){requestArt(mechs[i]);requestArt(pilots[i]);}
        field=new Hangar(false);a.body.addView(field,new LinearLayout.LayoutParams(-1,-2));
        int count=0;for(Card m:mechs)if(m!=null)count++;
        a.label(a.body,"出撃可能 "+count+" / "+slotCount()+(cardOnly()?" 枚":" 組")+"　タップで選択・長押しで拡大",15,a.GOLD);
        a.label(a.body,cardOnly()?"全枠を編成すると出撃可能。パイロットなしの能力低下はありません。":"パイロットなしでも出撃可（能力低下）。同一カードの重複編成は不可。",13,a.MUTED);
        LinearLayout row=new LinearLayout(a);a.body.addView(row);small(row,"自動編成",this::autoFormation);small(row,"編成クリア",()->{Arrays.fill(mechs,null);Arrays.fill(pilots,null);saveFormation();formation();});
        if(!cardOnly())a.button(a.body,"カード分類・修正",()->classify(""));
        a.button(a.body,"BGM・効果音設定",()->a.battleAudio.settings());
        a.button(a.body,"編成を保存",()->{if(saveFormation())a.toast("編成を保存しました");});
        Button go=a.button(a.body,"▶ 出撃 / RANDOM ENEMY",this::start);go.setEnabled(cardOnly()?count==slotCount():count>0);
        a.button(a.body,"アルバム選択へ戻る",this::scopeMenu);a.button(a.body,"ホーム",a::home);
    }
    void small(LinearLayout row,String title,Runnable action){Button b=new Button(a);b.setText(title);b.setAllCaps(false);b.setTextColor(a.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(STEEL));row.addView(b,new LinearLayout.LayoutParams(0,a.dp(48),1));b.setOnClickListener(v->action.run());}
    ArrayList<Card> candidates(int kind,boolean onlyOwned,boolean local){
        ArrayList<Card> out=new ArrayList<>();for(Card c:a.cards)if((!local||inScope(c))&&(!onlyOwned||a.gacha.count(c)>0)&&(kind==0||typeOf(c)==kind))out.add(c);
        out.sort((x,y)->{int n=Integer.compare(a.gacha.level(y),a.gacha.level(x));return n!=0?n:x.name.compareTo(y.name);});return out;
    }
    void autoFormation(){
        ArrayList<Card> m=candidates(cardOnly()?0:MobileRules.MECH,true,true),p=cardOnly()?new ArrayList<>():candidates(MobileRules.PILOT,true,true);
        Arrays.fill(mechs,null);Arrays.fill(pilots,null);
        for(int i=0;i<Math.min(slotCount(),m.size());i++){mechs[i]=m.get(i);int index=-1;for(int j=0;j<p.size();j++)if(MobileRules.affinity(mechs[i],p.get(j))){index=j;break;}if(index>=0)pilots[i]=p.remove(index);}
        for(int i=0;i<SLOTS&&!p.isEmpty();i++)if(mechs[i]!=null&&pilots[i]==null)pilots[i]=p.remove(0);
        saveFormation();formation();
    }
    String artKey(Card c){return c.id+":"+c.viewRotation;}
    Bitmap cachedImage(Card c){return c==null?null:art.get(artKey(c));}
    static Bitmap loadThumbnail(String path,int angle){return loadThumbnail(path,angle,320);}
    static Bitmap loadThumbnail(String path,int angle,int maxSide){
        try{
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(path,o);
            if(o.outWidth<1||o.outHeight<1)return null;
            o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/(o.inSampleSize*2)>=Math.max(1,maxSide*3/4))o.inSampleSize*=2;
            o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
            Bitmap b=BitmapFactory.decodeFile(path,o);if(b==null)return null;
            float k=Math.min(1f,(float)maxSide/Math.max(b.getWidth(),b.getHeight()));
            if(k<1)b=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*k)),Math.max(1,Math.round(b.getHeight()*k)),true);
            b=CardImage.trim(b);
            if(angle%360!=0){Matrix matrix=new Matrix();matrix.postRotate(angle);b=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),matrix,true);}
            return b;
        }catch(RuntimeException e){return null;}
    }
    // The picker may use a small synchronous thumbnail, but no disk I/O occurs on the battle canvas.
    Bitmap image(Card c){if(c==null)return null;Bitmap b=cachedImage(c);if(b==null){b=loadThumbnail(new File(a.store,c.id+".jpg").getPath(),c.viewRotation);if(b!=null)art.put(artKey(c),b);}return b;}
    void requestArt(Card c){
        if(c==null)return;String key=artKey(c);
        if(art.get(key)!=null||missingArt.contains(key)||!pendingArt.add(key))return;
        final int generation=imageGeneration,rotation=c.viewRotation;final String path=new File(a.store,c.id+".jpg").getPath();
        if(thumbnails.isShutdown()){pendingArt.remove(key);return;}
        thumbnails.execute(()->{
            if(generation!=imageGeneration)return;
            Bitmap result=loadThumbnail(path,rotation);
            main.post(()->{
                if(generation!=imageGeneration)return;
                pendingArt.remove(key);if(result==null){missingArt.add(key);return;}art.put(key,result);
                for(Unit[] team:new Unit[][]{allies,enemies})for(Unit u:team)if(u!=null){
                    if(artKey(u.mech).equals(key))u.mArt=result;
                    if(u.pilot!=null&&artKey(u.pilot).equals(key))u.pArt=result;
                }
                if(field!=null)field.invalidate();
            });
        });
    }
    void chooseCard(int index,int kind){
        Card[] group=kind==MobileRules.MECH?mechs:pilots;ArrayList<Card> list=candidates(cardOnly()?0:kind,true,true);
        list.removeIf(c->{for(int j=0;j<SLOTS;j++)if(j!=index&&group[j]!=null&&group[j].id.equals(c.id))return true;return false;});
        picker((index+1)+"番 "+(cardOnly()?"カード":MobileRules.LABELS[kind])+"を選択",list,true,c->{group[index]=c;saveFormation();formation();});
    }
    void previewCard(Card c,Runnable choose){
        if(c==null)return;
        LinearLayout panel=a.vertical();panel.setPadding(a.dp(6),a.dp(4),a.dp(6),a.dp(4));
        ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setBackgroundColor(0xff10191e);
        int height=Math.min(a.dp(480),Math.round(a.getResources().getDisplayMetrics().heightPixels*.53f));
        panel.addView(image,new LinearLayout.LayoutParams(-1,height));Bitmap thumbnail=cachedImage(c);
        if(thumbnail!=null)image.setImageBitmap(thumbnail);else image.setImageResource(android.R.drawable.ic_menu_gallery);
        a.label(panel,c.series+" / "+MobileRules.LABELS[typeOf(c)]+" / Lv."+a.gacha.level(c),15,CYAN);
        a.label(panel,"HP "+a.gacha.battleHp(c)+"　攻撃 "+a.gacha.battleAttack(c)+"　所持 "+a.gacha.count(c)+" 枚",14,a.GOLD);
        AlertDialog.Builder builder=new AlertDialog.Builder(a).setTitle(c.name).setView(panel).setNegativeButton("戻る",null);
        if(choose!=null)builder.setPositiveButton("このカードを編成",(d,w)->choose.run());
        AlertDialog dialog=builder.create();dialog.show();
        final String path=new File(a.store,c.id+".jpg").getPath();final int angle=c.viewRotation;
        if(!previewWorker.isShutdown())previewWorker.execute(()->{Bitmap full=loadThumbnail(path,angle,1000);main.post(()->{if(dialog.isShowing()&&full!=null)image.setImageBitmap(full);});});
    }
    void pickerArt(Card c,ImageView im,int generation){
        String key=artKey(c);im.setTag(key);Bitmap b=art.get(key);if(b!=null){im.setImageBitmap(b);return;}
        im.setImageResource(android.R.drawable.ic_menu_gallery);
        final String path=new File(a.store,c.id+".jpg").getPath();final int angle=c.viewRotation;
        if(pickerWorker.isShutdown())return;
        pickerWorker.execute(()->{
            Bitmap result=art.get(key);if(result==null)result=loadThumbnail(path,angle,480);
            final Bitmap loaded=result;main.post(()->{if(generation!=pickerGeneration||loaded==null)return;art.put(key,loaded);if(key.equals(im.getTag()))im.setImageBitmap(loaded);});
        });
    }
    interface Pick{void choose(Card c);}
    void picker(String title,ArrayList<Card> list,boolean clear,Pick pick){picker(title,list,clear,pick,false,null);}
    void picker(String title,ArrayList<Card> list,boolean clear,Pick pick,boolean continuous,Runnable onClose){
        final int generation=++pickerGeneration;pickerWorker.getQueue().clear();
        LinearLayout panel=a.vertical();panel.setPadding(a.dp(8),a.dp(4),a.dp(8),a.dp(4));
        EditText search=new EditText(a);search.setSingleLine(true);search.setHint("カード名で検索");panel.addView(search);
        ListView items=new ListView(a);int listHeight=Math.min(a.dp(460),Math.round(a.getResources().getDisplayMetrics().heightPixels*.55f));panel.addView(items,new LinearLayout.LayoutParams(-1,listHeight));
        ArrayList<Card> filtered=new ArrayList<>(list);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return filtered.size();}public Object getItem(int n){return filtered.get(n);}public long getItemId(int n){return n;}
            public View getView(int n,View old,android.view.ViewGroup parent){Card c=filtered.get(n);LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(4),a.dp(4),a.dp(4),a.dp(4));
                ImageView im=new ImageView(a);im.setScaleType(ImageView.ScaleType.FIT_CENTER);pickerArt(c,im,generation);if(a.gacha.count(c)==0){ColorMatrix cm=new ColorMatrix();cm.setSaturation(0);im.setColorFilter(new ColorMatrixColorFilter(cm));}row.addView(im,new LinearLayout.LayoutParams(a.dp(continuous?82:110),a.dp(continuous?110:152)));
                LinearLayout text=a.vertical();row.addView(text,new LinearLayout.LayoutParams(0,-2,1));a.label(text,c.name,16,a.WHITE);a.label(text,MobileRules.LABELS[typeOf(c)]+" / Lv."+a.gacha.level(c)+" / "+c.series,13,CYAN);if(!continuous)a.label(text,"タップして拡大・編成",12,a.MUTED);return row;}
        };
        items.setAdapter(adapter);search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){String k=MobileRules.key(s.toString());filtered.clear();for(Card c:list)if(MobileRules.key(c.name).contains(k))filtered.add(c);adapter.notifyDataSetChanged();}public void afterTextChanged(Editable e){}});
        AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(title).setView(panel).setNegativeButton(continuous?"完了":"戻る",null);if(clear)b.setNeutralButton("枠を空にする",(d,w)->pick.choose(null));AlertDialog d=b.create();d.setOnDismissListener(x->{if(pickerGeneration==generation){pickerGeneration++;pickerWorker.getQueue().clear();}if(onClose!=null)onClose.run();});items.setOnItemLongClickListener((parent,v,pos,id)->{previewCard(filtered.get(pos),null);return true;});items.setOnItemClickListener((parent,v,pos,id)->{Card c=filtered.get(pos);if(!continuous){previewCard(c,()->{d.dismiss();pick.choose(c);});return;}
            int first=items.getFirstVisiblePosition();View top=items.getChildAt(0);int offset=top==null?0:top.getTop();
            new AlertDialog.Builder(a).setTitle(c.name+" / カード種別").setSingleChoiceItems(MobileRules.LABELS,Math.max(0,Math.min(3,c.mobileType)),(choice,w)->{
                int old=c.mobileType;c.mobileType=w;if(!a.save()){c.mobileType=old;return;}types.remove(c);choice.dismiss();adapter.notifyDataSetChanged();items.setSelectionFromTop(first,offset);a.toast(c.name+"： "+MobileRules.LABELS[MobileRules.type(c)]);
            }).setNegativeButton("戻る",null).show();
        });d.show();
        if(list.isEmpty())a.toast("対象カードがありません。ガチャで入手するか分類を確認してください。");
    }
    void classify(String ignored){
        classifyAlbum(scope,()->{sanitize();saveFormation();formation();});
    }
    // Keep the selection dialog open across edits, including the current search and scroll position.
    void classifyAlbum(String album,Runnable onClose){
        ArrayList<Card> list=new ArrayList<>();for(Card c:a.cards)if(album==null||album.equals(c.series))list.add(c);
        list.sort((x,y)->x.name.compareTo(y.name));
        picker("カード分類 / "+(album==null?"全アルバム":album),list,false,c->{},true,onClose);
    }
    final class Unit{
        final Card mech,pilot;Bitmap mArt,pArt;final int max,attack;final double bonus;final boolean affinity;
        int hp,energy;boolean burned;
        Unit(Card m,Card p){mech=m;pilot=p;mArt=cachedImage(m);pArt=cachedImage(p);requestArt(m);requestArt(p);affinity=MobileRules.affinity(m,p);bonus=p==null?0:Math.min(.25,.05+(a.gacha.level(p)-1)*.002+(.005*a.gacha.breaks(p))+(affinity?.06:0));
            max=Math.max(1,(int)Math.round(a.gacha.battleHp(m)*(cardOnly()?1:p==null?.85:1+bonus*.5)));hp=max;attack=Math.max(1,(int)Math.round(a.gacha.battleAttack(m)*(cardOnly()?1:p==null?.8:1+bonus)));}
        boolean alive(){return hp>0;}
    }
    void start(){
        if(stage==4||busy)return;
        sanitize();int size=0;for(Card m:mechs)if(m!=null)size++;
        if(cardOnly()?size!=slotCount():size==0){a.toast(cardOnly()?slotCount()+"枚のカードを編成してください":"機体を1枚以上選択してください");return;}
        // All normal edits already save; unchanged formations skip the expensive JSON write.
        if(!saveFormation())return;
        final int count=size,token=++setupGeneration;
        final boolean standalone=cardOnly();final String selectedSeries=scope;
        final ArrayList<Card> eligible=new ArrayList<>();for(Card c:a.cards)if(!standalone||selectedSeries==null||selectedSeries.equals(c.series))eligible.add(c);
        final Card[] roster=eligible.toArray(new Card[0]),input=new Card[roster.length];
        final int[] kinds=new int[roster.length];final HashSet<String> ownIds=new HashSet<>();
        for(Card m:mechs)if(m!=null)ownIds.add(m.id);for(Card p:pilots)if(p!=null)ownIds.add(p.id);
        if(!standalone)for(int i=0;i<roster.length;i++){Card c=roster[i];Integer cached=types.get(c);if(cached!=null)kinds[i]=cached;else if(c.mobileType>=1&&c.mobileType<=3)kinds[i]=c.mobileType;else{Card copy=new Card();copy.name=c.name;copy.series=c.series;copy.raw=c.raw;copy.skillTheme=c.skillTheme;copy.mobileType=c.mobileType;input[i]=copy;}}
        final long seed=a.random.nextLong();stage=4;busy=true;field=null;screen("出撃準備");
        a.label(a.body,"敵部隊を抽選中…",19,CYAN);ProgressBar progress=new ProgressBar(a);a.body.addView(progress,new LinearLayout.LayoutParams(-1,a.dp(46)));
        a.button(a.body,"編成へ戻る",this::formation);
        setupWorker.execute(()->{
            try{
                ArrayList<Card> m=new ArrayList<>(),p=new ArrayList<>(),ownM=new ArrayList<>(),ownP=new ArrayList<>();Random random=new Random(seed);
                for(int i=0;i<roster.length;i++){
                    if(token!=setupGeneration)return;
                    int kind=standalone?MobileRules.MECH:kinds[i];if(kind==0)kinds[i]=kind=MobileRules.type(input[i]);
                    if(kind==MobileRules.MECH)(ownIds.contains(roster[i].id)?ownM:m).add(roster[i]);
                    else if(kind==MobileRules.PILOT)(ownIds.contains(roster[i].id)?ownP:p).add(roster[i]);
                }
                Collections.shuffle(m,random);Collections.shuffle(p,random);Collections.shuffle(ownM,random);Collections.shuffle(ownP,random);
                m.addAll(ownM);p.addAll(ownP);
                main.post(()->{
                    if(token!=setupGeneration||stage!=4)return;
                    if(!standalone)for(int i=0;i<roster.length;i++)types.put(roster[i],kinds[i]);
                    if(m.isEmpty()||(standalone&&m.size()<count)){a.toast("敵カードが不足しています");formation();return;}
                    Arrays.fill(allies,null);Arrays.fill(enemies,null);
                    for(int i=0;i<SLOTS;i++)if(mechs[i]!=null)allies[i]=new Unit(mechs[i],standalone?null:pilots[i]);
                    for(int i=0;i<count;i++)enemies[i]=new Unit(m.get(i%m.size()),standalone||p.isEmpty()?null:p.get(i%p.size()));
                    field=null;stage=3;turn=1;selected=first(allies);target=first(enemies);busy=false;finished=false;won=false;special="";log="SYSTEM：敵部隊を捕捉！　出撃開始！";
                    battle();busy=true;actions.removeAllViews();a.label(actions,"BATTLE START！",20,a.GOLD);
                    final Hangar current=field;current.post(()->{if(stage!=3||field!=current)return;a.battleAudio.startBattle();
                        Unit ally=allies[selected],foe=enemies[target];String spoken=say(ally,BattleDialogue.START),reaction=say(foe,BattleDialogue.START);
                        log=speaker(ally)+"："+spoken+"\n"+speaker(foe)+"："+reaction;logView.setText(log);
                        animate(6,false,selected,target,0,"START",spoken,reaction,2200,()->{busy=false;battle();});
                    });
                });
            }catch(Exception e){main.post(()->{if(token==setupGeneration&&stage==4){a.toast("敵部隊の準備に失敗しました");formation();}});}
        });
    }
    Unit[] alies(){return allies;}
    int first(Unit[] units){for(int i=0;i<SLOTS;i++)if(units[i]!=null&&units[i].alive())return i;return -1;}
    boolean valid(Unit[] units,int i){return i>=0&&i<SLOTS&&units[i]!=null&&units[i].alive();}
    int randomAlive(Unit[] units){ArrayList<Integer> x=new ArrayList<>();for(int i=0;i<SLOTS;i++)if(valid(units,i))x.add(i);return x.isEmpty()?-1:x.get(a.random.nextInt(x.size()));}
    void battle(){
        stage=3;
        if(!valid(allies,selected))selected=first(allies);if(!valid(enemies,target))target=first(enemies);
        String title="TURN "+turn+" / "+(finished?(won?"VICTORY":"RESULT"):"COMBAT");
        // Keep the same arena, root and bitmap textures for the entire match.
        // Rebuilding a full Activity view each turn can create severe GC / render stalls.
        if(field==null||!field.battle||!field.isAttachedToWindow()){
            screen(title);battleTitle=(TextView)a.root.getChildAt(1);
            field=new Hangar(true);a.body.addView(field,new LinearLayout.LayoutParams(-1,-2));
            logView=a.text(log,12,a.WHITE);logView.setMaxLines(5);logView.setEllipsize(android.text.TextUtils.TruncateAt.END);logView.setBackground(a.bg(STEEL,6));a.body.addView(logView);
            actions=a.vertical();a.body.addView(actions);
        }else{
            battleTitle.setText(modeTitle()+" / "+title);logView.setText(log);field.style=0;field.invalidate();
        }
        if(finished){logView.setMaxLines(Integer.MAX_VALUE);logView.setEllipsize(null);actions.removeAllViews();a.button(actions,"ランダム部隊と再戦",this::start);a.button(actions,"編成に戻る",this::formation);a.button(actions,"ホーム",a::home);return;}
        controls();
    }
    void controls(){
        if(finished||!valid(allies,selected)||!valid(enemies,target))return;actions.removeAllViews();Unit u=allies[selected],e=enemies[target];
        a.label(actions,"操作："+u.mech.name+" → "+e.mech.name,15,CYAN);
        a.label(actions,"HP "+u.hp+"/"+u.max+"　攻撃 "+u.attack+"　必殺 "+u.energy+"%",14,a.GOLD);
        LinearLayout r=new LinearLayout(a);actions.addView(r);small(r,"攻撃",()->begin(ATTACK));small(r,"防御",()->begin(GUARD));small(r,"回避",()->begin(DODGE));
        boolean known=a.gacha.level(u.mech)>=5;Button b=a.button(actions,known?"必殺技 "+u.energy+"%":"必殺技（機体Lv.5で習得）",this::chooseSpecial);b.setEnabled(known&&u.energy>=100);
        a.label(actions,cardOnly()?"味方カードで操作対象、敵カードで攻撃対象を変更。長押しで拡大。":"味方枠で操作機体、敵枠で攻撃対象を変更できます。",12,a.MUTED);
        a.button(actions,"BGM・効果音設定",()->a.battleAudio.settings());a.button(actions,"撤退",this::back);
    }
    void chooseSpecial(){
        if(busy||finished||!valid(allies,selected))return;Unit u=allies[selected];if(u.energy<100)return;
        ArrayList<String> moves=GrowthRules.learned(u.mech,a.gacha.level(u.mech));if(moves.isEmpty())return;
        new AlertDialog.Builder(a).setTitle("必殺技を選択").setItems(moves.toArray(new String[0]),(d,w)->{special=moves.get(w);begin(SPECIAL);}).setNegativeButton("戻る",null).show();
    }
    String action(int type){return type==ATTACK?"通常攻撃":type==GUARD?"防御":type==DODGE?"回避":special;}
    void begin(int type){
        if(stage!=3||busy||finished||!valid(allies,selected)||!valid(enemies,target))return;
        if(type==SPECIAL&&(allies[selected].energy<100||a.gacha.level(allies[selected].mech)<5))return;
        busy=true;actions.removeAllViews();a.label(actions,action(type)+" / 高い位置で STOP！",18,a.GOLD);
        gauge=a.battleGame.new TimingGauge(type==SPECIAL?780:type==DODGE?950:1150);actions.addView(gauge,new LinearLayout.LayoutParams(-1,a.dp(68)));
        a.button(actions,"STOP！",()->{if(busy&&gauge!=null&&gauge.running){int score=gauge.stop();a.battleAudio.play(BattleAudio.STOP);resolve(type,score);}});
        a.button(actions,"技選択に戻る",()->{if(gauge!=null)gauge.running=false;gauge=null;busy=false;controls();});
    }
    int dmg(double x){return Math.max(0,(int)Math.round(x));}
    void resolve(int type,int score){
        if(!busy||finished)return;gauge=null;final int pi=selected,ei=target;Unit p=allies[pi],e=enemies[ei];double q=score/100.0;
        actions.removeAllViews();a.label(actions,"STOP "+score+"%"+(score>=95?"  PERFECT！":""),21,a.GOLD);
        double guard=0,dodge=0;int hit=0;String spoken=say(p,type-1);log=speaker(p)+"："+spoken+"\n"+action(type)+" "+score+"%";
        if(type==GUARD){guard=Math.min(.95,.10+.80*q+p.bonus*.25);p.energy=Math.min(100,p.energy+25);log+=" / 防御率 "+Math.round(guard*100)+"%";}
        else if(type==DODGE){dodge=score>=95?1:Math.min(.98,.05+.90*q+p.bonus*.35);p.energy=Math.min(100,p.energy+20);log+=" / 回避率 "+Math.round(dodge*100)+"%";}
        else{double factor=type==SPECIAL?1.2+1.8*q:.5+q;boolean crit=score>=95&&a.random.nextDouble()<p.bonus;hit=dmg(p.attack*factor*(crit?1.3:1));e.hp=Math.max(0,e.hp-hit);p.energy=type==SPECIAL?0:Math.min(100,p.energy+30+(score>=95?10:0));log+=" / "+hit+" DAMAGE"+(crit?" CRITICAL！":"");}
        String reaction=hit>0&&e.hp>0?say(e,BattleDialogue.HIT):"";if(!reaction.isEmpty())log+="\n"+speaker(e)+"："+reaction;
        logView.setText(log);final double def=guard,evade=dodge;final int effect=type==SPECIAL?4:type==GUARD?2:type==DODGE?3:1;
        animate(effect,false,pi,ei,hit,action(type),spoken,reaction,type==SPECIAL?2800:1700,()->{
            if(e.hp<=0){destroy(false,ei,()->counter(pi,def,evade));}else counter(pi,def,evade);
        });
    }
    String speaker(Unit u){return u.pilot==null?u.mech.name:u.pilot.name;}
    String say(Unit u,int type){return dialogues.next(type,u.pilot!=null,a.random);}
    void counter(int pi,double guard,double dodge){
        if(first(enemies)<0){end(true,false);return;}
        int ei=valid(enemies,target)?target:randomAlive(enemies);if(ei<0){end(true,false);return;}Unit e=enemies[ei],p=allies[pi];
        boolean evaded=a.random.nextDouble()<dodge;
        ArrayList<String> moves=GrowthRules.learned(e.mech,a.gacha.level(e.mech));boolean useSpecial=e.energy>=100&&!moves.isEmpty();
        String name=useSpecial?moves.get(a.random.nextInt(moves.size())):"通常攻撃";e.energy=useSpecial?0:Math.min(100,e.energy+30);
        int damage=evaded?0:dmg(e.attack*(.65+a.random.nextDouble()*.45)*(useSpecial?1.65:1)*(1-guard));
        p.hp=Math.max(0,p.hp-damage);String attackLine=say(e,useSpecial?BattleDialogue.SPECIAL:BattleDialogue.ATTACK);String reaction=evaded?say(p,BattleDialogue.DODGE):guard>0?say(p,BattleDialogue.GUARD):p.hp>0?say(p,BattleDialogue.HIT):"";
        log+="\n敵："+speaker(e)+"："+attackLine+" / "+name+" / "+(evaded?"回避成功！":damage+" DAMAGE");if(!reaction.isEmpty())log+="\n"+speaker(p)+"："+reaction;logView.setText(log);
        animate(evaded?3:useSpecial?4:1,true,ei,pi,damage,name,attackLine,reaction,evaded?1700:useSpecial?2800:1700,()->{if(p.hp<=0)destroy(true,pi,this::next);else next();});if(field!=null){field.speechKind=useSpecial?BattleDialogue.SPECIAL:BattleDialogue.ATTACK;field.replyKind=evaded?BattleDialogue.DODGE:guard>0?BattleDialogue.GUARD:BattleDialogue.HIT;}
    }
    void destroy(boolean ally,int index,Runnable done){Unit u=(ally?allies:enemies)[index];String spoken=say(u,BattleDialogue.DESTROY);log+="\n"+u.mech.name+" 撃破！ "+(u.pilot==null?"":u.pilot.name+" 退避")+"\n"+speaker(u)+"："+spoken;logView.setText(log);animate(5,!ally,index,index,0,"DESTROYED",spoken,"",1900,()->{u.burned=true;done.run();});}
    void next(){if(first(allies)<0){end(false,false);return;}if(first(enemies)<0){end(true,false);return;}if(turn>=100){end(false,true);return;}turn++;busy=false;if(!valid(allies,selected))selected=first(allies);if(!valid(enemies,target))target=first(enemies);battle();}
    void end(boolean win,boolean draw){
        if(finished)return;finished=true;won=win;busy=true;
        if(win){int n=0;ArrayList<Card> participants=new ArrayList<>();HashMap<Card,Integer> oldLevels=new HashMap<>();for(Unit u:allies)if(u!=null){n++;participants.add(u.mech);oldLevels.put(u.mech,a.gacha.level(u.mech));if(u.pilot!=null){participants.add(u.pilot);oldLevels.put(u.pilot,a.gacha.level(u.pilot));}}
            int reward=200*n,xp=75;if(a.gacha.mobileReward(participants,reward,xp)){for(Card c:participants)c.wins++;if(!a.save())for(Card c:participants)c.wins--;log+="\nVICTORY！ "+reward+" P / 参加カード各 "+xp+" XP";for(Card c:participants){int old=oldLevels.get(c),lv=a.gacha.level(c);if(lv>old)log+="\n"+c.name+" Lv."+lv+" UP！";if(cardOnly()||MobileRules.type(c)==MobileRules.MECH){ArrayList<String> learned=GrowthRules.learned(c,lv);for(int i=old/5;i<learned.size();i++)log+="\n必殺技習得："+learned.get(i);}}}else log+="\n勝利しましたが報酬保存に失敗しました。";
        }else log+=draw?"\n100ターン / 引き分け":"\nDEFEAT… 部隊全滅";
        int ai=first(allies),ei=first(enemies);if(ai<0)for(int i=0;i<SLOTS;i++)if(allies[i]!=null){ai=i;break;}if(ei<0)for(int i=0;i<SLOTS;i++)if(enemies[i]!=null){ei=i;break;}
        if(ai<0||ei<0){busy=false;a.battleAudio.stopBattle();battle();return;}
        int kind=draw?BattleDialogue.DRAW:win?BattleDialogue.WIN:BattleDialogue.LOSE,other=draw?BattleDialogue.DRAW:win?BattleDialogue.LOSE:BattleDialogue.WIN;
        String spoken=say(allies[ai],kind),reaction=say(enemies[ei],other);log+="\n"+speaker(allies[ai])+"："+spoken+"\n"+speaker(enemies[ei])+"："+reaction;logView.setText(log);
        animate(7,false,ai,ei,0,draw?"DRAW":win?"WIN":"LOSE",spoken,reaction,2400,()->{a.battleAudio.stopBattle();if(!draw)a.battleAudio.play(win?BattleAudio.WIN:BattleAudio.LOSE);busy=false;battle();});
    }
    void animate(int style,boolean enemySide,int source,int dest,int damage,String name,String spoken,String reaction,int duration,Runnable done){
        final Hangar view=field;final int token=++animationToken;view.style=style;view.enemySide=enemySide;view.src=source;view.dst=dest;view.damage=damage;view.move=name;view.slash=name.matches(".*(ソード|斬|剣|スラッシュ).*");view.melee=name.matches(".*(パンチ|キック|突進|体当たり|通常攻撃).*");view.fxType=CombatFx.type(name);view.spoken=spoken;view.reaction=reaction;view.speechKind=style==6?BattleDialogue.START:style==7?("DRAW".equals(name)?BattleDialogue.DRAW:"WIN".equals(name)?BattleDialogue.WIN:BattleDialogue.LOSE):style==5?BattleDialogue.DESTROY:style==2?BattleDialogue.GUARD:style==3&&!enemySide?BattleDialogue.DODGE:style==4?BattleDialogue.SPECIAL:BattleDialogue.ATTACK;view.replyKind=style==6?BattleDialogue.START:style==7?("DRAW".equals(name)?BattleDialogue.DRAW:"WIN".equals(name)?BattleDialogue.LOSE:BattleDialogue.WIN):style==3?BattleDialogue.DODGE:BattleDialogue.HIT;view.progress=0;view.invalidate();
        if(style<=5)a.battleAudio.play(style==5?BattleAudio.DESTROY:style==4?BattleAudio.SPECIAL:style==2?BattleAudio.GUARD:style==3?BattleAudio.DODGE:CombatFx.sound(view.fxType));
        animation=ValueAnimator.ofFloat(0,1);animation.setDuration(duration);final long[] lastFrame={0};final boolean[] cues={false,false};animation.addUpdateListener(v->{view.progress=(Float)v.getAnimatedValue();if(style==4&&!cues[0]&&view.progress>=.34f){cues[0]=true;a.battleAudio.play(CombatFx.sound(view.fxType));}if(!cues[1]&&view.progress>=(style==4?.64f:.48f)&&damage>0){cues[1]=true;a.battleAudio.play(BattleAudio.HIT);}long now=SystemClock.uptimeMillis();if(now-lastFrame[0]>=33||view.progress>=1f){lastFrame[0]=now;view.invalidate();}});
        animation.addListener(new AnimatorListenerAdapter(){boolean cancelled;@Override public void onAnimationCancel(Animator a){cancelled=true;}@Override public void onAnimationEnd(Animator a){if(!cancelled&&stage==3&&animationToken==token&&view.isAttachedToWindow()){view.style=0;view.invalidate();animation=null;view.post(()->{if(stage==3&&animationToken==token&&view.isAttachedToWindow())done.run();});}}});animation.start();
    }
    boolean back(){
        if(stage==0)return false;
        if(stage==5){a.home();return true;}
        if(stage==1){if(cardOnly())cardBattleMenu();else a.home();return true;}
        if(stage==2){scopeMenu();return true;}
        if(stage==4){formation();return true;}
        if(busy){if(gauge!=null&&gauge.running){gauge.running=false;gauge=null;busy=false;controls();}else a.toast("戦闘演出中です");return true;}
        if(finished){formation();return true;}
        new AlertDialog.Builder(a).setTitle("撤退しますか？").setMessage("現在の戦闘を終了して編成に戻ります。カードは失われません。").setPositiveButton("撤退",(d,w)->formation()).setNegativeButton("続ける",null).show();return true;
    }
    final class Hangar extends View{
        static final int WIDTH=500;
        final boolean standalone=cardOnly();final int slots=slotCount();
        final int TEAM_HEIGHT=standalone?(slots==1?262:194):270;
        final int ALLY_Y=TEAM_HEIGHT+16,BATTLE_HEIGHT=ALLY_Y+TEAM_HEIGHT+2,FORMATION_HEIGHT=TEAM_HEIGHT+5;
        static final int COLUMN_START=5, COLUMN_STEP=98, MECH_TOP=20, MECH_BOTTOM=132, PILOT_TOP=135, PILOT_BOTTOM=253;
        final boolean battle;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final float[] seeds=new float[100];
        float scale,left,top,progress;int style,src,dst,damage,fxType,speechKind,replyKind;boolean enemySide,slash,melee;String move="",spoken="",reaction="";
        final String[] slotNumbers={"01","02","03","04","05"};
        final LinearGradient backdrop;final GestureDetector gestures;
        Hangar(boolean battle){super(a);this.battle=battle;backdrop=new LinearGradient(0,0,WIDTH,battle?BATTLE_HEIGHT:FORMATION_HEIGHT,new int[]{0xff101d25,0xff344951,0xff10191e},null,Shader.TileMode.CLAMP);Random r=new Random(72);for(int i=0;i<seeds.length;i++)seeds[i]=r.nextFloat();setContentDescription(battle?"敵部隊と味方部隊。タップで対象を選択、長押しで拡大":standalone?slots+"枚のカード編成。タップで選択、長押しで拡大":"機体とパイロットの5列編成。タップで選択、長押しで拡大");gestures=new GestureDetector(a,new GestureDetector.SimpleOnGestureListener(){@Override public boolean onDown(MotionEvent e){return true;}@Override public boolean onSingleTapUp(MotionEvent e){return handleTap(e,false);}@Override public void onLongPress(MotionEvent e){handleTap(e,true);}});}
        void rect(Canvas c,RectF r,int color,float radius){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(r,radius,radius,p);}
        void stroke(Canvas c,RectF r,int color,float width,float radius){p.setShader(null);p.setColor(color);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);c.drawRoundRect(r,radius,radius,p);p.setStyle(Paint.Style.FILL);}
        void line(Canvas c,float x,float y,float xx,float yy,int color,float w){p.setShader(null);p.setColor(color);p.setStrokeWidth(w);c.drawLine(x,y,xx,yy,p);}
        void text(Canvas c,String s,float x,float y,float size,int color){p.setShader(null);p.setColor(color);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);c.drawText(s,x,y,p);}
        void dot(Canvas c,float x,float y,float r,int color){p.setShader(null);p.setColor(color);c.drawCircle(x,y,r,p);}
        RectF slot(int index,float y,boolean pilot){if(standalone){if(pilot)return new RectF();if(slots==1)return new RectF(104,y+23,396,y+242);float x=COLUMN_START+index*COLUMN_STEP;return new RectF(x+1,y+21,x+96,y+174);}float x=COLUMN_START+index*COLUMN_STEP;return new RectF(x+1,y+(pilot?PILOT_TOP:MECH_TOP),x+96,y+(pilot?PILOT_BOTTOM:MECH_BOTTOM));}
        void fit(Canvas c,Bitmap b,RectF r,int alpha){
            if(b==null)return;float k=Math.min(r.width()/b.getWidth(),r.height()/b.getHeight()),w=b.getWidth()*k,h=b.getHeight()*k;p.setShader(null);p.setColor(Color.WHITE);p.setAlpha(alpha);c.drawBitmap(b,null,new RectF(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2),p);p.setAlpha(255);
        }
        void frame(Canvas c,RectF r,int color,boolean chosen){rect(c,r,0xff1a252a,6);stroke(c,r,chosen?color:0xff49606a,chosen?3:1.3f,6);RectF inner=new RectF(r);inner.inset(2,2);rect(c,inner,0xff080e12,3);
            line(c,r.left+10,r.top+3,r.right-10,r.top+3,chosen?color:0xff3b666d,2);line(c,r.left+6,r.bottom-3,r.right-6,r.bottom-3,0xff284349,2);
        }
        void board(Canvas c,float y,boolean enemy){
            int accent=enemy?RED:CYAN;rect(c,new RectF(2,y,498,y+TEAM_HEIGHT),0xff202e34,8);
            text(c,enemy?"ENEMY SQUADRON":"PLAYER HANGAR",250,y+15,12,accent);
            for(int i=0;i<slots;i++){Unit u=battle?(enemy?enemies[i]:allies[i]):null;Card m=battle?(u==null?null:u.mech):mechs[i],pilot=battle?(u==null?null:u.pilot):pilots[i];Bitmap mb=battle?(u==null?null:u.mArt):cachedImage(m),pb=battle?(u==null?null:u.pArt):cachedImage(pilot);boolean chosen=battle&&i==(enemy?target:selected)&&!finished&&u!=null&&u.alive();
                RectF mr=slot(i,y,false),pr=slot(i,y,true);frame(c,mr,accent,chosen);if(!standalone)frame(c,pr,accent,chosen);RectF mi=new RectF(mr);mi.inset(1.5f,1.5f);RectF pi=new RectF(pr);pi.inset(1.5f,1.5f);
                boolean burning=style==5&&battle&&enemy==enemySide&&src==i;boolean dead=u!=null&&u.burned;
                if(m!=null&&!dead){if(burning){c.save();c.clipRect(mi.left,mi.top,mi.right,mi.top+mi.height()*(1-progress));fit(c,mb,mi,255);c.restore();float edge=mi.top+mi.height()*(1-progress);for(int k=0;k<35;k++){float x=mi.left+seeds[k]*mi.width(),fy=edge+(seeds[k+1]-.5f)*22-progress*16;dot(c,x,fy,3+seeds[k+2]*7,0xccff5720);dot(c,x,fy-3,2+seeds[k+3]*3,0xddffe16d);}}else fit(c,mb,mi,255);}
                if(m==null)text(c,standalone?"CARD EMPTY":"MS EMPTY",mr.centerX(),mr.centerY(),10,0xff79929b);else if(dead)text(c,"DESTROYED",mr.centerX(),mr.centerY(),10,RED);
                if(!standalone){if(pilot!=null)fit(c,pb,pi,dead||burning?65:255);else text(c,"PL EMPTY",pr.centerX(),pr.centerY(),10,0xff79929b);}
                if(!battle&&MobileRules.affinity(m,pilot))text(c,"LINK +",mr.centerX(),mr.top+11,9,0xffffdc7d);
                if(battle&&u!=null){rect(c,new RectF(mr.left+2,mr.bottom-20,mr.right-2,mr.bottom-2),0xaa080e12,2);RectF hp=new RectF(mr.left+5,mr.bottom-7,mr.right-5,mr.bottom-3);rect(c,hp,0xff3b292d,1);rect(c,new RectF(hp.left,hp.top,hp.left+hp.width()*u.hp/(float)u.max,hp.bottom),accent,1);text(c,u.hp+"/"+u.max,mr.centerX(),mr.bottom-10,8,Color.WHITE);if(u.burned&&!standalone)text(c,"退避",pr.centerX(),pr.centerY(),12,0xfff4d79a);}
                else if(m!=null)text(c,"Lv."+a.gacha.level(m),mr.centerX(),mr.bottom-6,9,Color.WHITE);
                text(c,slotNumbers[i],mr.centerX(),y+TEAM_HEIGHT-5,9,chosen?accent:0xff95a4a8);
            }
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int w=View.MeasureSpec.getSize(widthSpec);int desired=Math.round(w*(battle?BATTLE_HEIGHT:FORMATION_HEIGHT)/(float)WIDTH);
            setMeasuredDimension(resolveSize(w,widthSpec),resolveSize(desired,heightSpec));
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float h=battle?BATTLE_HEIGHT:FORMATION_HEIGHT;scale=Math.min(getWidth()/(float)WIDTH,getHeight()/h);if(scale<=0)return;left=(getWidth()-500*scale)/2;top=(getHeight()-h*scale)/2;c.save();c.translate(left,top);c.scale(scale,scale);
            p.setShader(backdrop);p.setColor(Color.WHITE);c.drawRect(0,0,500,h,p);p.setShader(null);
            if(battle){board(c,2,true);board(c,ALLY_Y,false);text(c,"VS  /  TURN "+turn,250,ALLY_Y-5,12,0xffd9b671);if(style!=0){effects(c);cutIn(c);}}else board(c,3,false);
            c.restore();
        }
        void effects(Canvas c){
            if(style>=5)return;
            float sy=enemySide?2:ALLY_Y,dy=enemySide?ALLY_Y:2;
            RectF s=slot(src,sy,false),d=slot(dst,dy,false);Unit u=(enemySide?enemies:allies)[src];
            if(style==2||style==3){RectF r=style==3&&enemySide?d:s;float radius=20+progress*26;p.setShader(null);p.setColor(style==2?0xff68bfff:CYAN);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawCircle(r.centerX(),r.centerY(),radius,p);p.setStyle(Paint.Style.FILL);text(c,style==2?"GUARD":"DODGE",250,ALLY_Y-5,18,CYAN);return;}
            boolean special=style==4;
            if(special&&progress<.34f){if(u!=null)CombatFx.cinematic(c,p,u.mArt,u.pArt,u.mech.name,move,fxType,progress,WIDTH,BATTLE_HEIGHT,enemySide);return;}
            float q=CombatFx.phase(progress,special);
            CombatFx.attack(c,p,fxType,s.centerX(),s.centerY(),d.centerX(),d.centerY(),q,special,u==null?null:u.mArt);
            if(q>.45f)text(c,"-"+damage,d.centerX(),d.centerY()-18-q*15,20,0xffffe3a0);
            if(special)CombatFx.text(c,p,move,250,ALLY_Y-5,18,470,0xffffd76b);
        }
        void cutIn(Canvas c){
            if(style==4&&progress<.34f)return;
            boolean reacting=!reaction.isEmpty()&&progress>=(style==4?.70f:.50f);
            Unit u=reacting?(enemySide?allies:enemies)[dst]:(enemySide?enemies:allies)[src];
            if(u==null)return;
            if(style<5&&!reacting&&progress>(style==4?.56f:reaction.isEmpty()?.78f:.49f))return;
            boolean side=reacting?!enemySide:enemySide;
            int kind=reacting?replyKind:speechKind;
            BattleDialogue.draw(c,p,u.pilot!=null?u.pArt:u.mArt,speaker(u),reacting?reaction:spoken,BattleDialogue.TITLES[kind],side,WIDTH,BATTLE_HEIGHT);
        }
        @Override public boolean onTouchEvent(MotionEvent e){return gestures.onTouchEvent(e)||e.getActionMasked()!=MotionEvent.ACTION_CANCEL;}
        boolean handleTap(MotionEvent e,boolean longPress){
            if(scale<=0||busy||finished&&battle)return true;
            float x=(e.getX()-left)/scale,y=(e.getY()-top)/scale;int i=slots==1?0:(int)((x-COLUMN_START)/COLUMN_STEP);if(x<COLUMN_START||i<0||i>=slots)return true;
            if(!battle){boolean m=slot(i,3,false).contains(x,y),p=!standalone&&slot(i,3,true).contains(x,y);
                if(m||p){if(longPress){Card card=m?mechs[i]:pilots[i];if(card!=null)previewCard(card,null);}else chooseCard(i,m?MobileRules.MECH:MobileRules.PILOT);}
            }else{
                boolean em=slot(i,2,false).contains(x,y),ep=!standalone&&slot(i,2,true).contains(x,y),am=slot(i,ALLY_Y,false).contains(x,y),ap=!standalone&&slot(i,ALLY_Y,true).contains(x,y);
                if(em||ep||am||ap){boolean enemy=em||ep;Unit unit=(enemy?enemies:allies)[i];if(unit!=null){if(longPress){Card card=em||am?unit.mech:unit.pilot;if(card!=null)previewCard(card,null);}else if(unit.alive()){if(enemy)target=i;else selected=i;invalidate();controls();}}}
            }
            if(!longPress)performClick();return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
