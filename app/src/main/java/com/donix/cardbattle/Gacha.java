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
    private final MainActivity a; private GachaSound sound;
    private final AtomicFile file;
    private JSONObject data = new JSONObject();
    private String pendingCover, current, lastMachine; private boolean coverFromMachine;
    private boolean drawing, readingBook; private int deleteBackCount; private String deleteBackCard; private int bookPage;
    private final HashMap<String,Bitmap> cache=new HashMap<>();
    Gacha(MainActivity a){
        this.a=a;file=new AtomicFile(new File(a.store,"gacha.json"));
        try(FileInputStream in=file.openRead()){data=new JSONObject(new String(a.read(in,64L*1024*1024),"UTF-8"));}catch(FileNotFoundException ignored){}catch(Exception e){a.toast("ガチャデータを読み込めません");}
        initialize();
        if(finishAlbumRename())finishAlbumDelete();
    }
    private void initialize(){
        try{if(data.optJSONObject("albums")==null)data.put("albums",new JSONObject());
            if(data.optJSONObject("owned")==null)data.put("owned",new JSONObject());
            if(!data.has("points"))data.put("points",10000);if(data.optJSONObject("growth")==null)data.put("growth",new JSONObject());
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
    void clearShortcut(){deleteBackCount=0;deleteBackCard=null;}
    void deleteBack(Card c){
        if(!c.id.equals(deleteBackCard)){deleteBackCount=0;deleteBackCard=c.id;}
        deleteBackCount++;
        if(deleteBackCount==5){int previous=points();set(data,"points",99999999);if(save())a.toast("99999999 P 獲得！");else set(data,"points",previous);}
        else if(deleteBackCount==7){JSONObject old=owned();JSONObject next=new JSONObject();Iterator<String> keys=old.keys();while(keys.hasNext()){String k=keys.next();set(next,k,old.optInt(k));}for(Card card:a.cards)set(next,card.id,Math.max(1,count(card)));set(data,"owned",next);if(save())a.toast("全カード入手！");else set(data,"owned",old);clearShortcut();}
    }
    void forgetCard(Card c){int old=count(c);Object oldGrowth=growth().opt(c.id);owned().remove(c.id);growth().remove(c.id);if(!save()){if(old>0)set(owned(),c.id,old);restoreKey(growth(),c.id,oldGrowth);}clearShortcut();}
    void resetMenu(){
        leaveBook();clearShortcut();a.screen("リセット設定");a.label(a.body,"登録画像・アルバム・カード能力は削除しません。",15,a.MUTED);
        a.label(a.body,"所持ポイント "+points()+" P",16,a.GOLD);
        a.button(a.body,"入手リセット（全カード未入手）",()->new AlertDialog.Builder(a).setTitle("入手リセット").setMessage("すべての所持枚数を0に戻します。カード登録・ポイント・戦績は残ります。").setPositiveButton("リセット",(d,w)->{JSONObject old=owned();set(data,"owned",new JSONObject());if(save())a.toast("入手状況をリセットしました");else set(data,"owned",old);resetMenu();}).setNegativeButton("戻る",null).show());
        a.button(a.body,"ポイントリセット（10000 P）",()->new AlertDialog.Builder(a).setTitle("ポイントリセット").setMessage("所持ポイントを初期値の10000 Pに戻します。カードの入手状況は変更しません。").setPositiveButton("リセット",(d,w)->{int old=points();set(data,"points",10000);if(save())a.toast("ポイントをリセットしました");else set(data,"points",old);resetMenu();}).setNegativeButton("戻る",null).show());
        a.button(a.body,"戻る",a::home);
    }
    private JSONObject growth(){return data.optJSONObject("growth");}
    int xp(Card c){JSONObject g=growth().optJSONObject(c.id);return g==null?0:Math.max(0,Math.min(9900,g.optInt("xp")));}
    int level(Card c){return 1+xp(c)/100;}
    int breaks(Card c){JSONObject g=growth().optJSONObject(c.id);return g==null?0:Math.max(0,Math.min(10,g.optInt("breaks")));}
    double growthMultiplier(Card c){return 1+.018*(level(c)-1)+(level(c)>=5?.10*breaks(c):0);}
    int battleHp(Card c){return (int)Math.round(GrowthRules.BASE_HP*growthMultiplier(c));}
    int battleAttack(Card c){return (int)Math.round(GrowthRules.BASE_ATTACK*growthMultiplier(c));}
    int towerBest(){return Math.max(0,Math.min(100,data.optInt("towerBest")));}
    int towerFloor(){return Math.max(1,Math.min(101,data.optInt("towerFloor",1)));}
    private JSONObject growthValue(int xp,int breaks){JSONObject g=new JSONObject();set(g,"xp",xp);set(g,"breaks",breaks);return g;}
    private void restoreKey(JSONObject j,String key,Object old){if(old==null)j.remove(key);else set(j,key,old);}
    boolean limitBreak(Card c){
        if(count(c)<2||breaks(c)>=10||level(c)<5)return false;
        int old=count(c);Object oldGrowth=growth().opt(c.id);set(owned(),c.id,old-1);
        set(growth(),c.id,growthValue(xp(c),breaks(c)+1));
        if(save())return true;set(owned(),c.id,old);restoreKey(growth(),c.id,oldGrowth);return false;
    }
    boolean restartTower(){Object old=data.opt("towerFloor");set(data,"towerFloor",1);if(save())return true;restoreKey(data,"towerFloor",old);return false;}
    boolean battleReward(Card c,int reward,int experience,int clearedFloor){
        Object oldGrowth=growth().opt(c.id),oldFloor=data.opt("towerFloor"),oldBest=data.opt("towerBest");int oldPoints=points();
        set(data,"points",(int)Math.min(999999999L,(long)oldPoints+reward));
        set(growth(),c.id,growthValue(Math.min(9900,xp(c)+experience),breaks(c)));
        if(clearedFloor>0){set(data,"towerBest",Math.max(towerBest(),clearedFloor));set(data,"towerFloor",Math.min(101,Math.max(towerFloor(),clearedFloor+1)));}
        if(save())return true;set(data,"points",oldPoints);restoreKey(growth(),c.id,oldGrowth);restoreKey(data,"towerFloor",oldFloor);restoreKey(data,"towerBest",oldBest);return false;
    }
    private String formationKey(String scope,int mode){
        if(mode==1)return scope==null?"soloAllFormation":"soloFormation";
        if(mode==5)return scope==null?"squadAllFormation":"squadFormation";
        return scope==null?"mobileAllFormation":"mobileFormation";
    }
    JSONArray mobileFormation(String scope){return mobileFormation(scope,0);}
    JSONArray mobileFormation(String scope,int mode){
        JSONObject target=scope==null?data:album(scope);
        JSONArray stored=target.optJSONArray(formationKey(scope,mode));
        return stored==null?new JSONArray():stored;
    }
    boolean saveMobileFormation(String scope,JSONArray formation){return saveMobileFormation(scope,0,formation);}
    boolean saveMobileFormation(String scope,int mode,JSONArray formation){
        JSONObject target=scope==null?data:album(scope);String key=formationKey(scope,mode);
        Object previous=target.opt(key);if(previous instanceof JSONArray&&previous.toString().equals(formation.toString()))return true;set(target,key,formation);
        if(save())return true;restoreKey(target,key,previous);return false;
    }
    boolean mobileReward(Collection<Card> participants,int reward,int experience){
        LinkedHashMap<String,Object> previous=new LinkedHashMap<>();int oldPoints=points();
        for(Card c:participants){if(c==null||previous.containsKey(c.id)||count(c)==0)continue;previous.put(c.id,growth().opt(c.id));set(growth(),c.id,growthValue(Math.min(9900,xp(c)+experience),breaks(c)));}
        set(data,"points",(int)Math.min(999999999L,(long)oldPoints+reward));
        if(save())return true;set(data,"points",oldPoints);for(Map.Entry<String,Object> e:previous.entrySet())restoreKey(growth(),e.getKey(),e.getValue());return false;
    }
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
    void battleAlbumPicker(){
        leaveBook();a.screen(a.battleGame.modeTitle()+" / アルバム選択");
        a.label(a.body,a.battleGame.training()?"育成するカードのアルバムを選択してください。":"使用するカードのアルバムを選択してください。",15,a.WHITE);
        boolean any=false;
        for(String n:names()){
            int ownedCount=collected(n);if(ownedCount==0)continue;any=true;
            LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(7),a.dp(7),a.dp(7),a.dp(7));row.setBackground(a.bg(a.PANEL,8));
            row.addView(new AlbumCover(n),new LinearLayout.LayoutParams(a.dp(78),a.dp(104)));
            LinearLayout col=a.vertical();col.setPadding(a.dp(10),0,0,0);row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            a.label(col,n,18,a.WHITE);a.label(col,"使用可能 "+ownedCount+" / "+pool(n).size()+" 種類",14,a.TEAL);
            TextView arrow=a.text("›",25,a.GOLD);row.addView(arrow,new LinearLayout.LayoutParams(a.dp(24),-2));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,a.dp(4),0,a.dp(4));a.body.addView(row,lp);
            row.setOnClickListener(v->a.openBattleAlbum(n));
        }
        if(!any)a.label(a.body,"先にガチャでカードを入手してください。",15,a.MUTED);
        a.button(a.body,"戻る",()->a.battleGame.selectionBack());
    }
    void registeredAlbumPicker(){
        leaveBook();a.screen("登録カード検索・編集 / アルバム選択");
        a.label(a.body,"編集するアルバムを選択してください。",15,a.WHITE);
        ArrayList<String> choices=names();
        if(choices.isEmpty())a.label(a.body,"アルバムがありません。",15,a.MUTED);
        for(String n:choices){
            int size=pool(n).size();
            LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(7),a.dp(7),a.dp(7),a.dp(7));row.setBackground(a.bg(a.PANEL,8));
            row.addView(new AlbumCover(n),new LinearLayout.LayoutParams(a.dp(78),a.dp(104)));
            LinearLayout col=a.vertical();col.setPadding(a.dp(10),0,0,0);row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            a.label(col,n,18,a.WHITE);a.label(col,"登録 "+size+" 枚 / 入手 "+collected(n)+" 種類",14,a.TEAL);
            TextView arrow=a.text("›",25,a.GOLD);row.addView(arrow,new LinearLayout.LayoutParams(a.dp(24),-2));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,a.dp(4),0,a.dp(4));a.body.addView(row,lp);
            row.setOnClickListener(v->a.openRegisteredAlbum(n));
        }
        a.button(a.body,"ホームへ戻る",a::home);
    }
    void list(boolean vending){
        if(!finishAlbumRename()||!finishAlbumDelete()){a.toast("アルバム変更を保存できません。空き容量を確認してください");return;}
        readingBook=false;if(vending){ArrayList<String> available=names();if(!available.isEmpty()){machine(available.contains(lastMachine)?lastMachine:available.get(0));return;}}a.screen(vending?"ガチャを選ぶ":"アルバム一覧");a.label(a.body,"所持ポイント "+points()+" P",17,a.GOLD);
        if(!vending)a.button(a.body,"＋ アルバムを作成",this::create);
        if(vending&&data.optString("machine").isEmpty())a.button(a.body,"初回のみ：固定筐体画像を登録",()->pickImage(31,null));
        if(names().isEmpty())a.label(a.body,"アルバムを作成してカードを登録してください。",15,a.MUTED);
        for(String n:names()){
            LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(5),a.dp(5),a.dp(5),a.dp(5));
            if(vending){ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageBitmap(bitmap(album(n).optString("cover")));row.addView(image,new LinearLayout.LayoutParams(a.dp(76),a.dp(100)));}else{row.addView(new AlbumCover(n),new LinearLayout.LayoutParams(a.dp(98),a.dp(130)));}
            LinearLayout col=a.vertical();row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
            a.label(col,n,19,a.WHITE);a.label(col,"入手 "+collected(n)+" / "+pool(n).size()+" 種類",14,a.TEAL);
            if(vending)a.label(col,album(n).optInt("price",200)+" P / 1回",14,a.GOLD);
            row.setBackground(a.bg(a.PANEL,8));a.body.addView(row);row.setOnClickListener(v->{if(vending)machine(n);else details(n,false);});
        }
        a.button(a.body,"戻る",a::home);
    }
    boolean blue(String n){return "blue".equals(album(n).optString("machineType"));}
    String machineLabel(String n){return blue(n)?"青・白タイプ":"従来タイプ";}
    Bitmap blueMachine(){return bitmap(data.optString("machineBlue"));}
    void chooseMachine(String n,boolean fromMachine){
        String[] types={"従来タイプ","青・白タイプ"+(blueMachine()==null?"（初回画像登録）":"")};
        new AlertDialog.Builder(a).setTitle("ガチャ筐体を選択").setSingleChoiceItems(types,blue(n)?1:0,(d,w)->{
            Object old=album(n).opt("machineType");set(album(n),"machineType",w==1?"blue":"classic");
            if(!save()){restoreKey(album(n),"machineType",old);return;}d.dismiss();
            if(fromMachine)machine(n);else details(n,true);
            if(w==1&&blueMachine()==null)pickImage(36,n,fromMachine);
        }).setNegativeButton("戻る",null).show();
    }
    void create(){
        LinearLayout form=a.vertical();form.setPadding(a.dp(16),a.dp(8),a.dp(16),0);
        EditText e=new EditText(a);e.setSingleLine(true);e.setHint("アルバム名");form.addView(e);
        a.label(form,"ガチャ筐体",14,a.MUTED);RadioGroup types=new RadioGroup(a);types.setOrientation(RadioGroup.VERTICAL);
        RadioButton classic=new RadioButton(a);classic.setId(View.generateViewId());classic.setText("従来タイプ");types.addView(classic);
        RadioButton blue=new RadioButton(a);blue.setId(View.generateViewId());blue.setText("青・白タイプ"+(blueMachine()==null?"（初回画像登録）":""));types.addView(blue);types.check(classic.getId());form.addView(types);
        new AlertDialog.Builder(a).setTitle("アルバムを作成").setView(form).setPositiveButton("作成",(d,w)->{
            String n=e.getText().toString().trim();if(n.isEmpty()||n.length()>80||names().contains(n)){a.toast("重複しない名前（1〜80文字）を入力してください");return;}
            boolean useBlue=types.getCheckedRadioButtonId()==blue.getId();set(album(n),"machineType",useBlue?"blue":"classic");if(!save()){albums().remove(n);return;}details(n,true);
            if(useBlue&&blueMachine()==null)pickImage(36,n);
        }).setNegativeButton("取消",null).show();
    }
    void chooseAlbum(EditText series){
        ArrayList<String> names=names();if(names.isEmpty()){a.toast("アルバム名を直接入力できます");return;}
        new AlertDialog.Builder(a).setTitle("収録アルバムを選択").setItems(names.toArray(new String[0]),(d,w)->series.setText(names.get(w))).setNegativeButton("取消",null).show();
    }
    // A small journal makes renaming recoverable across the two atomic JSON files.
    private boolean finishAlbumRename(){
        JSONObject pending=data.optJSONObject("pendingAlbumRename");if(pending==null)return true;
        String from=pending.optString("from"),to=pending.optString("to");
        if(from.isEmpty()||to.isEmpty()||from.equals(to)){data.remove("pendingAlbumRename");return save();}
        boolean changed=false;
        for(Card c:a.cards)if(from.equals(c.series)){c.series=to;changed=true;}
        if(changed&&!a.save())return false;
        // Save even when there are no matching cards: a previous failed collection
        // write may already have updated the in-memory names.
        if(!changed&&!a.save())return false;
        data.remove("pendingAlbumRename");
        if(!save()){set(data,"pendingAlbumRename",pending);return false;}
        return true;
    }
    void renameAlbum(String oldName){
        if(!finishAlbumRename()||!finishAlbumDelete()){a.toast("前回のアルバム変更を保存できません。空き容量を確認してください");return;}
        EditText input=new EditText(a);input.setSingleLine(true);input.setText(oldName);input.selectAll();
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle("アルバム名を変更").setMessage("カード・表紙画像・価格・所持枚数・育成記録を引き継ぎます。").setView(input)
            .setPositiveButton("変更",null).setNegativeButton("戻る",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String newName=input.getText().toString().trim();
            if(newName.equals(oldName)){dialog.dismiss();return;}
            if(newName.isEmpty()||newName.length()>80){input.setError("1〜80文字で入力してください");return;}
            if(names().contains(newName)){input.setError("同じ名前のアルバムが存在します");return;}
            Object oldSettings=albums().opt(oldName);
            JSONObject settings=oldSettings instanceof JSONObject?(JSONObject)oldSettings:new JSONObject();
            if(!settings.has("price"))set(settings,"price",200);
            JSONObject pending=new JSONObject();set(pending,"from",oldName);set(pending,"to",newName);
            set(albums(),newName,settings);albums().remove(oldName);set(data,"pendingAlbumRename",pending);
            if(!save()){albums().remove(newName);restoreKey(albums(),oldName,oldSettings);data.remove("pendingAlbumRename");return;}
            boolean complete=finishAlbumRename();
            if(oldName.equals(current))current=newName;
            if(oldName.equals(lastMachine))lastMachine=newName;
            if(oldName.equals(pendingCover))pendingCover=newName;
            cache.clear();dialog.dismiss();
            a.toast(complete?"アルバム名を変更しました":"名前変更の保存が未完了です。次回起動時に再試行します");
            details(newName,true);
        }));
        dialog.show();
    }
    // Persist intent first; apply collection changes before removing image files.
    // Replaying this journal after an interrupted write is idempotent.
    private boolean finishAlbumDelete(){
        JSONObject job=data.optJSONObject("pendingAlbumDelete");if(job==null)return true;
        String n=job.optString("name"),destination=job.optString("destination");
        boolean erase=job.optBoolean("erase");
        JSONArray array=job.optJSONArray("ids");
        if(n.isEmpty()||array==null||(!erase&&(destination.isEmpty()||destination.equals(n))))return false;
        HashSet<String> ids=new HashSet<>();for(int i=0;i<array.length();i++){String id=array.optString(i);if(id.matches("[a-f0-9-]{36}"))ids.add(id);}
        ArrayList<Card> before=new ArrayList<>(a.cards);ArrayList<Card> moved=new ArrayList<>();
        if(erase)a.cards.removeIf(c->ids.contains(c.id)&&n.equals(c.series));
        else for(Card c:a.cards)if(ids.contains(c.id)&&n.equals(c.series)){c.series=destination;moved.add(c);}
        if(!a.save()){if(erase){a.cards.clear();a.cards.addAll(before);}else for(Card c:moved)c.series=n;return false;}
        albums().remove(n);
        if(!erase&&!ids.isEmpty())album(destination);
        if(erase){
            // Only remove IDs no longer present in the saved collection.
            for(Card c:a.cards)ids.remove(c.id);
            for(String id:ids){owned().remove(id);growth().remove(id);}
            for(String key:new String[]{"mobileAllFormation","soloAllFormation","squadAllFormation"})removeDeletedFromFormation(data,key,ids);
            Iterator<String> keys=albums().keys();while(keys.hasNext()){JSONObject settings=albums().optJSONObject(keys.next());if(settings!=null)for(String key:new String[]{"mobileFormation","soloFormation","squadFormation"})removeDeletedFromFormation(settings,key,ids);}
            for(String id:ids){File f=new File(a.store,id+".jpg");if(f.exists()&&!f.delete()){a.toast("画像ファイルを削除できません");return false;}}
        }
        data.remove("pendingAlbumDelete");
        if(!save()){set(data,"pendingAlbumDelete",job);return false;}
        if(n.equals(current))current=null;if(n.equals(lastMachine))lastMachine=null;if(n.equals(pendingCover))pendingCover=null;
        cache.clear();clearShortcut();readingBook=false;return true;
    }
    private void removeDeletedFromFormation(JSONObject owner,String key,Set<String> ids){
        JSONArray arr=owner.optJSONArray(key);if(arr==null)return;
        for(int i=0;i<arr.length();i++){JSONObject slot=arr.optJSONObject(i);if(slot==null)continue;for(String role:new String[]{"mech","pilot"})if(ids.contains(slot.optString(role)))set(slot,role,"");}
    }
    void deleteAlbum(String n){
        if(!finishAlbumRename()||!finishAlbumDelete()){a.toast("前回のアルバム変更を保存できません");return;}
        if(!names().contains(n))return;
        int total=pool(n).size();String destination=n.equals("未分類")?"未分類（移動）":"未分類";
        if(total==0){confirmAlbumDelete(n,true,destination);return;}
        new AlertDialog.Builder(a).setTitle("アルバムを削除")
            .setMessage(n+"\n登録カード "+total+" 種類\n削除方法を選択してください。")
            .setPositiveButton("カードも削除",(d,w)->confirmAlbumDelete(n,true,destination))
            .setNeutralButton("カードを残す",(d,w)->confirmAlbumDelete(n,false,destination))
            .setNegativeButton("取消",null).show();
    }
    private void confirmAlbumDelete(String n,boolean erase,String destination){
        int total=pool(n).size();
        String message=erase?n+" を削除します。\n収録カード "+total+" 種類の画像・所持枚数・育成・戦績も削除されます。\nバックアップがなければ元に戻せません。":n+" を削除し、収録カード "+total+" 種類を「"+destination+"」へ移動します。画像・所持枚数・育成・戦績は残ります。";
        new AlertDialog.Builder(a).setTitle(erase?"完全削除の確認":"アルバムのみ削除の確認")
            .setMessage(message+"\nアルバム表紙・ガチャ表紙・価格・専用編成は削除されます。")
            .setNegativeButton("取消",null).setPositiveButton("削除する",(d,w)->{
                if(!finishAlbumRename()||!finishAlbumDelete())return;
                JSONArray ids=new JSONArray();for(Card c:pool(n))ids.put(c.id);
                JSONObject job=new JSONObject();set(job,"name",n);set(job,"erase",erase);set(job,"destination",destination);set(job,"ids",ids);set(data,"pendingAlbumDelete",job);
                if(!save()){data.remove("pendingAlbumDelete");return;}
                if(finishAlbumDelete()){a.toast("アルバムを削除しました");list(false);}
                else{a.toast("削除処理の保存が未完了です。次回起動時に再試行します");a.home();}
            }).show();
    }
    void details(String n,boolean edit){
        readingBook=false;current=n;if(!edit){closedBook(n);return;}a.screen(n+"  •  アルバム編集");
        a.button(a.body,"アルバム名を変更",()->renameAlbum(n));
        Button remove=a.button(a.body,"アルバムを削除",()->deleteAlbum(n));remove.setTextColor(0xffff8c85);
        a.button(a.body,"ガチャ筐体："+machineLabel(n),()->chooseMachine(n,false));if(blue(n)&&blueMachine()==null)a.button(a.body,"青・白筐体画像を初回登録",()->pickImage(36,n));
        a.label(a.body,"アルバム表紙",16,a.GOLD);a.body.addView(new AlbumCover(n),new LinearLayout.LayoutParams(-1,a.dp(250)));a.button(a.body,"アルバム表紙を登録・変更",()->pickImage(33,n));a.button(a.body,"標準表紙に戻す",()->{album(n).remove("albumCover");cache.clear();save();details(n,true);});a.label(a.body,"ガチャ表紙画像（アルバム表紙とは別）",16,a.GOLD);ImageView jacket=new ImageView(a);jacket.setScaleType(ImageView.ScaleType.FIT_CENTER);jacket.setImageBitmap(bitmap(album(n).optString("cover")));a.body.addView(jacket,new LinearLayout.LayoutParams(-1,a.dp(160)));
        if(edit){
            a.button(a.body,"ガチャ表紙画像を変更",()->pickImage(30,n));
            a.button(a.body,"価格設定："+album(n).optInt("price",200)+" P",()->price(n));
            a.button(a.body,"＋ このアルバムにカードをまとめて登録",()->a.pickAlbum(n));a.button(a.body,"＋ 分類を確認しながらカード登録",()->a.pickAlbum(n,false));a.button(a.body,"カード分類を連続修正",()->{int y=a.scrollPosition();a.mobileBattle.classifyAlbum(n,()->{details(n,true);a.restoreScroll(y);});});a.button(a.body,"登録カードをこのアルバムへ移動",()->assign(n));
        }else{a.button(a.body,"ガチャを回す",()->machine(n));a.button(a.body,"アルバム編集",()->details(n,true));}
        ArrayList<Card> p=pool(n);a.label(a.body,edit?"収録カード（編集用）":"所持カード・未入手図鑑",16,a.GOLD);
        for(int i=0;i<p.size();i+=3){
            LinearLayout row=new LinearLayout(a);a.body.addView(row);
            for(int k=i;k<Math.min(i+3,p.size());k++){Card c=p.get(k);LinearLayout tile=a.vertical();tile.setGravity(Gravity.CENTER);row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));if(edit||count(c)>0){ImageView im=a.photo(c,94,132);tile.addView(im);im.setOnClickListener(v->{if(edit)a.albumEdit(c,n);else a.zoom(c);});a.label(tile,c.name+(count(c)>0?" ×"+count(c):" / 未入手"),12,count(c)>0?a.WHITE:a.MUTED);if(edit){Button del=new Button(a);del.setText("削除");del.setTextSize(12);tile.addView(del,new LinearLayout.LayoutParams(-1,a.dp(43)));del.setOnClickListener(v->{int y=a.scrollPosition();a.confirmDelete(c,()->{details(n,true);a.restoreScroll(y);});});}}else{TextView t=a.text("？",32,a.MUTED);t.setGravity(Gravity.CENTER);t.setBackground(a.bg(a.PANEL,6));tile.addView(t,new LinearLayout.LayoutParams(a.dp(94),a.dp(132)));a.label(tile,"未入手",12,a.MUTED);}}
        }
        a.button(a.body,"戻る",()->{if(edit)details(n,false);else list(false);});
    }

    void closedBook(String n){
        readingBook=true;current=n;bookPage=-1;a.screen(n+"  •  "+collected(n)+"/"+pool(n).size()+" 種類");
        AlbumCover cover=new AlbumCover(n);a.body.addView(cover,new LinearLayout.LayoutParams(-1,a.dp(430)));cover.setContentDescription(n+" のアルバムを開く");cover.setOnClickListener(v->animateOpen(n,cover));
        a.button(a.body,"アルバムを開く",()->animateOpen(n,cover));a.button(a.body,"アルバム編集・表紙登録",()->details(n,true));a.button(a.body,"アルバム名を変更",()->renameAlbum(n));a.button(a.body,"＋ このアルバムにカードをまとめて登録",()->a.pickAlbum(n));a.button(a.body,"ガチャを回す",()->machine(n));a.button(a.body,"アルバム一覧へ",()->list(false));
    }
    void animateOpen(String n,AlbumCover cover){if(!cover.isEnabled())return;cover.setEnabled(false);cover.setPivotX(cover.getWidth()*0.16f);cover.animate().rotationY(-70).setDuration(200).withEndAction(()->{if(cover.isAttachedToWindow())openBook(n,0,0);}).start();}
    void leaveBook(){readingBook=false;}
    boolean backBook(){if(!readingBook)return false;if(bookPage>=0)closedBook(current);else list(false);return true;}
    void openBook(String n,int index,int direction){
        readingBook=true;current=n;ArrayList<Card> p=pool(n);int pages=Math.max(1,(p.size()+5)/6);bookPage=Math.min(pages-1,Math.max(0,index));int selected=bookPage;
        a.screen(n+"  •  "+collected(n)+"/"+p.size()+" 種類");
        BinderPage pageView=new BinderPage(n,p,selected,pages);a.body.addView(pageView,new LinearLayout.LayoutParams(-1,a.dp(465)));
        pageView.setCameraDistance(a.dp(2200));if(direction!=0){pageView.setRotationY(direction>0?65f:-65f);pageView.setAlpha(.82f);pageView.turning=true;pageView.post(()->{pageView.setPivotX(direction>0?pageView.getWidth():0);pageView.setPivotY(pageView.getHeight()/2f);pageView.animate().rotationY(0).alpha(1f).setDuration(260).withEndAction(()->pageView.turning=false).start();});}else{pageView.setRotationY(14);pageView.animate().rotationY(0).setDuration(180).start();}
        LinearLayout nav=new LinearLayout(a);a.body.addView(nav);
        Button prev=new Button(a);prev.setText("◀ 前");prev.setEnabled(selected>0);nav.addView(prev,new LinearLayout.LayoutParams(0,a.dp(52),1));prev.setOnClickListener(v->pageView.turnTo(selected-1));
        TextView label=a.text((selected+1)+" / "+pages,16,a.GOLD);label.setGravity(Gravity.CENTER);nav.addView(label,new LinearLayout.LayoutParams(0,a.dp(52),1));label.setOnClickListener(v->{String[] labels=new String[pages];for(int i=0;i<pages;i++)labels[i]="ページ "+(i+1);new AlertDialog.Builder(a).setTitle("ページを選択").setItems(labels,(d,w)->pageView.turnTo(w)).show();});
        Button next=new Button(a);next.setText("次 ▶");next.setEnabled(selected+1<pages);nav.addView(next,new LinearLayout.LayoutParams(0,a.dp(52),1));next.setOnClickListener(v->pageView.turnTo(selected+1));
        a.label(a.body,"ページを左へスライド：次へ / 右へ：前へ・タップで拡大",12,a.MUTED);
        a.button(a.body,"アルバムを閉じる",()->{closedBook(n);bookPage=-1;});
        a.button(a.body,"アルバム一覧へ",()->list(false));
    }
    abstract class BookArt extends View{
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        BookArt(){super(a);}
        void rect(Canvas c,RectF r,int color,float radius){pen.setShader(null);pen.setStyle(Paint.Style.FILL);pen.setColor(color);c.drawRoundRect(r,radius,radius,pen);}
        void stroke(Canvas c,RectF r,int color,float width,float radius){pen.setShader(null);pen.setColor(color);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(width);c.drawRoundRect(r,radius,radius,pen);pen.setStyle(Paint.Style.FILL);}
        void text(Canvas c,String s,float x,float y,float size,int color,boolean serif){pen.setShader(null);pen.setStyle(Paint.Style.FILL);pen.setTypeface(serif?Typeface.create("serif",Typeface.BOLD):Typeface.DEFAULT_BOLD);pen.setTextSize(size);pen.setColor(color);pen.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,pen);}
        void fit(Canvas c,Bitmap b,RectF dst){if(b==null)return;float k=Math.min(dst.width()/b.getWidth(),dst.height()/b.getHeight());float w=b.getWidth()*k,h=b.getHeight()*k;pen.setShader(null);pen.setColor(Color.WHITE);pen.setStyle(Paint.Style.FILL);c.drawBitmap(b,null,new RectF(dst.centerX()-w/2,dst.centerY()-h/2,dst.centerX()+w/2,dst.centerY()+h/2),pen);}
        float begin(Canvas c,float w,float h){float scale=Math.min(getWidth()/w,getHeight()/h);c.save();c.translate((getWidth()-w*scale)/2,(getHeight()-h*scale)/2);c.scale(scale,scale);return scale;}
    }
    final class AlbumCover extends BookArt{
        final String name;final Bitmap custom;
        AlbumCover(String n){name=n;custom=bitmap(album(n).optString("albumCover"));}
        @Override protected void onDraw(Canvas c){super.onDraw(c);begin(c,600,800);if(custom!=null){fit(c,custom,new RectF(0,0,600,800));c.restore();return;}
            rect(c,new RectF(5,8,595,795),0xff090f1e,24);rect(c,new RectF(61,12,590,786),0xff102342,18);
            pen.setShader(new LinearGradient(65,0,585,800,new int[]{0xff273e68,0xff0b1b35,0xff112a4b},null,Shader.TileMode.CLAMP));pen.setStyle(Paint.Style.FILL);c.drawRoundRect(new RectF(70,22,580,775),16,16,pen);pen.setShader(null);
            rect(c,new RectF(8,15,72,787),0xff14294b,20);stroke(c,new RectF(76,30,574,765),0xffd9b671,4,12);stroke(c,new RectF(87,42,563,753),0xff94703b,2,8);
            for(int y:new int[]{65,220,580,735})rect(c,new RectF(9,y,70,y+12),0xffd9b671,2);
            for(float x:new float[]{84,526})for(float y:new float[]{39,716}){rect(c,new RectF(x,y,x+39,y+39),0xffb88c3f,5);pen.setColor(0xffffdfa0);c.drawCircle(x+19,y+19,8,pen);}
            text(c,"♛",326,190,80,0xffd9b671,true);text(c,"CARD",326,270,68,0xffe3bf73,true);text(c,"ALBUM",326,344,68,0xffe3bf73,true);text(c,"✦",326,415,44,0xffd9b671,true);
            for(int i=-1;i<=1;i++){c.save();c.rotate(i*15,326,530);RectF card=new RectF(270+i*43,450,382+i*43,610);rect(c,card,0xff0b172d,8);stroke(c,card,0xffd9b671,4,8);text(c,"✧",card.centerX(),card.centerY()+17,51,0xffe3bf73,true);c.restore();}
            String title=name.length()>15?name.substring(0,15)+"…":name;text(c,title,326,681,29,0xfff1dc9f,false);
            rect(c,new RectF(470,372,600,461),0xff142949,14);stroke(c,new RectF(474,376,596,457),0xffb59358,2,12);pen.setColor(0xffd9b671);c.drawCircle(534,416,19,pen);c.restore();
        }
    }
    final class BinderPage extends BookArt{
        final String name;final ArrayList<Card> cards;final int page,pages;final Bitmap[] images=new Bitmap[6];float scale=1,dx,dy,startX,startY;boolean horizontal,verticalGesture,turning;
        BinderPage(String n,ArrayList<Card> p,int page,int pages){name=n;cards=p;this.page=page;this.pages=pages;setContentDescription(n+" ページ "+(page+1)+" / "+pages);for(int i=0;i<6;i++){int k=page*6+i;if(k<p.size())images[i]=a.cardBitmap(p.get(k),260,360);}}
        RectF pocket(int i){int col=i%3,row=i/3;float x=58+col*198,y=93+row*326;return new RectF(x,y,x+184,y+302);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);scale=Math.min(getWidth()/680f,getHeight()/800f);dx=(getWidth()-680*scale)/2;dy=(getHeight()-800*scale)/2;begin(c,680,800);
            rect(c,new RectF(4,7,676,793),0xff0b1930,16);stroke(c,new RectF(9,12,671,788),0xffb79759,2,14);
            rect(c,new RectF(41,29,657,771),0xff22272c,9);rect(c,new RectF(47,34,652,764),0xff30363b,7);
            for(int y:new int[]{117,400,690}){rect(c,new RectF(15,y,55,y+25),0xff697078,9);stroke(c,new RectF(16,y+2,53,y+23),0xffc9cdd0,2,8);}
            text(c,name.length()>22?name.substring(0,22)+"…":name,350,72,24,0xffe0c68b,false);
            for(int i=0;i<6;i++){RectF r=pocket(i);rect(c,r,0xff171c20,7);stroke(c,r,0xff6a737b,2,7);stroke(c,new RectF(r.left+5,r.top+7,r.right-5,r.bottom-9),0xff40494f,1,4);
                int k=page*6+i;if(k>=cards.size())continue;Card card=cards.get(k);RectF art=new RectF(r.left+6,r.top+8,r.right-6,r.bottom-47);
                if(count(card)>0){if(images[i]!=null)fit(c,images[i],art);else text(c,"画像なし",art.centerX(),art.centerY(),20,0xffa6b9c2,false);
                    String title=card.name.length()>10?card.name.substring(0,10)+"…":card.name;text(c,title,r.centerX(),r.bottom-25,15,0xffecedf1,false);text(c,"×"+count(card),r.centerX(),r.bottom-7,14,0xffd9b671,false);
                 }else{if(images[i]!=null){ColorMatrix cm=new ColorMatrix();cm.setSaturation(0);pen.setColorFilter(new ColorMatrixColorFilter(cm));fit(c,images[i],art);pen.setColorFilter(null);}else{rect(c,art,0xff24323b,5);text(c,"画像なし",art.centerX(),art.centerY(),18,0xffa6b9c2,false);}text(c,"未入手",r.centerX(),r.bottom-15,17,0xffa6b9c2,false);}
                pen.setColor(0x29ffffff);pen.setStyle(Paint.Style.FILL);c.drawRect(r.left+7,r.top+8,r.right-7,r.top+12,pen);
            }
            text(c,"PAGE  "+(page+1)+" / "+pages,350,752,17,0xffd5c399,false);c.restore();
        }
        void turnTo(int target){
            if(turning||target==page||target<0||target>=pages||!isAttachedToWindow())return;
            turning=true;int direction=target>page?1:-1;
            setPivotX(direction>0?dx:dx+680*scale);setPivotY(getHeight()/2f);
            animate().rotationY(direction>0?-78f:78f).alpha(.78f).setDuration(270)
                .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                .withEndAction(()->{if(isAttachedToWindow())openBook(name,target,direction);}).start();
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(turning)return true;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:startX=e.getX();startY=e.getY();horizontal=false;verticalGesture=false;getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:
                    float mx=e.getX()-startX,my=e.getY()-startY;
                    if(!horizontal&&!verticalGesture&&Math.max(Math.abs(mx),Math.abs(my))>a.dp(8)){
                        horizontal=Math.abs(mx)>=Math.abs(my)*.85f;
                        verticalGesture=!horizontal;
                        if(verticalGesture)getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    float delta=e.getX()-startX,dyTouch=e.getY()-startY;
                    if(!verticalGesture&&Math.abs(delta)>a.dp(24)&&Math.abs(delta)>=Math.abs(dyTouch)*.85f){turnTo(page+(delta<0?1:-1));return true;}
                    if(!horizontal&&!verticalGesture&&Math.abs(delta)<a.dp(12)&&Math.abs(dyTouch)<a.dp(12)&&scale>0){float x=(e.getX()-dx)/scale,y=(e.getY()-dy)/scale;for(int i=0;i<6;i++){int k=page*6+i;if(k<cards.size()&&pocket(i).contains(x,y)){performClick();a.zoom(cards.get(k));break;}}}
                    return true;
                case MotionEvent.ACTION_CANCEL:getParent().requestDisallowInterceptTouchEvent(false);horizontal=false;verticalGesture=false;return true;
                default:return true;
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }

    void price(String n){EditText e=new EditText(a);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setText(""+album(n).optInt("price",200));new AlertDialog.Builder(a).setTitle("1回の価格（ゲーム内ポイント）").setView(e).setPositiveButton("保存",(d,w)->{try{int p=Integer.parseInt(e.getText().toString());if(p<0||p>999999)throw new Exception();set(album(n),"price",p);save();details(n,true);}catch(Exception ex){a.toast("0〜999999を入力してください");}}).setNegativeButton("取消",null).show();}
    void assign(String n){
        ArrayList<Card> p=new ArrayList<>();for(Card c:a.cards)if(!c.series.equals(n))p.add(c);
        if(p.isEmpty()){a.toast("移動できるカードがありません");return;}
        String[] labels=new String[p.size()];boolean[] checked=new boolean[p.size()];for(int i=0;i<p.size();i++)labels[i]=p.get(i).name+" / "+p.get(i).series;
        new AlertDialog.Builder(a).setTitle("移動するカードを選択").setMultiChoiceItems(labels,checked,(d,w,v)->checked[w]=v).setPositiveButton("移動",(d,w)->{for(int i=0;i<p.size();i++)if(checked[i])p.get(i).series=n;a.save();save();details(n,true);}).setNegativeButton("取消",null).show();
    }
    private void pickImage(int req,String n){pickImage(req,n,false);}
    private void pickImage(int req,String n,boolean fromMachine){if(req==36&&blueMachine()!=null){a.toast("青・白筐体画像は登録済みです");return;}if(req==31&&!data.optString("machine").isEmpty()){a.toast("筐体画像は固定されています");return;}coverFromMachine=fromMachine;pendingCover=n;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);a.startActivityForResult(i,req);}
    void receive(int req,Uri uri){
        try{Bitmap b=a.decode(uri);if(b==null)throw new IOException();int max=req==30?800:req==33?1200:1800;float s=Math.min(1f,max/(float)Math.max(b.getWidth(),b.getHeight()));if(s<1)b=Bitmap.createScaledBitmap(b,Math.max(1,(int)(b.getWidth()*s)),Math.max(1,(int)(b.getHeight()*s)),true);
            ByteArrayOutputStream out=new ByteArrayOutputStream();if(!b.compress((req==33||req==34||req==35)?Bitmap.CompressFormat.JPEG:Bitmap.CompressFormat.PNG,(req==33||req==34||req==35)?92:100,out))throw new IOException();if(out.size()>5*1024*1024)throw new IOException();
            String encoded=Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
            if(req==34||req==35){String key=req==34?"appBackground":"gachaBackground";String old=data.optString(key);set(data,key,encoded);cache.clear();if(!save()){if(old.isEmpty())data.remove(key);else set(data,key,old);return;}a.toast("背景画像を保存しました");backgroundSettings();}
            else if(req==30&&pendingCover!=null){String n=pendingCover;boolean fromMachine=coverFromMachine;String previous=album(n).optString("cover");set(album(n),"cover",encoded);cache.clear();if(!save()){set(album(n),"cover",previous);return;}if(fromMachine)machine(n);else details(n,true);}
            else if(req==36&&pendingCover!=null){String n=pendingCover;boolean fromMachine=coverFromMachine;Object previous=data.opt("machineBlue");set(data,"machineBlue",encoded);cache.clear();if(!save()){restoreKey(data,"machineBlue",previous);return;}a.toast("青・白筐体を登録しました");if(fromMachine)machine(n);else details(n,true);}
            else if(req==33&&pendingCover!=null){set(album(pendingCover),"albumCover",encoded);cache.clear();save();details(pendingCover,true);}else if(req==31&&data.optString("machine").isEmpty()){set(data,"machine",encoded);cache.clear();if(!save()){data.remove("machine");return;}a.toast("筐体画像を固定しました");if(coverFromMachine&&pendingCover!=null)machine(pendingCover);else list(true);}
        }catch(Exception e){a.toast("画像を保存できませんでした");}
    }
    void backgroundSettings(){
        leaveBook();a.screen("背景画像設定");a.label(a.body,"アプリ全体とガチャ専用の背景を個別に登録できます。",15,a.WHITE);
        backgroundPreview("アプリ背景","appBackground",34);backgroundPreview("ガチャ背景","gachaBackground",35);
        a.button(a.body,"戻る",a::home);
    }
    void backgroundPreview(String title,String key,int req){
        a.label(a.body,title,17,a.GOLD);
        Bitmap b=backgroundBitmap(key);if(b!=null){ImageView preview=new ImageView(a);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setImageBitmap(b);a.body.addView(preview,new LinearLayout.LayoutParams(-1,a.dp(200)));}
        a.button(a.body,title+"を登録・変更",()->pickImage(req,null));
        if(!data.optString(key).isEmpty())a.button(a.body,title+"を標準に戻す",()->{String old=data.optString(key);data.remove(key);cache.clear();if(!save())set(data,key,old);backgroundSettings();});
    }
    Bitmap backgroundBitmap(String key){
        Bitmap b=bitmap(data.optString(key));if(b!=null)return b;
        String asset=key.equals("gachaBackground")?"gacha_background.png":"app_background.png";
        try(InputStream in=a.getAssets().open(asset)){return BitmapFactory.decodeStream(in);}catch(Exception e){return null;}
    }
    void applyBackground(View target,boolean vending){
        Bitmap b=backgroundBitmap(vending?"gachaBackground":"appBackground");
        if(b==null&&vending)b=backgroundBitmap("appBackground");if(b==null)return;
        final Bitmap image=b;final int shade=vending?0x33000000:0x99000000;
        target.setBackground(new android.graphics.drawable.Drawable(){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            @Override public void draw(Canvas c){Rect r=getBounds();if(r.isEmpty())return;float k=Math.max(r.width()/(float)image.getWidth(),r.height()/(float)image.getHeight());float w=image.getWidth()*k,h=image.getHeight()*k;int sc=c.save();c.clipRect(r);p.setColor(Color.WHITE);c.drawBitmap(image,null,new RectF(r.exactCenterX()-w/2,r.exactCenterY()-h/2,r.exactCenterX()+w/2,r.exactCenterY()+h/2),p);p.setColor(shade);c.drawRect(r,p);c.restoreToCount(sc);}
            @Override public void setAlpha(int alpha){p.setAlpha(alpha);invalidateSelf();}
            @Override public void setColorFilter(ColorFilter filter){p.setColorFilter(filter);invalidateSelf();}
            @Override public int getOpacity(){return PixelFormat.OPAQUE;}
        });
    }
    private Bitmap bitmap(String s){if(s==null||s.isEmpty())return null;Bitmap b=cache.get(s);if(b!=null)return b;try{byte[] raw=Base64.decode(s,Base64.DEFAULT);if(raw.length>5*1024*1024)return null;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(raw,0,raw.length,o);if(o.outWidth<1||o.outHeight<1||o.outWidth>2500||o.outHeight>2500)return null;o.inJustDecodeBounds=false;b=BitmapFactory.decodeByteArray(raw,0,raw.length,o);if(b!=null){if(cache.size()>=6)cache.clear();cache.put(s,b);}return b;}catch(Exception e){return null;}}
    void prepareSound(){if(sound==null)sound=new GachaSound(a);}
    void releaseSound(){if(sound!=null){sound.release();sound=null;}}
    void playSound(int type){if(sound!=null)sound.play(type,Math.max(0,Math.min(100,data.optInt("seVolume",80))));}
    void soundSettings(){leaveBook();a.screen("ガチャ効果音設定");a.label(a.body,"コイン・ハンドル・カード排出・レア入手音",15,a.WHITE);TextView level=a.text("効果音音量 "+data.optInt("seVolume",80)+" %",16,a.GOLD);a.body.addView(level);SeekBar volume=new SeekBar(a);volume.setMax(100);volume.setProgress(Math.max(0,Math.min(100,data.optInt("seVolume",80))));a.body.addView(volume);volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int n,boolean user){level.setText("効果音音量 "+n+" %");}public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){int old=data.optInt("seVolume",80);set(data,"seVolume",bar.getProgress());if(!save()){set(data,"seVolume",old);bar.setProgress(old);}}});prepareSound();a.button(a.body,"試聴",()->playSound(GachaSound.HANDLE));a.button(a.body,"戻る",a::home);}
    void fixedGachaLine(TextView view,int maxSp,int heightDp){
        view.setSingleLine(true);view.setMaxLines(1);view.setHorizontallyScrolling(false);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setLayoutParams(new LinearLayout.LayoutParams(-1,a.dp(heightDp)));
        if(android.os.Build.VERSION.SDK_INT>=26){
            view.setAutoSizeTextTypeUniformWithConfiguration(9,maxSp,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }else{
            view.addTextChangedListener(new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){view.post(()->fitGachaLine(view,maxSp));}
                public void afterTextChanged(android.text.Editable e){}
            });
            view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)fitGachaLine(view,maxSp);});
            view.post(()->fitGachaLine(view,maxSp));
        }
    }
    void fitGachaLine(TextView view,int maxSp){
        int width=view.getWidth()-view.getPaddingLeft()-view.getPaddingRight();if(width<=0)return;
        float unit=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,1,a.getResources().getDisplayMetrics());
        Paint p=new Paint(view.getPaint());float chosen=maxSp;
        for(int size=maxSp;size>=9;size--){chosen=size;p.setTextSize(size*unit);if(p.measureText(view.getText().toString())<=width)break;}
        view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,chosen);
    }
    void machine(String n){
        prepareSound();
        readingBook=false;current=n;lastMachine=n;drawing=false;a.screen("CARD GACHA  /  "+n);applyBackground(a.root,true);
        TextView heading=(TextView)a.root.getChildAt(1);
        fixedGachaLine(heading,17,32);
        TextView price=a.text("所持 "+points()+" P  •  "+album(n).optInt("price",200)+" P / 1回",16,a.GOLD);fixedGachaLine(price,16,32);a.body.addView(price);
        ArrayList<String> choices=names();int selected=choices.indexOf(n);
        if(selected<0){list(true);return;}
        MachineCarousel carousel=new MachineCarousel(choices,selected);a.body.addView(carousel,new LinearLayout.LayoutParams(-1,a.dp(520)));
        LinearLayout navigation=new LinearLayout(a);navigation.setGravity(Gravity.CENTER_VERTICAL);
        Button prev=new Button(a);prev.setText("◀");navigation.addView(prev,new LinearLayout.LayoutParams(a.dp(48),a.dp(46)));prev.setOnClickListener(v->carousel.go(-1));
        TextView indicator=a.text("",13,a.TEAL);indicator.setGravity(Gravity.CENTER);navigation.addView(indicator,new LinearLayout.LayoutParams(0,a.dp(46),1));
        Button next=new Button(a);next.setText("▶");navigation.addView(next,new LinearLayout.LayoutParams(a.dp(48),a.dp(46)));next.setOnClickListener(v->carousel.go(1));a.body.addView(navigation);
        Button single=a.button(a.body,"1連ガチャ / ハンドルを回す",()->{if(!carousel.busy())draw(carousel.selectedName(),carousel.center);});
        Button ten=a.button(a.body,"10連ガチャ",()->{if(!carousel.busy())drawTen(carousel.selectedName(),carousel.center);});
        carousel.selectionChanged=()->{String name=carousel.selectedName();current=name;lastMachine=name;
            heading.setText("CARD GACHA  /  "+name);price.setText("所持 "+points()+" P  •  "+album(name).optInt("price",200)+" P / 1回");
            long one=Math.max(0,album(name).optInt("price",200));single.setText("1連ガチャ  "+one+" P");ten.setText("10連ガチャ  "+(one*10L)+" P");
            indicator.setText((carousel.selected+1)+" / "+choices.size()+" 台  •  左右スライド");prev.setEnabled(carousel.selected>0);next.setEnabled(carousel.selected+1<choices.size());};
        carousel.selectionChanged.run();
        a.button(a.body,"ガチャ表紙画像を変更",()->{if(!carousel.busy())pickImage(30,carousel.selectedName(),true);});a.button(a.body,"ガチャ筐体を変更",()->{if(!carousel.busy())chooseMachine(carousel.selectedName(),true);});a.button(a.body,"青・白筐体画像を登録（初回のみ）",()->{if(!carousel.busy())pickImage(36,carousel.selectedName(),true);});if(data.optString("machine").isEmpty())a.button(a.body,"初回のみ：固定筐体画像を登録",()->{if(!carousel.busy())pickImage(31,carousel.selectedName(),true);});
        a.button(a.body,"アルバムを見る",()->{if(!carousel.busy())details(carousel.selectedName(),false);});
        a.button(a.body,"戻る",a::home);
    }
    void draw(String n,MachineView m){
        if(blue(n)&&m.machineArt==null){a.toast("先に青・白筐体の画像を登録してください");pickImage(36,n,true);return;}if(drawing||!n.equals(current)||!m.isAttachedToWindow()||(m.getParent() instanceof MachineCarousel&&((MachineCarousel)m.getParent()).busy()))return;ArrayList<Card> p=pool(n);int price=Math.max(0,album(n).optInt("price",200));if(p.isEmpty()){a.toast("収録カードがありません");return;}if(points()<price){a.toast("ポイント不足です。CPU対戦で勝利するか価格を変更してください");return;}
        Card c=p.get(a.random.nextInt(p.size()));int before=points(),old=count(c);
        set(data,"points",before-price);set(owned(),c.id,Math.min(999999,old+1));
        if(!save()){set(data,"points",before);set(owned(),c.id,old);return;}
        drawing=true;playSound(GachaSound.COIN);for(int i=0;i<a.body.getChildCount();i++){View v=a.body.getChildAt(i);if(v instanceof Button)v.setEnabled(false);}m.dispense(c,()->{drawing=false;if(!m.isAttachedToWindow())return;a.screen(old==0?"NEW CARD GET！":"カード GET！");applyBackground(a.root,true);ImageView im=a.photo(c,240,336);LinearLayout.LayoutParams imageParams=new LinearLayout.LayoutParams(-1,a.dp(336));imageParams.gravity=Gravity.CENTER;im.setLayoutParams(imageParams);im.setAlpha(1f);im.setVisibility(View.VISIBLE);a.body.addView(im);im.setOnClickListener(v->a.zoom(c));if(a.cardBitmap(c,240,336)==null){a.label(a.body,"画像を読み込めません。カード画像を再登録してください。",14,a.MUTED);a.button(a.body,"カード画像を再登録",()->a.repairImage(c));}a.label(a.body,c.name+"  "+c.rarity,22,a.GOLD);a.label(a.body,"所持 "+count(c)+" 枚  /  残り "+points()+" P",16,a.TEAL);a.button(a.body,"もう一回",()->machine(n));a.button(a.body,"アルバムへ",()->details(n,false));a.button(a.body,"ホーム",a::home);});
    }
    static final class DrawResult{
        final Card card;final int before,after;
        DrawResult(Card card,int before,int after){this.card=card;this.before=before;this.after=after;}
    }
    void drawTen(String n,MachineView m){
        if(drawing||m==null||!n.equals(current)||!m.isAttachedToWindow()||(m.getParent() instanceof MachineCarousel&&((MachineCarousel)m.getParent()).busy()))return;
        if(blue(n)&&m.machineArt==null){a.toast("先に青・白筐体の画像を登録してください");pickImage(36,n,true);return;}
        ArrayList<Card> pool=pool(n);if(pool.isEmpty()){a.toast("収録カードがありません");return;}
        long cost=10L*Math.max(0,album(n).optInt("price",200));int before=points();
        if(cost>before){a.toast("10連には "+cost+" P 必要です");return;}
        ArrayList<DrawResult> results=new ArrayList<>(10);LinkedHashMap<String,Object> original=new LinkedHashMap<>();
        // Sample with replacement, then atomically save the entire draw before any reveal.
        for(int i=0;i<10;i++){Card c=pool.get(a.random.nextInt(pool.size()));if(!original.containsKey(c.id))original.put(c.id,owned().opt(c.id));int old=count(c),next=Math.min(999999,old+1);set(owned(),c.id,next);results.add(new DrawResult(c,old,next));}
        set(data,"points",before-(int)cost);
        if(!save()){set(data,"points",before);for(Map.Entry<String,Object> entry:original.entrySet())restoreKey(owned(),entry.getKey(),entry.getValue());return;}
        drawing=true;playSound(GachaSound.COIN);
        for(int i=0;i<a.body.getChildCount();i++){View v=a.body.getChildAt(i);if(v instanceof Button)v.setEnabled(false);}
        m.dispense(results.get(0).card,10,()->{drawing=false;if(m.isAttachedToWindow())showTen(n,results);});
    }
    boolean rare(Card c){return c.rarity!=null&&c.rarity.toUpperCase(Locale.ROOT).matches("SR|SSR|UR|LR|PR");}
    void showTen(String albumName,ArrayList<DrawResult> results){
        a.screen("10連ガチャ / カード GET！",false);applyBackground(a.root,true);
        TextView counter=a.text("",20,a.GOLD);counter.setGravity(Gravity.CENTER);a.body.addView(counter);
        RevealStack stack=new RevealStack();a.body.addView(stack,new LinearLayout.LayoutParams(-1,a.dp(350)));
        TextView name=a.text("",20,a.WHITE);name.setGravity(Gravity.CENTER);a.body.addView(name);
        TextView count=a.text("",15,a.TEAL);count.setGravity(Gravity.CENTER);a.body.addView(count);
        TextView hint=a.text("カードをタップして次のカードへ",14,a.MUTED);hint.setGravity(Gravity.CENTER);a.body.addView(hint);
        final int[] index={0};final long[] lastTap={0};final Button[] nextButton={null};
        Runnable display=()->{
            DrawResult d=results.get(index[0]);counter.setText((index[0]+1)+" / "+results.size()+" 枚");
            stack.remaining=results.size()-index[0];stack.image=MobileBattle.loadThumbnail(new File(a.store,d.card.id+".jpg").getPath(),d.card.viewRotation,720);stack.invalidate();
            name.setText(d.card.name+(d.before==0?"   NEW！":"")+(d.card.rarity==null||d.card.rarity.isEmpty()?"":"  "+d.card.rarity));
            count.setText("所持 "+d.after+" 枚（入手時） / 残り "+points()+" P");
            if(nextButton[0]!=null)nextButton[0].setText(index[0]+1==results.size()?"結果を見る":"次のカード");
            hint.setText(index[0]+1==results.size()?"タップして10連結果を表示":"カードをタップして次のカードへ");
            stack.setContentDescription(d.card.name+"、"+(index[0]+1)+"枚目。タップして次へ");
            stack.setAlpha(.45f);stack.animate().alpha(1f).setDuration(150).start();
            playSound(rare(d.card)?GachaSound.RARE:GachaSound.CARD);
        };
        Runnable advance=()->{long now=android.os.SystemClock.uptimeMillis();if(now-lastTap[0]<230)return;lastTap[0]=now;if(index[0]+1>=results.size()){showTenSummary(albumName,results);return;}index[0]++;display.run();};
        stack.setOnClickListener(v->advance.run());nextButton[0]=a.button(a.body,"次のカード",advance);
        a.button(a.body,"まとめて結果を見る",()->showTenSummary(albumName,results));display.run();
    }
    void showTenSummary(String n,ArrayList<DrawResult> results){
        a.screen("10連ガチャ / RESULT",false);applyBackground(a.root,true);
        int newCount=0;for(DrawResult d:results)if(d.before==0)newCount++;
        a.label(a.body,"10枚入手！  NEW "+newCount+" 種類 / 残り "+points()+" P",19,a.GOLD);
        a.button(a.body,"もう一回（ガチャへ）",()->machine(n));
        for(int i=0;i<results.size();i++){
            DrawResult d=results.get(i);LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(5),a.dp(4),a.dp(5),a.dp(4));
            ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageBitmap(MobileBattle.loadThumbnail(new File(a.store,d.card.id+".jpg").getPath(),d.card.viewRotation));row.addView(image,new LinearLayout.LayoutParams(a.dp(54),a.dp(72)));image.setOnClickListener(v->a.zoom(d.card));
            LinearLayout col=a.vertical();row.addView(col,new LinearLayout.LayoutParams(0,-2,1));a.label(col,(i+1)+". "+d.card.name+(d.before==0?"  NEW！":""),15,a.WHITE);a.label(col,"現在の所持 "+count(d.card)+" 枚",13,a.TEAL);a.body.addView(row);
        }
        a.button(a.body,"アルバムへ",()->details(n,false));a.button(a.body,"ホーム",a::home);
    }
    final class RevealStack extends View{
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);Bitmap image;int remaining=10;
        RevealStack(){super(a);setClickable(true);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight(),offset=a.dp(2.5f),layers=Math.max(0,remaining-1);
            float ratio=image==null?.71f:image.getWidth()/(float)image.getHeight();
            float cw=Math.min(w-a.dp(44),Math.max(1,h-a.dp(42))*ratio);float ch=cw/Math.max(.2f,ratio);
            if(ch>h-a.dp(42)){ch=h-a.dp(42);cw=ch*ratio;}if(cw<=0||ch<=0)return;
            float x=(w-cw-layers*offset)/2,y=(h-ch-layers*offset)/2;
            for(int i=remaining-1;i>=1;i--){RectF r=new RectF(x+i*offset,y+i*offset,x+cw+i*offset,y+ch+i*offset);paint.setColor(i%2==0?0xffb8c4cc:0xffe3e5df);c.drawRoundRect(r,a.dp(3),a.dp(3),paint);}
            RectF front=new RectF(x,y,x+cw,y+ch);paint.setColor(Color.WHITE);
            if(image!=null)c.drawBitmap(image,null,front,paint);else{paint.setColor(0xff213442);c.drawRoundRect(front,a.dp(4),a.dp(4),paint);paint.setColor(Color.WHITE);paint.setTextSize(a.dp(16));paint.setTextAlign(Paint.Align.CENTER);c.drawText("画像なし",front.centerX(),front.centerY(),paint);}
        }
    }
    void ownedScreen(){leaveBook();a.screen("所持カード");for(Card c:a.cards)if(count(c)>0){LinearLayout r=new LinearLayout(a);ImageView image=a.photo(c,68,96);r.addView(image);image.setOnClickListener(v->a.zoom(c));LinearLayout col=a.vertical();r.addView(col,new LinearLayout.LayoutParams(0,-2,1));a.label(col,c.name+" ×"+count(c),18,a.WHITE);a.label(col,c.series+" / Lv."+level(c)+" / HP "+battleHp(c),14,a.TEAL);Button edit=new Button(a);edit.setText("編集");r.addView(edit,new LinearLayout.LayoutParams(-2,a.dp(48)));edit.setOnClickListener(v->a.ownedEdit(c));a.body.addView(r);r.setOnClickListener(v->a.ownedEdit(c));}a.button(a.body,"戻る",a::home);}
    void merge(byte[] bytes,boolean empty)throws Exception{
        JSONObject incoming=new JSONObject(new String(bytes,"UTF-8"));JSONObject ia=incoming.optJSONObject("albums"),io=incoming.optJSONObject("owned");
        if(ia==null||io==null)throw new IOException("不正なガチャデータ");
        Iterator<String> keys=ia.keys();while(keys.hasNext()){String n=keys.next();JSONObject v=ia.optJSONObject(n);if(v!=null){if(!albums().has(n))set(albums(),n,v);else{JSONObject existing=album(n);if(existing.optString("albumCover").isEmpty()&&!v.optString("albumCover").isEmpty())set(existing,"albumCover",v.optString("albumCover"));for(String key:new String[]{"mobileFormation","soloFormation","squadFormation"})if(existing.optJSONArray(key)==null&&v.optJSONArray(key)!=null)set(existing,key,v.optJSONArray(key));}}}
        for(Card c:a.cards){int n=Math.min(999999,Math.max(0,io.optInt(c.id)));if(n>count(c))set(owned(),c.id,n);}
        JSONObject ig=incoming.optJSONObject("growth");if(ig!=null)for(Card c:a.cards){JSONObject v=ig.optJSONObject(c.id);if(v!=null)set(growth(),c.id,growthValue(Math.max(xp(c),Math.max(0,Math.min(9900,v.optInt("xp")))),Math.max(breaks(c),Math.max(0,Math.min(10,v.optInt("breaks"))))));}
        for(String key:new String[]{"mobileAllFormation","soloAllFormation","squadAllFormation"})if(data.optJSONArray(key)==null&&incoming.optJSONArray(key)!=null)set(data,key,incoming.optJSONArray(key));
        if(empty){set(data,"towerFloor",Math.max(1,Math.min(101,incoming.optInt("towerFloor",1))));set(data,"towerBest",Math.max(0,Math.min(100,incoming.optInt("towerBest"))));set(data,"points",Math.min(999999999,Math.max(0,incoming.optInt("points",10000))));set(data,"seVolume",Math.max(0,Math.min(100,incoming.optInt("seVolume",80))));}
        if(data.optString("machine").isEmpty()&&!incoming.optString("machine").isEmpty())set(data,"machine",incoming.optString("machine"));
        for(String key:new String[]{"appBackground","gachaBackground","machineBlue"})if(data.optString(key).isEmpty()&&!incoming.optString(key).isEmpty())set(data,key,incoming.optString(key));
        cache.clear();save();
    }
    final class MachineCarousel extends FrameLayout{
        final ArrayList<String> choices;int selected;MachineView center;Runnable selectionChanged;
        final TreeMap<Integer,MachineView> views=new TreeMap<>();
        float startX,startY,drag;boolean horizontal,vertical,moving;android.animation.ValueAnimator slide;
        final int stride=a.dp(186);
        MachineCarousel(ArrayList<String> choices,int selected){
            super(a);this.choices=choices;this.selected=selected;setClipChildren(true);setClipToPadding(true);
            preload();position(0);
        }
        String selectedName(){return choices.get(selected);}
        boolean busy(){return drawing||moving||horizontal;}
        int radius(){return Math.max(2,(getWidth()+2*stride-1)/(2*stride)+1);}
        void preload(){
            int lo=Math.max(0,selected-radius()),hi=Math.min(choices.size()-1,selected+radius());
            for(int i=lo;i<=hi;i++){if(views.containsKey(i))continue;MachineView v=new MachineView(choices.get(i));v.carousel=this;v.offset=i-selected;
                v.setTranslationX((i-selected)*stride+drag);
                FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(a.dp(188),-1,Gravity.CENTER);addView(v,lp);views.put(i,v);}
            Iterator<Map.Entry<Integer,MachineView>> it=views.entrySet().iterator();
            while(it.hasNext()){Map.Entry<Integer,MachineView> e=it.next();if(e.getKey()<lo||e.getKey()>hi){removeView(e.getValue());it.remove();}}
            center=views.get(selected);
        }
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);post(()->{if(isAttachedToWindow()&&!moving){preload();position(drag);}});}
        void position(float shift){drag=shift;for(Map.Entry<Integer,MachineView> entry:views.entrySet()){MachineView v=entry.getValue();v.offset=entry.getKey()-selected;v.setTranslationX(v.offset*stride+shift);v.setAlpha(1f);}}
        void go(int step){if(drawing||moving||horizontal||step==0||selected+step<0||selected+step>=choices.size())return;settle(step);}
        void settle(int step){
            if(moving)return;moving=true;float target=step==0?0:-step*stride;
            slide=android.animation.ValueAnimator.ofFloat(drag,target);slide.setDuration(step==0?170:230);
            slide.setInterpolator(new android.view.animation.DecelerateInterpolator());slide.addUpdateListener(v->position((Float)v.getAnimatedValue()));
            slide.addListener(new android.animation.AnimatorListenerAdapter(){boolean cancelled;
                @Override public void onAnimationCancel(android.animation.Animator anim){cancelled=true;}
                @Override public void onAnimationEnd(android.animation.Animator anim){
                    moving=false;horizontal=false;vertical=false;if(cancelled||!isAttachedToWindow())return;
                    if(step!=0){selected+=step;drag=0;preload();position(0);if(selectionChanged!=null)selectionChanged.run();}
                    else position(0);
                }
            });slide.start();
        }
        @Override public boolean dispatchTouchEvent(MotionEvent e){
            if(drawing||moving)return true;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:startX=e.getX();startY=e.getY();horizontal=false;vertical=false;getParent().requestDisallowInterceptTouchEvent(true);break;
                case MotionEvent.ACTION_MOVE:
                    float dx=e.getX()-startX,dy=e.getY()-startY;
                    if(!horizontal&&!vertical&&Math.max(Math.abs(dx),Math.abs(dy))>a.dp(8)){
                        horizontal=Math.abs(dx)>Math.abs(dy);vertical=!horizontal;
                        if(vertical)getParent().requestDisallowInterceptTouchEvent(false);
                        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
                    }
                    if(horizontal){if((dx>0&&selected==0)||(dx<0&&selected+1==choices.size()))dx*=.22f;position(Math.max(-stride,Math.min(stride,dx)));return true;}break;
                case MotionEvent.ACTION_UP:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if(horizontal){float delta=e.getX()-startX;int step=Math.abs(delta)>a.dp(34)?(delta<0?1:-1):0;if(selected+step<0||selected+step>=choices.size())step=0;settle(step);return true;}
                    if(vertical)return true;break;
                case MotionEvent.ACTION_CANCEL:getParent().requestDisallowInterceptTouchEvent(false);if(horizontal){settle(0);return true;}break;
            }
            return super.dispatchTouchEvent(e);
        }
        @Override public boolean onTouchEvent(MotionEvent e){return true;}
        @Override protected void onDetachedFromWindow(){if(slide!=null&&slide.isRunning())slide.cancel();super.onDetachedFromWindow();}
    }
    final class MachineView extends View{
        final String name;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);float angle;float left,top,scale;float dispenseProgress=-1;MachineCarousel carousel;int offset;Card dispensed;Bitmap dispensedBitmap;int dispenseCount=1;android.animation.ValueAnimator dispenser;
        final Bitmap machineArt,coverArt;final boolean blueType;final float artWidth;
        MachineView(String name){super(a);this.name=name;blueType=blue(name);artWidth=blueType?545f:680f;machineArt=blueType?blueMachine():bitmap(data.optString("machine"));coverArt=bitmap(album(name).optString("cover"));setContentDescription("ガチャ筐体。ハンドルをタップしてカードを入手");setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
        void rect(Canvas c,float l,float t,float r,float b,int color){color(color);c.drawRect(l,t,r,b,p);}
        void round(Canvas c,float l,float t,float r,float b,float radius,int color){color(color);c.drawRoundRect(l,t,r,b,radius,radius,p);}
        void txt(Canvas c,String s,float x,float y,int size,int color){color(color);p.setTextSize(size);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);}
        void fit(Canvas c,Bitmap b,RectF dst){if(b==null)return;float s=Math.min(dst.width()/b.getWidth(),dst.height()/b.getHeight());float w=b.getWidth()*s,h=b.getHeight()*s;RectF r=new RectF(dst.centerX()-w/2,dst.centerY()-h/2,dst.centerX()+w/2,dst.centerY()+h/2);color(0xffffffff);c.drawBitmap(b,null,r,p);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);scale=Math.min(getWidth()/artWidth,getHeight()/2048f);left=(getWidth()-artWidth*scale)/2;top=(getHeight()-2048*scale)/2;c.save();c.translate(left,top);c.scale(scale,scale);
            Bitmap custom=machineArt;
            if(blueType){drawBlue(c);c.restore();return;}
            if(custom!=null){color(0xffffffff);c.drawBitmap(custom,null,new RectF(0,0,680,2048),p);}
            else{round(c,76,8,608,2040,32,0xffdfc89e);round(c,87,33,597,2017,22,0xfff2deb3);round(c,192,193,386,286,9,0xff222c3e);round(c,204,204,374,276,5,0xff1757a7);txt(c,"COIN",530,120,29,0xff174e8e);color(0xff82888b);c.drawCircle(520,240,67,p);round(c,514,195,526,282,6,0xff202020);round(c,96,443,590,1190,16,0xff67747b);round(c,110,455,576,1178,12,0xffe7e9e8);for(int y=620;y<1180;y+=190)rect(c,113,y,573,y+7,0xffbec4c6);rect(c,336,458,345,1178,0xffbec4c6);round(c,157,1212,419,1432,15,0xffb79d70);round(c,175,1238,406,1319,10,0xff005ebc);txt(c,"カード取出口",290,1287,29,0xffffffff);round(c,178,1326,408,1361,6,0xff171613);round(c,469,1341,591,1434,10,0xff005ebc);txt(c,"COIN",530,1396,25,0xffffffff);color(0xff132942);c.drawCircle(282,1586,138,p);color(0xffa98d56);c.drawCircle(215,1820,62,p);color(0xff171717);c.drawCircle(215,1820,42,p);}
            round(c,204,205,374,276,6,0xff174e96);txt(c,album(name).optInt("price",200)+" P",289,257,42,0xffffffff);
            round(c,111,457,575,1178,8,0xfff3f1e7);Bitmap cover=coverArt;
            if(cover!=null)fit(c,cover,new RectF(115,462,571,1173));else{round(c,125,475,561,1160,12,0xff183746);txt(c,"DONIX",343,650,66,0xffd9b671);txt(c,"CARD BATTLE",343,728,42,0xffffffff);String shown=name.length()>12?name.substring(0,12):name;txt(c,shown,343,890,35,0xff61d4c2);txt(c,pool(name).size()+" CARDS",343,990,36,0xffffffff);}
            if(custom==null||(dispensed!=null&&drawing&&dispenseProgress<0.29f)){c.save();c.rotate(angle,282,1586);color(0xff11253c);c.drawCircle(282,1586,127,p);for(int i=0;i<4;i++){double rad=i*Math.PI/2;color(0xff345674);c.drawCircle(282+(float)Math.cos(rad)*73,1586+(float)Math.sin(rad)*73,39,p);}c.restore();}
            if(dispensed!=null&&dispenseProgress>=0.29f)drawDispensed(c);
            c.restore();
        }
        void drawBlue(Canvas c){
            if(machineArt==null){round(c,3,3,542,2045,20,0xffd5e1f2);round(c,25,470,520,1240,10,0xff254c8b);txt(c,"青・白筐体",272,700,40,0xffffffff);txt(c,"画像を初回登録",272,765,35,0xffffffff);return;}
            RectF full=new RectF(0,0,545,2048);color(Color.WHITE);c.drawBitmap(machineArt,null,full,p);
            round(c,125,205,316,301,5,0xff146536);txt(c,album(name).optInt("price",200)+" P",220,270,55,Color.WHITE);
            RectF cover=new RectF(32,478,518,1235);
            if(coverArt!=null){round(c,cover.left,cover.top,cover.right,cover.bottom,6,0xffe0e7f2);fit(c,coverArt,cover);}
            else{round(c,cover.left,cover.top,cover.right,cover.bottom,6,0xff183746);txt(c,"DONIX",275,700,64,0xffd9b671);txt(c,"CARD BATTLE",275,780,43,Color.WHITE);txt(c,name.length()>11?name.substring(0,11):name,275,900,35,0xff61d4c2);txt(c,pool(name).size()+" CARDS",275,1000,34,Color.WHITE);}
            if(dispensed!=null&&drawing&&dispenseProgress<.29f){c.save();Path clip=new Path();clip.addCircle(222,1649,128,Path.Direction.CW);c.clipPath(clip);c.rotate(angle,222,1649);color(Color.WHITE);c.drawBitmap(machineArt,null,full,p);c.restore();}
            if(dispensed!=null&&dispenseProgress>=.29f)drawDispensed(c);
        }
        float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
        void drawDispensed(Canvas c){
            float t=dispenseProgress;
            float ratio=dispensedBitmap==null?1.4f:dispensedBitmap.getHeight()/(float)dispensedBitmap.getWidth();
            ratio=Math.max(0.3f,Math.min(4f,ratio));
            float w=Math.min(218f,510f/ratio),h=w*ratio;
            float slotX=blueType?222:290,slotY=blueType?1445:1350;
            RectF dst;
            c.save();
            if(t<0.62f){
                float q=smooth((t-0.29f)/0.33f);
                float y=slotY-h+(h+16)*q;
                dst=new RectF(slotX-w/2,y,slotX+w/2,y+h);
                c.clipRect(blueType?91:175,slotY,blueType?354:410,2048);
            }else{
                float q=smooth((t-0.62f)/0.28f);
                float targetW=Math.min(artWidth*.81f,960f/ratio);
                float width=w+(targetW-w)*q;
                float height=width*ratio;
                float cx=slotX+(artWidth/2-slotX)*q;
                float cy=slotY+16+h/2+(1024-(slotY+16+h/2))*q;
                dst=new RectF(cx-width/2,cy-height/2,cx+width/2,cy+height/2);
                int shade=(int)(150*q);rect(c,0,0,artWidth,2048,shade<<24);
            }
            if(dispenseCount>1){float step=3.8f+(t>=.62f?2f:0);for(int i=dispenseCount-1;i>=1;i--){float d=i*step;round(c,dst.left+d,dst.top+d,dst.right+d,dst.bottom+d,5,i%2==0?0xffb5c0c9:0xffe0e4e5);}}
            if(dispensedBitmap!=null)fit(c,dispensedBitmap,dst);
            else{round(c,dst.left,dst.top,dst.right,dst.bottom,6,0xff213442);txt(c,"CARD",dst.centerX(),dst.centerY(),Math.max(16,(int)(dst.width()/7)),0xffffffff);}
            c.restore();
            if(dispenseCount>1&&t>=.62f)txt(c,"10 CARDS",artWidth/2,1600,44,0xffffffff);
        }
        void dispense(Card card,Runnable complete){dispense(card,1,complete);}
        void dispense(Card card,int quantity,Runnable complete){
            dispenseCount=quantity;dispensed=card;dispensedBitmap=quantity>1?MobileBattle.loadThumbnail(new File(a.store,card.id+".jpg").getPath(),card.viewRotation,720):a.cardBitmap(card,a.dp(310),a.dp(440));dispenseProgress=0;
            dispenser=android.animation.ValueAnimator.ofFloat(0f,1f);dispenser.setDuration(2000);
            dispenser.setInterpolator(new android.view.animation.LinearInterpolator());
            dispenser.addUpdateListener(v->{float old=dispenseProgress;dispenseProgress=(Float)v.getAnimatedValue();
                if(old<.05f&&dispenseProgress>=.05f)playSound(GachaSound.HANDLE);
                if(old<.29f&&dispenseProgress>=.29f)playSound(GachaSound.CARD);
                if(quantity==1&&old<.83f&&dispenseProgress>=.83f&&card.rarity!=null&&card.rarity.toUpperCase(Locale.ROOT).matches("SR|SSR|UR|LR|PR"))playSound(GachaSound.RARE);
                angle=360*Math.min(1,dispenseProgress/0.29f);invalidate();});
            dispenser.addListener(new android.animation.AnimatorListenerAdapter(){boolean cancelled;
                @Override public void onAnimationCancel(android.animation.Animator anim){cancelled=true;}
                @Override public void onAnimationEnd(android.animation.Animator anim){if(!cancelled&&isAttachedToWindow())complete.run();}
            });
            dispenser.start();
        }
        @Override protected void onDetachedFromWindow(){if(dispenser!=null&&dispenser.isRunning())dispenser.cancel();super.onDetachedFromWindow();}

        @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_UP){if(drawing)return true;if(carousel!=null&&offset!=0){carousel.go(offset);return true;}if(scale<=0)return true;float x=(e.getX()-left)/scale,y=(e.getY()-top)/scale;if(blueType?(x>=85&&x<=365&&y>=1510&&y<=1790):(x>=120&&x<=435&&y>=1430&&y<=1735)){performClick();Gacha.this.draw(name,this);return true;}}return true;}
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
