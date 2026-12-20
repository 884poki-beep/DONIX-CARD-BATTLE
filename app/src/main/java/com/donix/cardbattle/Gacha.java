package com.donix.cardbattle;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.util.AtomicFile;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.util.*;
import com.donix.cardbattle.CardRules.Card;

final class Gacha {
    private final MainActivity a;
    private final AtomicFile file;
    private JSONObject data = new JSONObject();
    private String pendingCover, current;
    private boolean drawing;
    private final HashMap<String,Bitmap> cache=new HashMap<>();
    Gacha(MainActivity a){
        this.a=a;file=new AtomicFile(new File(a.store,"gacha.json"));
        try(FileInputStream in=file.openRead()){data=new JSONObject(new String(a.read(in,64L*1024*1024),"UTF-8"));}catch(FileNotFoundException ignored){}catch(Exception e){a.toast("ガチャデータを読み込めません");}
        initialize();
    }
    private void initialize(){
        try{if(data.optJSONObject("albums")==null)data.put("albums",new JSONObject());
            if(data.optJSONObject("owned")==null)data.put("owned",new JSONObject());
            if(!data.has("points"))data.put("points",10000);
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    private JSONObject albums(){return data.optJSONObject("albums");}
    private JSONObject owned(){return data.optJSONObject("owned");}
    int count(Card c){return Math.max(0,owned().optInt(c.id));}
    int points(){return Math.max(0,data.optInt("points",10000));}
    void set(JSONObject obj,String key,Object value){try{obj.put(key,value);}catch(JSONException e){throw new IllegalStateException(e);}}
    boolean save(){
        FileOutputStream out=null;
        try{out=file.startWrite();out.write(snapshot());file.finishWrite(out);return true;}
        catch(Exception e){if(out!=null)file.failWrite(out);a.toast("ガチャデータを保存できません");return false;}
    }
    byte[] snapshot()throws Exception{return data.toString().getBytes("UTF-8");}
    void win(){set(data,"points",Math.min(999999999,points()+200));save();}
    private JSONObject album(String name){
        JSONObject j=albums().optJSONObject(name);
        if(j==null){j=new JSONObject();set(j,"price",200);set(albums(),name,j);}return j;
    }
    private ArrayList<String> names(){
        LinkedHashSet<String> n=new LinkedHashSet<>();Iterator<String> i=albums().keys();while(i.hasNext())n.add(i.next());
        for(Card c:a.cards)n.add(c.series);
        ArrayList<String> sorted=new ArrayList<>(n);Collections.sort(sorted);return sorted;
    }
    private ArrayList<Card> pool(String name){ArrayList<Card> p=new ArrayList<>();for(Card c:a.cards)if(c.series.equals(name))p.add(c);return p;}
    private int collected(String name){int n=0;for(Card c:pool(name))if(count(c)>0)n++;return n;}
    void list(boolean vending){
        a.screen(vending?"ガチャを選ぶ":"アルバム一覧");a.label(a.body,"所持ポイント "+points()+" P",17,a.GOLD);
        if(!vending)a.button(a.body,"＋ アルバムを作成",this::create);
        if(vending)a.button(a.body,"筐体画像を設定",()->pickImage(31,null));
        if(names().isEmpty())a.label(a.body,"アルバムを作成してカードを登録してください。",15,a.MUTED);
        for(String n:names()){
            LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(5),a.dp(5),a.dp(5),a.dp(5));
            ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageBitmap(bitmap(album(n).optString("cover")));row.addView(image,new LinearLayout.LayoutParams(a.dp(76),a.dp(100)));
            LinearLayout col=a.vertical();row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            a.label(col,n,19,a.WHITE);a.label(col,"入手 "+collected(n)+" / "+pool(n).size()+" 種類",14,a.TEAL);
            if(vending)a.label(col,album(n).optInt("price",200)+" P / 1回",14,a.GOLD);
            row.setBackground(a.bg(a.PANEL,8));a.body.addView(row);row.setOnClickListener(v->{if(vending)machine(n);else details(n,false);});
        }
        a.button(a.body,"戻る",a::home);
    }
    void create(){
        EditText e=new EditText(a);e.setSingleLine(true);e.setHint("アルバム名");
        new AlertDialog.Builder(a).setTitle("アルバムを作成").setView(e).setPositiveButton("作成",(d,w)->{String n=e.getText().toString().trim();if(n.isEmpty()||n.length()>80||names().contains(n)){a.toast("重複しない名前（1〜80文字）を入力してください");return;}album(n);save();details(n,true);}).setNegativeButton("取消",null).show();
    }
    void chooseAlbum(EditText series){
        ArrayList<String> names=names();if(names.isEmpty()){a.toast("アルバム名を直接入力できます");return;}
        new AlertDialog.Builder(a).setTitle("収録アルバムを選択").setItems(names.toArray(new String[0]),(d,w)->series.setText(names.get(w))).setNegativeButton("取消",null).show();
    }
    void details(String n,boolean edit){
        current=n;a.screen(n+"  •  "+collected(n)+"/"+pool(n).size()+" 種類");
        ImageView jacket=new ImageView(a);jacket.setScaleType(ImageView.ScaleType.FIT_CENTER);jacket.setImageBitmap(bitmap(album(n).optString("cover")));a.body.addView(jacket,new LinearLayout.LayoutParams(-1,a.dp(210)));
        if(edit){
            a.button(a.body,"ジャケット画像を登録・変更",()->pickImage(30,n));
            a.button(a.body,"価格設定："+album(n).optInt("price",200)+" P",()->price(n));
            a.button(a.body,"登録カードをこのアルバムへ移動",()->assign(n));
        }else{a.button(a.body,"ガチャを回す",()->machine(n));a.button(a.body,"アルバム編集",()->details(n,true));}
        ArrayList<Card> p=pool(n);a.label(a.body,edit?"収録カード（編集用）":"所持カード・未入手図鑑",16,a.GOLD);
        for(int i=0;i<p.size();i+=3){
            LinearLayout row=new LinearLayout(a);a.body.addView(row);
            for(int k=i;k<Math.min(i+3,p.size());k++){Card c=p.get(k);LinearLayout tile=a.vertical();tile.setGravity(Gravity.CENTER);row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));if(edit||count(c)>0){ImageView im=a.photo(c,94,132);tile.addView(im);im.setOnClickListener(v->a.zoom(c));a.label(tile,c.name+" ×"+count(c),12,a.WHITE);}else{TextView t=a.text("？",32,a.MUTED);t.setGravity(Gravity.CENTER);t.setBackground(a.bg(a.PANEL,6));tile.addView(t,new LinearLayout.LayoutParams(a.dp(94),a.dp(132)));a.label(tile,"未入手",12,a.MUTED);}}
        }
        a.button(a.body,"戻る",()->{if(edit)details(n,false);else list(false);});
    }
    void price(String n){EditText e=new EditText(a);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setText(""+album(n).optInt("price",200));new AlertDialog.Builder(a).setTitle("1回の価格（ゲーム内ポイント）").setView(e).setPositiveButton("保存",(d,w)->{try{int p=Integer.parseInt(e.getText().toString());if(p<0||p>999999)throw new Exception();set(album(n),"price",p);save();details(n,true);}catch(Exception ex){a.toast("0〜999999を入力してください");}}).setNegativeButton("取消",null).show();}
    void assign(String n){
        ArrayList<Card> p=new ArrayList<>();for(Card c:a.cards)if(!c.series.equals(n))p.add(c);
        if(p.isEmpty()){a.toast("移動できるカードがありません");return;}
        String[] labels=new String[p.size()];boolean[] checked=new boolean[p.size()];for(int i=0;i<p.size();i++)labels[i]=p.get(i).name+" / "+p.get(i).series;
        new AlertDialog.Builder(a).setTitle("移動するカードを選択").setMultiChoiceItems(labels,checked,(d,w,v)->checked[w]=v).setPositiveButton("移動",(d,w)->{for(int i=0;i<p.size();i++)if(checked[i])p.get(i).series=n;a.save();save();details(n,true);}).setNegativeButton("取消",null).show();
    }
    private void pickImage(int req,String n){pendingCover=n;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);a.startActivityForResult(i,req);}
    void receive(int req,Uri uri){
        try{Bitmap b=a.decode(uri);if(b==null)throw new IOException();int max=req==30?800:1800;float s=Math.min(1f,max/(float)Math.max(b.getWidth(),b.getHeight()));if(s<1)b=Bitmap.createScaledBitmap(b,Math.max(1,(int)(b.getWidth()*s)),Math.max(1,(int)(b.getHeight()*s)),true);
            ByteArrayOutputStream out=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.PNG,100,out);if(out.size()>5*1024*1024)throw new IOException();
            String encoded=Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
            if(req==30&&pendingCover!=null){set(album(pendingCover),"cover",encoded);cache.clear();save();details(pendingCover,true);}
            else if(req==31){set(data,"machine",encoded);cache.clear();save();list(true);}
        }catch(Exception e){a.toast("画像を保存できませんでした");}
    }
    private Bitmap bitmap(String s){if(s==null||s.isEmpty())return null;Bitmap b=cache.get(s);if(b!=null)return b;try{byte[] raw=Base64.decode(s,Base64.DEFAULT);if(raw.length>5*1024*1024)return null;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(raw,0,raw.length,o);if(o.outWidth<1||o.outHeight<1||o.outWidth>2500||o.outHeight>2500)return null;o.inJustDecodeBounds=false;b=BitmapFactory.decodeByteArray(raw,0,raw.length,o);if(b!=null){if(cache.size()>=6)cache.clear();cache.put(s,b);}return b;}catch(Exception e){return null;}}
    void machine(String n){
        current=n;drawing=false;a.screen("CARD GACHA  /  "+n);a.label(a.body,"所持 "+points()+" P  •  "+album(n).optInt("price",200)+" P / 1回",16,a.GOLD);
        MachineView m=new MachineView(n);a.body.addView(m,new LinearLayout.LayoutParams(-1,a.dp(540)));
        a.button(a.body,"コイン投入・ハンドルを回す",()->draw(n,m));
        a.button(a.body,"筐体画像を変更",()->pickImage(31,null));
        a.button(a.body,"アルバムを見る",()->details(n,false));
        a.button(a.body,"戻る",()->list(true));
    }
    void draw(String n,MachineView m){
        if(drawing)return;ArrayList<Card> p=pool(n);int price=Math.max(0,album(n).optInt("price",200));if(p.isEmpty()){a.toast("収録カードがありません");return;}if(points()<price){a.toast("ポイント不足です。CPU対戦で勝利するか価格を変更してください");return;}
        Card c=p.get(a.random.nextInt(p.size()));int before=points(),old=count(c);
        set(data,"points",before-price);set(owned(),c.id,Math.min(999999,old+1));
        if(!save()){set(data,"points",before);set(owned(),c.id,old);return;}
        drawing=true;m.animateHandle();m.postDelayed(()->{drawing=false;if(!m.isAttachedToWindow())return;a.screen(old==0?"NEW CARD GET！":"カード GET！");ImageView im=a.photo(c,240,336);LinearLayout.LayoutParams imageParams=new LinearLayout.LayoutParams(-1,a.dp(336));imageParams.gravity=Gravity.CENTER;im.setLayoutParams(imageParams);im.setAlpha(1f);im.setVisibility(View.VISIBLE);a.body.addView(im);im.setOnClickListener(v->a.zoom(c));if(a.cardBitmap(c,240,336)==null){a.label(a.body,"画像を読み込めません。カード画像を再登録してください。",14,a.MUTED);a.button(a.body,"カード画像を再登録",()->a.repairImage(c));}a.label(a.body,c.name+"  "+c.rarity,22,a.GOLD);a.label(a.body,"所持 "+count(c)+" 枚  /  残り "+points()+" P",16,a.TEAL);a.button(a.body,"もう一回",()->machine(n));a.button(a.body,"アルバムへ",()->details(n,false));a.button(a.body,"ホーム",a::home);},600);
    }
    void ownedScreen(){a.screen("所持カード");for(Card c:a.cards)if(count(c)>0){LinearLayout r=new LinearLayout(a);r.addView(a.photo(c,68,96));LinearLayout col=a.vertical();r.addView(col);a.label(col,c.name+" ×"+count(c),18,a.WHITE);a.label(col,c.series+" / HP "+c.hp,14,a.TEAL);a.body.addView(r);r.setOnClickListener(v->a.zoom(c));}a.button(a.body,"戻る",a::home);}
    void merge(byte[] bytes,boolean empty)throws Exception{
        JSONObject incoming=new JSONObject(new String(bytes,"UTF-8"));JSONObject ia=incoming.optJSONObject("albums"),io=incoming.optJSONObject("owned");
        if(ia==null||io==null)throw new IOException("不正なガチャデータ");
        Iterator<String> keys=ia.keys();while(keys.hasNext()){String n=keys.next();JSONObject v=ia.optJSONObject(n);if(v!=null&&!albums().has(n))set(albums(),n,v);}
        for(Card c:a.cards){int n=Math.min(999999,Math.max(0,io.optInt(c.id)));if(n>count(c))set(owned(),c.id,n);}
        if(empty)set(data,"points",Math.min(999999999,Math.max(0,incoming.optInt("points",10000))));
        if(data.optString("machine").isEmpty()&&!incoming.optString("machine").isEmpty())set(data,"machine",incoming.optString("machine"));
        cache.clear();save();
    }
    final class MachineView extends View{
        final String name;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);float angle;float left,top,scale;
        MachineView(String name){super(a);this.name=name;setContentDescription("ガチャ筐体。ハンドルをタップしてカードを入手");setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
        void rect(Canvas c,float l,float t,float r,float b,int color){color(color);c.drawRect(l,t,r,b,p);}
        void round(Canvas c,float l,float t,float r,float b,float radius,int color){color(color);c.drawRoundRect(l,t,r,b,radius,radius,p);}
        void txt(Canvas c,String s,float x,float y,int size,int color){color(color);p.setTextSize(size);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);}
        void fit(Canvas c,Bitmap b,RectF dst){if(b==null)return;float s=Math.min(dst.width()/b.getWidth(),dst.height()/b.getHeight());float w=b.getWidth()*s,h=b.getHeight()*s;RectF r=new RectF(dst.centerX()-w/2,dst.centerY()-h/2,dst.centerX()+w/2,dst.centerY()+h/2);color(0xffffffff);c.drawBitmap(b,null,r,p);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);scale=Math.min(getWidth()/680f,getHeight()/2048f);left=(getWidth()-680*scale)/2;top=(getHeight()-2048*scale)/2;c.save();c.translate(left,top);c.scale(scale,scale);
            Bitmap custom=bitmap(data.optString("machine"));
            if(custom!=null){color(0xffffffff);c.drawBitmap(custom,null,new RectF(0,0,680,2048),p);}
            else{round(c,76,8,608,2040,32,0xffdfc89e);round(c,87,33,597,2017,22,0xfff2deb3);round(c,192,193,386,286,9,0xff222c3e);round(c,204,204,374,276,5,0xff1757a7);txt(c,"COIN",530,120,29,0xff174e8e);color(0xff82888b);c.drawCircle(520,240,67,p);round(c,514,195,526,282,6,0xff202020);round(c,96,443,590,1190,16,0xff67747b);round(c,110,455,576,1178,12,0xffe7e9e8);for(int y=620;y<1180;y+=190)rect(c,113,y,573,y+7,0xffbec4c6);rect(c,336,458,345,1178,0xffbec4c6);round(c,157,1212,419,1432,15,0xffb79d70);round(c,175,1238,406,1319,10,0xff005ebc);txt(c,"カード取出口",290,1287,29,0xffffffff);round(c,178,1326,408,1361,6,0xff171613);round(c,469,1341,591,1434,10,0xff005ebc);txt(c,"COIN",530,1396,25,0xffffffff);color(0xff132942);c.drawCircle(282,1586,138,p);color(0xffa98d56);c.drawCircle(215,1820,62,p);color(0xff171717);c.drawCircle(215,1820,42,p);}
            round(c,204,205,374,276,6,0xff174e96);txt(c,album(name).optInt("price",200)+" P",289,257,42,0xffffffff);
            round(c,111,457,575,1178,8,0xfff3f1e7);Bitmap cover=bitmap(album(name).optString("cover"));
            if(cover!=null)fit(c,cover,new RectF(115,462,571,1173));else{round(c,125,475,561,1160,12,0xff183746);txt(c,"DONIX",343,650,66,0xffd9b671);txt(c,"CARD BATTLE",343,728,42,0xffffffff);String shown=name.length()>12?name.substring(0,12):name;txt(c,shown,343,890,35,0xff61d4c2);txt(c,pool(name).size()+" CARDS",343,990,36,0xffffffff);}
            if(custom==null||drawing){c.save();c.rotate(angle,282,1586);color(0xff11253c);c.drawCircle(282,1586,127,p);for(int i=0;i<4;i++){double rad=i*Math.PI/2;color(0xff345674);c.drawCircle(282+(float)Math.cos(rad)*73,1586+(float)Math.sin(rad)*73,39,p);}c.restore();}
            c.restore();
        }
        void animateHandle(){android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofFloat(0,360);anim.setDuration(550);anim.addUpdateListener(v->{angle=(Float)v.getAnimatedValue();invalidate();});anim.start();}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_UP){float x=(e.getX()-left)/scale,y=(e.getY()-top)/scale;if(x>=120&&x<=435&&y>=1430&&y<=1735){performClick();Gacha.this.draw(name,this);return true;}}return true;}
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
