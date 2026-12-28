package com.donix.cardbattle;

import android.app.*; import android.os.*; import android.content.*; import android.graphics.*; import android.graphics.drawable.GradientDrawable; import android.net.Uri; import android.view.*; import android.widget.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions;
import org.json.*; import java.io.*; import java.util.*; import java.util.zip.*;
import com.donix.cardbattle.CardRules.Card;

public class MainActivity extends Activity {
    final int BG=0xff101c26, PANEL=0xff213442, GOLD=0xffd9b671, TEAL=0xff61d4c2, WHITE=0xfff0f4f5, MUTED=0xffa6b9c2;
    final ArrayList<Card> cards=new ArrayList<>(); final ArrayDeque<Uri> pending=new ArrayDeque<>(); final Random random=new Random();
    String importAlbum,editReturnAlbum; private String registeredAlbum; private boolean registeredListActive; private boolean battleCardListActive; private String battleAlbum; private int battlePage; private ScrollView screenScroll; private Runnable editReturnAction; private int editReturnY; private boolean editingExisting; int batchTotal,batchSaved,batchSkipped; boolean batchAuto; Card repairCard; Gacha gacha; BattleGame battleGame; MobileBattle mobileBattle; BattleAudio battleAudio; LinearLayout root, body; File store; TextRecognizer recognizer; Card player,enemy; int php,ehp,turn; boolean finished; int lastStun=-10; String log=""; String filter=""; boolean importing=false, transferring=false; int page=0;
    private boolean launching=true;
    private final Handler launchHandler=new Handler(Looper.getMainLooper());
    @Override public void onCreate(Bundle b){
        super.onCreate(b);setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        final long began=SystemClock.uptimeMillis();
        DonixTheme.Splash splash=new DonixTheme.Splash(this);setContentView(splash);
        // Give Android a frame to display the launch logo before reading the existing collection.
        splash.post(()->launchHandler.postDelayed(()->{
            if(isFinishing()||isDestroyed())return;
            store=new File(getFilesDir(),"cards");recoverRestore();store.mkdirs();
            recognizer=TextRecognition.getClient(new JapaneseTextRecognizerOptions.Builder().build());
            load();gacha=new Gacha(this);battleGame=new BattleGame(this);battleAudio=new BattleAudio(this);mobileBattle=new MobileBattle(this);
            launchHandler.postDelayed(()->{if(isFinishing()||isDestroyed())return;launching=false;home();},Math.max(0,850-(SystemClock.uptimeMillis()-began)));
        },100));
    }
    @Override protected void onResume(){super.onResume();if(battleAudio!=null)battleAudio.foreground(true);}
    @Override protected void onPause(){if(battleAudio!=null)battleAudio.foreground(false);super.onPause();}
    @Override protected void onDestroy(){launchHandler.removeCallbacksAndMessages(null);if(mobileBattle!=null)mobileBattle.destroyResources();if(battleAudio!=null)battleAudio.close();if(battleGame!=null)battleGame.cancel();if(recognizer!=null)recognizer.close();if(gacha!=null)gacha.releaseSound();super.onDestroy();}
    int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    GradientDrawable bg(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(dp(4),dp(4),dp(4),dp(4));return t;}
    void label(LinearLayout l,String s,int size,int color){l.addView(text(s,size,color));}
    Button button(LinearLayout l,String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PANEL));b.setSingleLine(false);b.setMaxLines(Integer.MAX_VALUE);b.setHorizontallyScrolling(false);b.setMinimumHeight(dp(52));b.setPadding(dp(12),dp(8),dp(12),dp(8));b.setOnClickListener(v->action.run());l.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
    void screen(String title){screen(title,true);}
    void screen(String title,boolean background){battleCardListActive=false;registeredListActive=false;editingExisting=false;root=vertical();root.setBackgroundColor(BG);if(background&&gacha!=null)gacha.applyBackground(root,false);root.setPadding(dp(12),dp(8),dp(12),dp(8));setContentView(root);TextView h=text("DONIX  /  CARD BATTLE",20,GOLD);h.setTypeface(null,1);root.addView(h);label(root,title,17,TEAL);ScrollView sc=new ScrollView(this);screenScroll=sc;root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));body=vertical();sc.addView(body);}
    void home(){
        if(mobileBattle!=null)mobileBattle.cancel();if(battleGame!=null)battleGame.cancel();editReturnAction=null;editReturnAlbum=null;transferring=false;gacha.leaveBook();gacha.clearShortcut();
        screen("COLLECTION  •  "+cards.size()+" 枚登録");root.removeViewAt(0);root.removeViewAt(0);
        root.setPadding(dp(8),dp(4),dp(8),dp(8));root.addView(new DonixTheme.Header(this),0,new LinearLayout.LayoutParams(-1,dp(96)));
        body.setPadding(dp(3),dp(5),dp(3),dp(6));
        DonixTheme.menu(this,body,DonixTheme.GACHA,"ガチャを回す",null,()->gacha.list(true));
        DonixTheme.menu(this,body,DonixTheme.BOOK,"アルバム",null,()->gacha.list(false));
        DonixTheme.menu(this,body,DonixTheme.CARDS,"所持カード",null,()->gacha.ownedScreen());
        DonixTheme.menu(this,body,DonixTheme.SWORD,"CPU対戦",null,()->battleGame.selectCpu());
        DonixTheme.menu(this,body,DonixTheme.MECH,"DONIX MOBILE BATTLE","機体＋パイロット",()->mobileBattle.menu());
        DonixTheme.menu(this,body,DonixTheme.VS,"DONIX CARD BATTLE","パイロットなし 5対5・1対1",()->mobileBattle.cardBattleMenu());
        DonixTheme.menu(this,body,DonixTheme.TOWER,"バトルタワー（100階）",null,()->battleGame.towerMenu());
        DonixTheme.menu(this,body,DonixTheme.GROW,"カード育成・限界突破",null,()->battleGame.selectTraining());
        DonixTheme.menu(this,body,DonixTheme.BACKUP,"バックアップ / 復元",null,this::backupMenu);
        DonixTheme.menu(this,body,DonixTheme.RESET,"リセット設定",null,()->gacha.resetMenu());
        DonixTheme.menu(this,body,DonixTheme.IMAGE,"背景画像設定",null,()->gacha.backgroundSettings());
        DonixTheme.menu(this,body,DonixTheme.SOUND,"ガチャ効果音設定",null,()->gacha.soundSettings());
        DonixTheme.menu(this,body,DonixTheme.MUSIC,"バトル共通 BGM・効果音設定",null,()->battleAudio.settings());
        DonixTheme.menu(this,body,DonixTheme.SEARCH,"登録カード検索・編集",null,this::registeredAlbumPicker);
        if(cards.isEmpty())label(body,"アルバムを作成してカードを登録してください。",16,MUTED);
    }
    void registeredAlbumPicker(){registeredAlbum=null;filter="";page=0;gacha.registeredAlbumPicker();}
    void openRegisteredAlbum(String album){registeredAlbum=album;filter="";page=0;registeredCards();}
    void registeredCards(){if(registeredAlbum==null){registeredAlbumPicker();return;}gacha.leaveBook();screen("登録カード検索・編集 / "+registeredAlbum);registeredListActive=true;int total=0;for(Card c:cards)if(registeredAlbum.equals(c.series))total++;label(body,"登録 "+total+" 枚"+(filter.isEmpty()?"":" / 検索："+filter),15,GOLD);button(body,"このアルバム内を名前で検索",()->{EditText e=new EditText(this);e.setText(filter);new AlertDialog.Builder(this).setTitle(registeredAlbum+" 内を検索").setView(e).setPositiveButton("検索",(d,w)->{filter=e.getText().toString().trim();page=0;registeredCards();}).setNegativeButton("解除",(d,w)->{filter="";page=0;registeredCards();}).show();});button(body,"カード分類を連続修正",()->{int y=scrollPosition();mobileBattle.classifyAlbum(registeredAlbum,()->{registeredCards();restoreScroll(y);});});button(body,"アルバム選択へ戻る",this::registeredAlbumPicker);
        ArrayList<Card> visible=new ArrayList<>();for(Card c:cards)if(registeredAlbum.equals(c.series)&&(filter.isEmpty()||c.name.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT))))visible.add(c);if(visible.isEmpty())label(body,filter.isEmpty()?"登録カードがありません。":"該当するカードがありません。",15,MUTED);page=Math.max(0,Math.min(page,Math.max(0,(visible.size()-1)/30)));if(visible.size()>30){label(body,"ページ "+(page+1)+" / "+((visible.size()+29)/30),14,TEAL);if(page>0)button(body,"前の30枚",()->{page--;registeredCards();});}for(Card c:visible.subList(Math.min(page*30,visible.size()),Math.min((page+1)*30,visible.size()))){LinearLayout r=new LinearLayout(this);r.setPadding(dp(6),dp(6),dp(6),dp(6));r.setGravity(Gravity.CENTER_VERTICAL);r.setBackground(bg(PANEL,8));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.setMargins(0,dp(5),0,dp(5));body.addView(r,rp);r.addView(photo(c,68,96));LinearLayout col=vertical();r.addView(col,new LinearLayout.LayoutParams(0,-2,1));label(col,c.name,18,WHITE);label(col,c.series+" / 所持 "+gacha.count(c)+" / 勝利 "+c.wins,13,MUTED);label(col,"種別："+MobileRules.LABELS[MobileRules.type(c)],13,TEAL);label(col,"Lv."+gacha.level(c)+" / HP "+gacha.battleHp(c)+" / 攻撃 "+gacha.battleAttack(c),14,TEAL);r.setOnClickListener(v->editFrom(c,this::registeredCards));}if((page+1)*30<visible.size())button(body,"次の30枚",()->{page++;registeredCards();});
    }
    Bitmap rotateCard(Bitmap b,int angle){if(b==null||angle%360==0)return b;Matrix matrix=new Matrix();matrix.postRotate(angle);return Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),matrix,true);}
    Bitmap cleanCardBitmap(Card c,int w,int h){Bitmap b=rawCardBitmap(c,w,h);if(b==null)return null;try{return CardImage.trim(b);}catch(RuntimeException e){return b;}}
    Bitmap viewingBitmap(Card c,int w,int h){return rotateCard(cleanCardBitmap(c,w,h),c.viewRotation);}
    Bitmap cardBitmap(Card c,int w,int h){Bitmap b=viewingBitmap(c,w,h);return b!=null&&b.getWidth()>b.getHeight()?rotateCard(b,90):b;}
    Bitmap rawCardBitmap(Card c,int w,int h){File f=new File(store,c.id+".jpg");if(!f.isFile()||f.length()==0)return null;try{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),o);int sample=1;while(o.outWidth/(sample*2)>=Math.max(1,w)&&o.outHeight/(sample*2)>=Math.max(1,h))sample*=2;o.inSampleSize=sample;o.inJustDecodeBounds=false;Bitmap b=BitmapFactory.decodeFile(f.getPath(),o);if(b!=null)return b;try(InputStream in=new FileInputStream(f)){return BitmapFactory.decodeStream(in);}}catch(Exception e){return null;}}
    ImageView photo(Card c,int w,int h){ImageView im=new ImageView(this);im.setLayoutParams(new LinearLayout.LayoutParams(dp(w),dp(h)));im.setScaleType(ImageView.ScaleType.FIT_CENTER);Bitmap b=cardBitmap(c,dp(w),dp(h));if(b!=null)im.setImageBitmap(b);else{im.setBackgroundColor(PANEL);im.setImageResource(android.R.drawable.ic_menu_gallery);im.setContentDescription("画像が見つかりません");}im.setAlpha(1f);if(gacha!=null&&gacha.count(c)==0){ColorMatrix cm=new ColorMatrix();cm.setSaturation(0);im.setColorFilter(new ColorMatrixColorFilter(cm));}return im;}
    ImageView battlePhoto(Card c,int w,int h){ImageView im=new ImageView(this);im.setLayoutParams(new LinearLayout.LayoutParams(dp(w),dp(h)));im.setScaleType(ImageView.ScaleType.FIT_CENTER);Bitmap b=viewingBitmap(c,dp(Math.max(w,h)),dp(Math.max(w,h)));if(b!=null)im.setImageBitmap(b);else{im.setBackgroundColor(PANEL);im.setImageResource(android.R.drawable.ic_menu_gallery);im.setContentDescription("画像が見つかりません");}im.setAlpha(1f);if(gacha!=null&&gacha.count(c)==0){ColorMatrix cm=new ColorMatrix();cm.setSaturation(0);im.setColorFilter(new ColorMatrixColorFilter(cm));}return im;}
    void writeCardImage(Card c,Bitmap b)throws IOException{android.util.AtomicFile af=new android.util.AtomicFile(new File(store,c.id+".jpg"));FileOutputStream out=null;try{out=af.startWrite();if(!b.compress(Bitmap.CompressFormat.JPEG,100,out))throw new IOException("画像保存失敗");af.finishWrite(out);out=null;}catch(Exception e){if(out!=null)af.failWrite(out);throw new IOException(e);}}
    void repairImage(Card c){repairCard=c;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,32);}
    void reread(Card c){Bitmap b=viewingBitmap(c,1200,1700);if(b==null){toast("先に画像を再登録してください");return;}screen("カードを再認識中…");recognizeCard(b,parsed->{parsed.id=c.id;parsed.series=c.series;parsed.wins=c.wins;parsed.viewRotation=c.viewRotation;if(parsed.name.isEmpty())parsed.name=c.name;if(parsed.hp==0)parsed.hp=c.hp;if(parsed.move1.isEmpty()){parsed.move1=c.move1;parsed.attack1=c.attack1;}if(parsed.move2.isEmpty()){parsed.move2=c.move2;parsed.attack2=c.attack2;}if(parsed.attribute.equals("無"))parsed.attribute=c.attribute;if(parsed.rarity.isEmpty())parsed.rarity=c.rarity;if(parsed.number.isEmpty())parsed.number=c.number;if(parsed.effect.equals("なし"))parsed.effect=c.effect;if(parsed.cost==0)parsed.cost=c.cost;edit(c,false,parsed);});}
    interface CardCallback { void accept(Card c); }
    void recognizeCard(Bitmap b,CardCallback done){
        recognizer.process(InputImage.fromBitmap(b,0)).addOnSuccessListener(t->{Card c=CardRules.parse(t.getText());done.accept(c);}).addOnFailureListener(e->done.accept(new Card()));
    }
    void pickAlbum(String album){pickAlbum(album,true);}
    void pickAlbum(String album,boolean automatic){importAlbum=album;batchAuto=automatic;editReturnAlbum=album;gacha.leaveBook();pick();}
    void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);startActivityForResult(i,10);}
    void albumEdit(Card c,String album){editFrom(c,()->gacha.details(album,true));}
    void ownedEdit(Card c){editFrom(c,gacha::ownedScreen);}
    int scrollPosition(){return screenScroll==null?0:screenScroll.getScrollY();}
    void restoreScroll(int y){ScrollView target=screenScroll;if(target==null)return;target.post(()->{if(target==screenScroll)target.scrollTo(0,Math.max(0,y));});}
    void editFrom(Card c,Runnable destination){editReturnAlbum=null;editReturnAction=destination;editReturnY=scrollPosition();gacha.leaveBook();edit(c,false);}
    void afterCardEdit(){editingExisting=false;Runnable destination=editReturnAction;int y=editReturnY;editReturnAction=null;editReturnY=0;if(destination!=null){destination.run();restoreScroll(y);}else if(editReturnAlbum!=null){String n=editReturnAlbum;editReturnAlbum=null;gacha.details(n,true);}else registeredCards();}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null){if(req==10){importAlbum=null;batchAuto=false;editReturnAlbum=null;}return;}if(req==BattleAudio.PICK_MUSIC){battleAudio.receive(data);return;}if(req==10){pending.clear();if(data.getClipData()!=null){for(int j=0;j<data.getClipData().getItemCount();j++)pending.add(data.getClipData().getItemAt(j).getUri());}else if(data.getData()!=null)pending.add(data.getData());batchTotal=pending.size();batchSaved=0;batchSkipped=0;nextImport();}else if(req==20&&data.getData()!=null)exportZip(data.getData());else if(req==21&&data.getData()!=null)restoreZip(data.getData());else if((req==30||req==31||req==33||req==34||req==35||req==36)&&data.getData()!=null)gacha.receive(req,data.getData());else if(req==32&&data.getData()!=null&&repairCard!=null){Card c=repairCard;repairCard=null;try{Bitmap b=decodeCard(data.getData());if(b==null)throw new IOException();writeCardImage(c,b);toast("画像を更新しました");edit(c,false);}catch(Exception e){toast("画像を更新できません");edit(c,false);}}}
    boolean canAutoSave(Card c){return c.name!=null&&!c.name.trim().isEmpty();}
    void continueImport(){new Handler(Looper.getMainLooper()).post(this::nextImport);}
    void nextImport(){Uri uri=pending.poll();if(uri==null){importing=false;String n=importAlbum;importAlbum=null;batchAuto=false;editReturnAlbum=null;if(n!=null){gacha.details(n,false);new AlertDialog.Builder(this).setTitle("一括登録完了").setMessage(batchTotal+" 枚選択 / "+batchSaved+" 枚登録 / "+batchSkipped+" 枚スキップ・失敗").setPositiveButton("閉じる",null).show();}else home();return;}importing=true;screen("カード読み取り中 "+(batchTotal-pending.size())+" / "+batchTotal);label(body,"登録 "+batchSaved+" 枚 / スキップ "+batchSkipped+" 枚",15,TEAL);if(importAlbum!=null)label(body,"登録先："+importAlbum,16,GOLD);Card target=new Card();target.id=UUID.randomUUID().toString();try{Bitmap b=decodeCard(uri);if(b==null)throw new IOException("画像を開けません");writeCardImage(target,b);float k=Math.min(1f,1800f/Math.max(b.getWidth(),b.getHeight()));Bitmap ocr=k<1?Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*k)),Math.max(1,Math.round(b.getHeight()*k)),true):b;Bitmap clean=CardImage.trim(ocr);recognizeCard(clean,c->{c.id=target.id;if(importAlbum!=null)c.series=importAlbum;GrowthRules.init(c);if(batchAuto&&canAutoSave(c)){cards.add(c);if(save()){batchSaved++;continueImport();}else{cards.remove(c);edit(c,true);}}else edit(c,true);});}catch(Exception e){new File(store,target.id+".jpg").delete();batchSkipped++;toast("画像の読み込みに失敗しました");continueImport();}}
    Bitmap decode(Uri uri)throws IOException{return decodeLimited(uri,1800);}
    Bitmap decodeCard(Uri uri)throws IOException{return decodeLimited(uri,3000);}
    Bitmap decodeLimited(Uri uri,int limit)throws IOException{if(Build.VERSION.SDK_INT>=28){return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{int w=info.getSize().getWidth(),h=info.getSize().getHeight();float k=Math.min(1f,(float)limit/Math.max(w,h));decoder.setTargetSize(Math.max(1,(int)(w*k)),Math.max(1,(int)(h*k)));decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);});}BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>limit)o.inSampleSize*=2;o.inJustDecodeBounds=false;try(InputStream in=getContentResolver().openInputStream(uri)){return BitmapFactory.decodeStream(in,null,o);}}
    EditText field(String name,String value,boolean num){label(body,name,13,MUTED);EditText e=new EditText(this);e.setTextColor(WHITE);e.setSingleLine(true);e.setText(value);if(num)e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);body.addView(e);return e;}
    String val(EditText e){return e.getText().toString().trim();}int number(EditText e){return CardRules.integer(val(e));}
    boolean validOptionalStat(EditText e){String v=val(e);if(v.isEmpty())return true;try{int n=Integer.parseInt(v);return n>=0&&n<=999999;}catch(NumberFormatException ex){return false;}}
    void edit(Card c,boolean fresh){edit(c,fresh,c);}
    void edit(Card c,boolean fresh,Card draft){
        screen(fresh?"カード登録 / 残り "+pending.size()+" 枚":"カード編集");editingExisting=!fresh;
        ImageView im=photo(c,150,210);if(fresh)im.clearColorFilter();body.addView(im);im.setOnClickListener(v->zoom(c));
        button(body,"カードの向き・横向き鑑賞設定",()->showCard(c,()->{Bitmap b=cardBitmap(c,dp(150),dp(210));if(b!=null)im.setImageBitmap(b);}));
        EditText n=field("名前",draft.name,false),series=field("アルバム",draft.series,false);
        if(fresh&&importAlbum!=null)series.setEnabled(false);else button(body,"収録アルバムを選択",()->gacha.chooseAlbum(series));
        final int[] chosenType={c.mobileType};
        Button type=button(body,"",()->{});
        Runnable refreshType=()->{
            Card preview=new Card();preview.name=val(n);preview.series=fresh&&importAlbum!=null?importAlbum:val(series);preview.raw=draft.raw;preview.mobileType=chosenType[0];
            type.setText("カード種別："+(chosenType[0]==0?"自動（"+MobileRules.LABELS[MobileRules.type(preview)]+"）":MobileRules.LABELS[chosenType[0]]));
        };
        type.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("機体・パイロットの分類").setSingleChoiceItems(MobileRules.LABELS,chosenType[0],(d,w)->{chosenType[0]=w;refreshType.run();d.dismiss();}).setNegativeButton("戻る",null).show());
        android.text.TextWatcher typeWatcher=new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){refreshType.run();}public void afterTextChanged(android.text.Editable e){}};
        n.addTextChangedListener(typeWatcher);series.addTextChangedListener(typeWatcher);refreshType.run();
        label(body,"HP・攻撃力はレベルに応じて自動設定。必殺技はLv.5から5レベルごとに習得します。",14,MUTED);
        button(body,"保存",()->{
            if(val(n).isEmpty()){toast("カード名を入力してください");return;}
            c.name=val(n);c.series=fresh&&importAlbum!=null?importAlbum:val(series).isEmpty()?"未分類":val(series);
            int oldType=c.mobileType;c.mobileType=chosenType[0];
            if(fresh)c.skillTheme="";GrowthRules.init(c);
            if(fresh)cards.add(c);if(!save()){c.mobileType=oldType;if(fresh)cards.remove(c);return;}
            if(fresh){batchSaved++;continueImport();}else afterCardEdit();
        });
        if(!fresh){
            button(body,"カード画像を再登録（所持枚数維持）",()->repairImage(c));
            button(body,"カードを削除",()->confirmDelete(c,this::afterCardEdit,()->{if(gacha.count(c)>0)im.clearColorFilter();}));
        }
        button(body,fresh?"この画像をスキップ":"戻る",()->{if(fresh){new File(store,c.id+".jpg").delete();batchSkipped++;continueImport();}else afterCardEdit();});
    }
    void zoom(Card c){showCard(c,null);}
    void showCard(Card c,Runnable changed){
        Bitmap source=cleanCardBitmap(c,3000,3000);if(source==null){toast("画像がありません");return;}
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        LinearLayout panel=vertical();panel.setBackgroundColor(0xff101820);panel.setPadding(dp(8),dp(8),dp(8),dp(8));
        TextView title=text(c.name.isEmpty()?"カード鑑賞":c.name,18,GOLD);title.setGravity(Gravity.CENTER);panel.addView(title);
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);panel.addView(image,new LinearLayout.LayoutParams(-1,0,1));
        final int[] rotation={c.viewRotation};Runnable refresh=()->{image.setImageBitmap(rotateCard(source,rotation[0]));if(gacha!=null&&cards.contains(c)&&gacha.count(c)==0){ColorMatrix cm=new ColorMatrix();cm.setSaturation(0);image.setColorFilter(new ColorMatrixColorFilter(cm));}else image.clearColorFilter();};
        refresh.run();LinearLayout controls=new LinearLayout(this);panel.addView(controls);
        Button left=new Button(this);left.setText("↶ 左90°");controls.addView(left,new LinearLayout.LayoutParams(0,dp(52),1));left.setOnClickListener(v->{rotation[0]=(rotation[0]+270)%360;refresh.run();});
        Button right=new Button(this);right.setText("右90° ↷");controls.addView(right,new LinearLayout.LayoutParams(0,dp(52),1));right.setOnClickListener(v->{rotation[0]=(rotation[0]+90)%360;refresh.run();});
        Button keep=new Button(this);keep.setText("向きを保存");controls.addView(keep,new LinearLayout.LayoutParams(0,dp(52),1));keep.setOnClickListener(v->{int previous=c.viewRotation;c.viewRotation=rotation[0];if(cards.contains(c)&&!save()){c.viewRotation=previous;return;}toast("鑑賞時の向きを保存しました");if(changed!=null)changed.run();});
        button(panel,"スカウターを見る",()->Scouter.show(this,c,rotateCard(source,rotation[0]),rotation[0]));
        button(panel,"閉じる",dialog::dismiss);dialog.setContentView(panel);dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);
    }
    void confirmDelete(Card c,Runnable after){confirmDelete(c,after,after);}
    void confirmDelete(Card c,Runnable after,Runnable onReturn){
        if(!cards.contains(c))return;
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle("カード削除").setMessage(c.name+" を登録から削除しますか？\n画像・所持枚数・戦績も削除され、ガチャから出なくなります。").setPositiveButton("削除する",(d,w)->{gacha.clearShortcut();int index=cards.indexOf(c);if(index<0)return;cards.remove(index);if(!save()){cards.add(index,c);return;}gacha.forgetCard(c);new File(store,c.id+".jpg").delete();toast("カードを削除しました");after.run();}).setNegativeButton("戻る",(d,w)->{gacha.deleteBack(c);onReturn.run();}).setOnCancelListener(d->{gacha.deleteBack(c);onReturn.run();}).create();
        dlg.setCanceledOnTouchOutside(false);dlg.show();
    }
    void choose(boolean second){
        if(second&&player!=null){randomBattle(player);return;}
        battleGame.cancel();
        if(!battleGame.training()&&cards.size()<2){toast("カードを2枚以上登録してください");return;}
        boolean has=false;for(Card c:cards)if(gacha.count(c)>0){has=true;break;}
        if(!has){toast("先にガチャでカードを入手してください");gacha.list(true);return;}
        battleAlbum=null;battlePage=0;gacha.battleAlbumPicker();
    }
    void openBattleAlbum(String album){battleAlbum=album;battlePage=0;showBattleCards();}
    void showBattleCards(){
        if(battleAlbum==null){choose(false);return;}
        gacha.leaveBook();screen(battleGame.modeTitle()+" / "+battleAlbum);battleCardListActive=true;
        ArrayList<Card> available=new ArrayList<>();for(Card c:cards)if(battleAlbum.equals(c.series)&&gacha.count(c)>0)available.add(c);
        battlePage=Math.max(0,Math.min(battlePage,Math.max(0,(available.size()-1)/30)));
        label(body,"使用可能 "+available.size()+" 種類"+(battleGame.training()?" / 育成カードを選択":" / 対戦相手は自動抽選"),14,GOLD);
        button(body,"アルバム選択へ戻る",()->choose(false));
        if(available.isEmpty())label(body,"入手済みカードがありません。",15,MUTED);
        if(available.size()>30){label(body,"ページ "+(battlePage+1)+" / "+((available.size()+29)/30),14,TEAL);if(battlePage>0)button(body,"前の30枚",()->{battlePage--;showBattleCards();});}
        for(Card c:available.subList(Math.min(battlePage*30,available.size()),Math.min((battlePage+1)*30,available.size()))){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(6),dp(6),dp(6),dp(6));row.setBackground(bg(PANEL,8));
            ImageView image=battlePhoto(c,68,96);row.addView(image);image.setOnClickListener(v->zoom(c));
            LinearLayout col=vertical();row.addView(col,new LinearLayout.LayoutParams(0,-2,1));label(col,c.name,18,WHITE);label(col,"Lv."+gacha.level(c)+" / HP "+gacha.battleHp(c)+" / 勝利 "+c.wins,13,MUTED);label(col,"攻撃 "+gacha.battleAttack(c)+" / 必殺技 "+GrowthRules.learned(c,gacha.level(c)).size()+" 種",14,TEAL);
            Button select=new Button(this);select.setText(battleGame.training()?"育成":"対戦");row.addView(select,new LinearLayout.LayoutParams(-2,dp(48)));select.setOnClickListener(v->selectBattleCard(c));row.setOnClickListener(v->selectBattleCard(c));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.setMargins(0,dp(5),0,dp(5));body.addView(row,rp);
        }
        if((battlePage+1)*30<available.size())button(body,"次の30枚",()->{battlePage++;showBattleCards();});
    }
    void selectBattleCard(Card c){if(battleGame.training())battleGame.trainingCard(c);else randomBattle(c);}
    void randomBattle(Card c){
        if(c==null||!cards.contains(c)||gacha.count(c)<=0){toast("入手済みカードを選択してください");choose(false);return;}
        ArrayList<Card> opponents=new ArrayList<>();for(Card other:cards)if(!other.id.equals(c.id))opponents.add(other);
        if(opponents.isEmpty()){toast("対戦相手となるカードを登録してください");return;}
        start(c,opponents.get(random.nextInt(opponents.size())));
    }
    void start(Card p,Card e){player=p;enemy=e;battleGame.start(p,e);}
    JSONObject json(Card c)throws JSONException{return new JSONObject().put("id",c.id).put("name",c.name).put("series",c.series).put("rarity",c.rarity).put("raw",c.raw).put("number",c.number).put("wins",c.wins).put("viewRotation",c.viewRotation).put("skillTheme",c.skillTheme).put("mobileType",c.mobileType).put("scouterX",c.scouterX).put("scouterY",c.scouterY).put("scouterW",c.scouterW).put("scouterH",c.scouterH);}
    Card fromJson(JSONObject o)throws JSONException{Card c=new Card();c.id=o.getString("id");c.name=o.getString("name");c.series=o.optString("series","未分類");c.rarity=o.optString("rarity");c.number=o.optString("number");c.raw=o.optString("raw");c.skillTheme=o.optString("skillTheme","");c.mobileType=Math.max(0,Math.min(3,o.optInt("mobileType")));c.wins=Math.max(0,o.optInt("wins"));int rotation=o.optInt("viewRotation",0);c.viewRotation=rotation==90||rotation==180||rotation==270?rotation:0;c.scouterX=Math.max(0,Math.min(999,o.optInt("scouterX")));c.scouterY=Math.max(0,Math.min(999,o.optInt("scouterY")));c.scouterW=Math.max(0,Math.min(1000-c.scouterX,o.optInt("scouterW")));c.scouterH=Math.max(0,Math.min(1000-c.scouterY,o.optInt("scouterH")));if(!c.id.matches("[a-f0-9-]{36}")||c.name.trim().isEmpty())throw new JSONException("不正なカードデータ");GrowthRules.init(c);return c;}
    byte[] bytes()throws Exception{JSONArray a=new JSONArray();for(Card c:cards)a.put(json(c));return a.toString().getBytes("UTF-8");}
    byte[] read(InputStream in,long max)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;long size=0;while((n=in.read(buf))!=-1){size+=n;if(size>max)throw new IOException("データが大きすぎます");b.write(buf,0,n);}return b.toByteArray();}
    void copy(InputStream in,OutputStream out,long max)throws IOException{byte[] buf=new byte[32768];int n;long size=0;while((n=in.read(buf))!=-1){size+=n;if(size>max)throw new IOException("データが大きすぎます");out.write(buf,0,n);}}
    ArrayList<Card> parseList(byte[] b)throws Exception{JSONArray a=new JSONArray(new String(b,"UTF-8"));ArrayList<Card> list=new ArrayList<>();HashSet<String> ids=new HashSet<>();for(int i=0;i<a.length();i++){Card c=fromJson(a.getJSONObject(i));if(!ids.add(c.id))throw new IOException("重複ID");list.add(c);}return list;}
    boolean save(){android.util.AtomicFile f=new android.util.AtomicFile(new File(store,"collection.json"));FileOutputStream out=null;try{out=f.startWrite();out.write(bytes());f.finishWrite(out);return true;}catch(Exception e){if(out!=null)f.failWrite(out);toast("保存に失敗しました");return false;}}
    void load(){android.util.AtomicFile f=new android.util.AtomicFile(new File(store,"collection.json"));if(!f.getBaseFile().exists()&&!new File(store,"collection.json.bak").exists())return;try(FileInputStream in=f.openRead()){cards.addAll(parseList(read(in,64L*1024*1024)));}catch(Exception e){toast("保存データを読み込めませんでした");}}
    void backupMenu(){if(battleAudio.importingMusic){toast("BGM取り込み中です。完了後にバックアップしてください");return;}screen("BACKUP");label(body,"全カード画像・名前・向き・OCR原文・戦績・アルバム表紙・ガチャ表紙・筐体・アプリ背景・ガチャ背景・所持枚数・ポイント・ガチャ価格・育成・タワー記録・機体分類・部隊編成・カード単体5対5/1対1編成・BGM音楽ファイル本体・BGMと効果音の音量をZIPに保存します。復元時は追加復元と完全復元を選べます。",15,MUTED);button(body,"全データバックアップを保存（ZIP）",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/zip");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"DONIX_CARD_BATTLE_backup.zip");startActivityForResult(i,20);});button(body,"バックアップを復元（追加・完全）",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,21);});button(body,"戻る",this::home);}
    void exportZip(Uri uri){if(battleAudio.importingMusic){toast("BGM取り込み中です");return;}transferring=true;screen("バックアップ作成中");final ArrayList<Card> snapshot=new ArrayList<>(cards);final byte[] gachaBackup,audioBackup;try{audioBackup=battleAudio.backupSettings();gachaBackup=gacha.snapshot();if(gachaBackup.length>64L*1024*1024)throw new IOException("設定容量超過");}catch(Exception e){toast("ガチャデータを保存できません");home();return;}new Thread(()->{File music=null;try{music=battleAudio.musicForBackup();try(OutputStream stream=getContentResolver().openOutputStream(uri,"w");ZipOutputStream z=new ZipOutputStream(stream)){JSONArray a=new JSONArray();for(Card c:snapshot)a.put(json(c));byte[] metadata=a.toString().getBytes("UTF-8");if(metadata.length>64L*1024*1024)throw new IOException("カード情報容量超過");long total=metadata.length+(long)gachaBackup.length+audioBackup.length+(music==null?0:music.length());for(Card c:snapshot){File f=new File(store,c.id+".jpg");if(!f.isFile()||f.length()>30L*1024*1024)throw new IOException("画像がありません、または容量超過");total+=f.length();}if(total>3L*1024*1024*1024||snapshot.size()>19998)throw new IOException("バックアップ容量超過");z.putNextEntry(new ZipEntry("collection.json"));z.write(metadata);z.closeEntry();z.putNextEntry(new ZipEntry("gacha.json"));z.write(gachaBackup);z.closeEntry();z.putNextEntry(new ZipEntry(BattleAudio.AUDIO_JSON));z.write(audioBackup);z.closeEntry();if(music!=null){z.putNextEntry(new ZipEntry(BattleAudio.AUDIO_FILE));try(InputStream in=new FileInputStream(music)){copy(in,z,BattleAudio.MAX_MUSIC);}z.closeEntry();}for(Card c:snapshot){File f=new File(store,c.id+".jpg");if(!f.exists())throw new IOException("画像がありません");z.putNextEntry(new ZipEntry(c.id+".jpg"));try(InputStream in=new FileInputStream(f)){copy(in,z,30L*1024*1024);}z.closeEntry();}z.finish();z.flush();}}catch(Exception e){runOnUiThread(()->{toast("バックアップに失敗しました。BGMのアクセス権・容量も確認してください");home();});return;}finally{if(music!=null&&getCacheDir().equals(music.getParentFile()))music.delete();}runOnUiThread(()->{toast("全データバックアップ完了（BGM含む）");home();});}).start();}
    void restoreZip(Uri uri){if(battleAudio.importingMusic){toast("BGM取り込み中です");return;}transferring=true;screen("バックアップ確認中");new Thread(()->{File temp=new File(getFilesDir(),"restore-"+UUID.randomUUID());if(!temp.mkdirs()){runOnUiThread(()->{toast("復元用フォルダを作成できません");home();});return;}try(InputStream stream=getContentResolver().openInputStream(uri);ZipInputStream z=new ZipInputStream(stream)){ZipEntry entry;byte[] data=null;long total=0;int count=0;HashSet<String> entries=new HashSet<>();while((entry=z.getNextEntry())!=null){if(++count>20002)throw new IOException("項目が多すぎます");String n=entry.getName();if(!entries.add(n))throw new IOException("重複ファイル");if(n.equals("collection.json")){data=read(z,64L*1024*1024);total+=data.length;}else if(n.equals("gacha.json")){File f=new File(temp,n);try(OutputStream out=new FileOutputStream(f)){copy(z,out,64L*1024*1024);}total+=f.length();}else if(n.equals(BattleAudio.AUDIO_JSON)||n.equals(BattleAudio.AUDIO_FILE)){File f=new File(temp,n);try(OutputStream out=new FileOutputStream(f)){copy(z,out,n.equals(BattleAudio.AUDIO_JSON)?65536:BattleAudio.MAX_MUSIC);}total+=f.length();}else if(n.matches("[a-f0-9-]{36}\\.jpg")){File f=new File(temp,n);try(OutputStream out=new FileOutputStream(f)){copy(z,out,30L*1024*1024);}total+=f.length();}else if(!entry.isDirectory())throw new IOException("不明なファイル");if(total>3L*1024*1024*1024)throw new IOException("容量超過");z.closeEntry();}if(data==null)throw new IOException("データがありません");BattleAudio.validateBackup(temp);ArrayList<Card> list=parseList(data);File gfile=new File(temp,"gacha.json");if(gfile.exists()){try(InputStream gin=new FileInputStream(gfile)){JSONObject gj=new JSONObject(new String(read(gin,64L*1024*1024),"UTF-8"));if(gj.optJSONObject("albums")==null||gj.optJSONObject("owned")==null)throw new IOException("不正なガチャデータ");}}for(Card c:list){File f=new File(temp,c.id+".jpg");BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),opt);if(opt.outWidth<=0||opt.outHeight<=0)throw new IOException("画像がありません");}final byte[] collectionData=data;runOnUiThread(()->new AlertDialog.Builder(this).setTitle("復元方法を選択").setMessage(list.size()+" 枚のカードが含まれています。"+(new File(temp,BattleAudio.AUDIO_FILE).exists()?"\nBGMファイルあり":"")+"\n追加：現在のデータを維持（BGM未設定なら復元）。\n完全：現在のデータをバックアップ時点の状態に置き換えます。").setNeutralButton("完全復元",(d,w)->{if(!gfile.exists()){clean(temp);toast("旧形式のため完全復元できません。追加復元をご利用ください");home();return;}new AlertDialog.Builder(this).setTitle("完全復元の確認").setMessage("現在のカード・アルバム・ポイント・入手状況・BGMと音量をすべてバックアップの内容で置き換えます。現在の状態を残したい場合は先に別のバックアップを保存してください。").setPositiveButton("置き換える",(dd,ww)->fullRestore(temp,collectionData,list)).setNegativeButton("取消",(dd,ww)->{clean(temp);home();}).setOnCancelListener(dd->{clean(temp);home();}).show();}).setPositiveButton("追加復元",(d,w)->{int added=0;boolean wasEmpty=cards.isEmpty();HashSet<String> ids=new HashSet<>();for(Card c:cards)ids.add(c.id);for(Card c:list){if(ids.contains(c.id))continue;File target=new File(store,c.id+".jpg");try(InputStream in=new FileInputStream(new File(temp,c.id+".jpg"));OutputStream out=new FileOutputStream(target)){copy(in,out,30L*1024*1024);cards.add(c);ids.add(c.id);added++;}catch(Exception e){target.delete();}}save();boolean gOk=true;if(gfile.exists()){try(InputStream gin=new FileInputStream(gfile)){gacha.merge(read(gin,64L*1024*1024),wasEmpty);}catch(Exception e){gOk=false;}}final int addedCount=added;final boolean gachaOk=gOk;screen("BGM設定を復元中");new Thread(()->{boolean changed=false,ok=true;try{changed=battleAudio.addBackup(temp);}catch(Exception e){ok=false;}clean(temp);final boolean audioChanged=changed,audioOk=ok;runOnUiThread(()->{if(audioChanged)battleAudio.reloadFromStore();toast(addedCount+" 枚を追加しました"+(gachaOk?"":" / ガチャデータ復元失敗")+(audioOk?"":" / BGM復元失敗"));home();});}).start();}).setNegativeButton("取消",(d,w)->{clean(temp);home();}).setOnCancelListener(d->{clean(temp);home();}).show());}catch(Exception e){clean(temp);runOnUiThread(()->{toast("復元できません：バックアップを確認してください");home();});}}).start();}
    void recoverRestore(){
        File previous=new File(getFilesDir(),"cards-previous");
        if(!store.exists()&&previous.isDirectory())previous.renameTo(store);
    }
    void fullRestore(File staged,byte[] collectionData,ArrayList<Card> validated){
        transferring=true;screen("全データを復元中");
        new Thread(()->{
            File previous=new File(getFilesDir(),"cards-previous");
            boolean movedOld=false,installed=false;
            try{
                File metadata=new File(staged,"collection.json");try(FileOutputStream out=new FileOutputStream(metadata)){out.write(collectionData);out.getFD().sync();}
                if(previous.exists()){
                    if(!store.isDirectory())throw new IOException("以前の復元データが残っています");
                    clean(previous);if(previous.exists())throw new IOException("以前の復元フォルダを整理できません");
                }
                if(!store.renameTo(previous))throw new IOException("既存データを退避できません");movedOld=true;
                if(!staged.renameTo(store))throw new IOException("復元データを配置できません");installed=true;
                runOnUiThread(()->{
                    cards.clear();cards.addAll(validated);if(gacha!=null)gacha.releaseSound();gacha=new Gacha(this);battleAudio.reloadFromStore();filter="";page=0;player=null;enemy=null;finished=true;
                    // Keep the previous store until the new store has been loaded.
                    new Thread(()->{clean(previous);runOnUiThread(()->{toast("全データの完全復元が完了しました");home();});}).start();
                });
            }catch(Exception e){
                if(!installed&&movedOld&&!store.exists())previous.renameTo(store);
                clean(staged);
                runOnUiThread(()->{toast("完全復元に失敗しました。元データを確認してください");home();});
            }
        }).start();
    }
    void clean(File dir){File[] files=dir.listFiles();if(files!=null)for(File f:files)f.delete();dir.delete();}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onBackPressed(){if(launching){finish();return;}if(transferring){toast("処理中です");return;}if(importing){toast("保存またはスキップを選択してください");return;}if(editingExisting){afterCardEdit();return;}if(mobileBattle!=null&&mobileBattle.back())return;if(battleGame!=null&&battleGame.active){battleGame.back();return;}if(battleCardListActive){choose(false);return;}if(registeredListActive){registeredAlbumPicker();return;}if(gacha!=null&&gacha.backBook())return;home();}
}
