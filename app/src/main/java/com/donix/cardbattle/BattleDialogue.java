package com.donix.cardbattle;
import java.util.Random;
import android.graphics.*;

/** Generic card dialogue works for any series, including cards without a pilot. */
final class BattleDialogue {
    static final int ATTACK=0,GUARD=1,DODGE=2,SPECIAL=3,HIT=4,DESTROY=5,START=6,WIN=7,LOSE=8,DRAW=9;
    static final String[] TITLES={"攻撃","防御","回避","必殺技","被弾","撃破","対戦開始","勝利","敗北","引き分け"};
    static final String[][] OPEN={
        {"行くぞ！","隙を見つけた！","勝負だ！","ここから攻める！","今が好機だ！","先手を取る！","逃がさない！","一気に行く！","見切ったぞ！","攻撃開始！"},
        {"ここは耐える！","守りを固める！","受け止めるぞ！","無理はしない！","正面から来たか！","まだ崩れない！","構えを変える！","守りに集中！","衝撃に備える！","落ち着け！"},
        {"当たるものか！","見えているぞ！","よけてみせる！","動きを読んだ！","距離を取る！","まだ間に合う！","そっちか！","速さで勝負だ！","軌道を変える！","足を止めるな！"},
        {"全力で行く！","切り札の出番だ！","この瞬間を待っていた！","力がみなぎる！","見せてやる！","ここで決める！","限界を超える！","すべてを込める！","集中しろ！","必殺技発動！"},
        {"くっ、やるな！","効いたぞ！","油断したか！","痛い一撃だ！","まだ動ける！","直撃か！","これは手強い！","持ちこたえた！","想像以上だ！","まさか！"},
        {"ここまでか！","力が尽きた！","まだ戦いたかった！","見事な一撃だ！","押し切られたか！","今回は負けだ！","これ以上は無理か！","動けない！","勝負あったな！","決められたか！"},
        {"いざ勝負！","準備はできている！","どんな相手だろう？","始めよう！","面白くなりそうだ！","気を引き締めろ！","ここからが本番だ！","強敵の予感だ！","待っていたぞ！","正々堂々と行こう！"},
        {"やったぞ！","勝負あり！","力を出し切った！","いい戦いだった！","最後まで諦めなかった！","勝利をつかんだ！","実力を示せた！","この一勝は大きい！","手応えがあった！","よし、決まった！"},
        {"負けたか！","悔しいな！","あと一歩だった！","相手が上だった！","力不足だったか！","見事だ！","今回は及ばなかった！","まだ課題がある！","勝負は終わりか！","次は違う結果にする！"},
        {"決着はつかなかった！","互角だったな！","最後まで譲らなかった！","いい勝負だった！","時間切れか！","お互い強かったな！","ここまで引き分けか！","簡単には勝てないな！","力は出し切った！","続きはまた今度だ！"}
    };
    static final String[][] END={
        {"この一撃を届ける！","狙いは外さない！","押し込んでみせる！","流れを変える！","勝機をつかむ！"},
        {"次の好機を待つ！","耐え切ってみせる！","まだ終わらない！","ここを乗り切る！","反撃に備える！"},
        {"次の動きへつなげる！","簡単には捕まらない！","流れを取り戻す！","すぐに立て直す！","隙を与えない！"},
        {"この一撃に懸ける！","すべての力を解放！","勝負を決めるぞ！","突破口を開く！","受けてみろ！"},
        {"まだ諦めない！","体勢を立て直す！","次に備えよう！","気を抜くな！","反撃の機会を待つ！"},
        {"次の戦いで取り返す！","強くなって戻る！","相手を認めよう！","ここで退く！","覚えておくぞ！"},
        {"全力で挑む！","最後まで戦う！","油断はしない！","実力を試そう！","楽しませてくれ！"},
        {"次も全力だ！","さらに強くなる！","この経験を生かす！","次の勝負へ進もう！","相手にも敬意を！"},
        {"次こそ勝つ！","もう一度挑もう！","もっと強くなる！","この経験は無駄にしない！","立て直して出直す！"},
        {"次こそ決着だ！","再戦が楽しみだ！","互いに強くなろう！","今回はここまで！","また勝負しよう！"}
    };
    final int[] last=new int[10];final PilotLines pilots=new PilotLines();
    BattleDialogue(){java.util.Arrays.fill(last,-1);}
    String next(int type,boolean pilot,Random random){
        if(pilot&&type<6)return pilots.next(type,random);
        int n=random.nextInt(50);if(n==last[type])n=(n+1+random.nextInt(49))%50;last[type]=n;
        return OPEN[type][n/5]+" "+END[type][n%5];
    }
    static void draw(Canvas c,Paint p,Bitmap art,String name,String phrase,String title,boolean enemy,float w,float h){
        if(phrase==null||phrase.isEmpty())return;
        int accent=enemy?0xffff7771:0xff57e6e1;float x=w*.045f,y=h*.5f-w*.145f,bw=w*.91f,bh=w*.29f;
        c.save();c.translate(x,y);c.scale(bw/440f,bh/140f);
        RectF panel=new RectF(0,0,440,140);p.setShader(new LinearGradient(0,0,440,140,new int[]{0xf3092032,0xf40b1521},null,Shader.TileMode.CLAMP));p.setStyle(Paint.Style.FILL);c.drawRoundRect(panel,8,8,p);p.setShader(null);p.setColor(accent);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);c.drawRoundRect(panel,8,8,p);p.setStyle(Paint.Style.FILL);
        CombatFx.line(c,p,10,24,430,24,accent,1.4f);
        RectF r=new RectF(10,30,104,132);p.setColor(0xff050d16);c.drawRoundRect(r,4,4,p);CombatFx.fit(c,p,art,r);
        CombatFx.text(c,p,(enemy?"ENEMY  /  ":"PLAYER  /  ")+title,220,17,13,416,accent);
        CombatFx.text(c,p,name,270,47,18,312,Color.WHITE);
        String[] lines=phrase.split(" ",2);for(int i=0;i<lines.length;i++)CombatFx.text(c,p,lines[i],270,77+i*25,18,312,0xffffe2a4);
        c.restore();
    }
}
