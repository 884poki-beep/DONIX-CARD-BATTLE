package com.donix.cardbattle;

import android.animation.*;
import android.app.AlertDialog;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.*;
import com.donix.cardbattle.CardRules.Card;

/** Shared timing-based combat for CPU and tower battles. */
final class BattleGame {
    static final int CPU=0,TOWER=1,TRAIN=2;
    static final int ATTACK=1,SKILL=2,GUARD=3,DODGE=4,SPECIAL=5;
    final MainActivity a;
    final BattleDialogue dialogue=new BattleDialogue();
    int mode=CPU, floor, turn, playerHp,enemyHp,playerMax,enemyMax,energy,lastStun;
    Card player,enemy; Bitmap playerArt,enemyArt; String visualMove="", selectedSpecial="";
    boolean active,busy,finished,won;
    String log="";
    Arena arena; TimingGauge gauge; TextView info,charge;
    LinearLayout actions;
    ValueAnimator effect;
    BattleGame(MainActivity a){this.a=a;}
    String modeTitle(){return mode==TOWER?"バトルタワー":mode==TRAIN?"カード育成":"CPU対戦";}
    boolean training(){return mode==TRAIN;}
    void cancel(){
        if(active&&a.battleAudio!=null)a.battleAudio.stopBattle();active=false;busy=false;if(gauge!=null)gauge.running=false;playerArt=null;enemyArt=null;
        if(effect!=null){effect.removeAllListeners();effect.cancel();effect=null;}
    }
    void selectCpu(){cancel();a.battleAudio.prepare();mode=CPU;a.choose(false);}
    void selectTraining(){cancel();mode=TRAIN;a.choose(false);}
    void selectionBack(){if(mode==TOWER)towerMenu();else a.home();}
    void towerMenu(){
        cancel();a.battleAudio.prepare();mode=TOWER;a.gacha.leaveBook();a.screen("BATTLE TOWER / 全100階");
        int next=a.gacha.towerFloor(),best=a.gacha.towerBest();
        a.label(a.body,"最高到達 "+best+" / 100 階",20,a.GOLD);
        ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgress(best);a.body.addView(progress,new LinearLayout.LayoutParams(-1,a.dp(16)));
        a.label(a.body,next>100?"全100階制覇！":"次の挑戦："+next+" F"+(next%10==0?"  BOSS":""),19,a.TEAL);
        a.label(a.body,"各階クリアでポイントと経験値を獲得。10階ごとにボス。クリア階は自動保存し、敗北しても次回は同じ階から再挑戦できます。各階でHPは全回復します。",15,a.WHITE);
        if(next<=100)a.button(a.body,"カードを選んで挑戦",()->a.choose(false));
        a.button(a.body,"カード育成",this::selectTraining);
        a.button(a.body,"1階から再挑戦（最高記録は維持）",()->new AlertDialog.Builder(a).setTitle("タワーを再開").setMessage("現在の進行を1階に戻します。カードの育成・最高到達記録は維持します。").setPositiveButton("再開",(d,w)->{a.gacha.restartTower();towerMenu();}).setNegativeButton("戻る",null).show());
        a.button(a.body,"ホーム",a::home);
    }
    int scaled(int base,double multiplier){return (int)Math.max(0,Math.min(100000000,Math.round(base*multiplier)));}
    void trainingCard(Card c){
        cancel();mode=TRAIN;a.screen("カード育成 / "+c.name);
        ImageView image=a.battlePhoto(c,160,224);LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,a.dp(224));image.setLayoutParams(ip);a.body.addView(image);image.setOnClickListener(v->a.zoom(c));
        int lv=a.gacha.level(c),xp=a.gacha.xp(c),limit=a.gacha.breaks(c);
        a.label(a.body,"Lv."+lv+" / 100   限界突破 "+limit+" / 10",22,a.GOLD);
        a.label(a.body,lv==100?"経験値 MAX":"次のレベルまで "+(100-xp%100)+" XP",15,a.TEAL);
        ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(lv==100?100:xp%100);a.body.addView(bar);
        a.label(a.body,"HP "+a.gacha.battleHp(c)+"\n攻撃力 "+a.gacha.battleAttack(c)+"\n所持 "+a.gacha.count(c)+" 枚",17,a.WHITE);
        ArrayList<String> learned=GrowthRules.learned(c,lv);a.label(a.body,"習得済み必殺技 "+learned.size()+" / 20",18,a.GOLD);for(int i=0;i<learned.size();i++)a.label(a.body,"Lv."+((i+1)*5)+"  "+learned.get(i),15,a.TEAL);if(lv<100)a.label(a.body,"次の必殺技：Lv."+((lv/5+1)*5),14,a.MUTED);
        Button upgrade=a.button(a.body,"重複カード1枚で限界突破（能力+10%）",()->new AlertDialog.Builder(a).setTitle("限界突破").setMessage("重複カードを1枚消費します。最後の1枚は残ります。").setPositiveButton("強化",(d,w)->{if(a.gacha.limitBreak(c))a.toast("限界突破成功！");else a.toast("強化できませんでした");trainingCard(c);}).setNegativeButton("戻る",null).show());
        upgrade.setEnabled(a.gacha.count(c)>=2&&limit<10&&lv>=5);if(lv<5)a.label(a.body,"限界突破はLv.5から可能です。",14,a.MUTED);
        a.button(a.body,"このカードでCPU対戦",()->{mode=CPU;a.randomBattle(c);});
        a.button(a.body,"カード選択へ戻る",()->a.showBattleCards());
        a.button(a.body,"ホーム",a::home);
    }
    void start(Card p,Card e){
        cancel();if(a.gacha.count(p)<=0){a.toast("入手済みカードを選択してください");a.home();return;}
        if(mode==TRAIN)mode=CPU;
        floor=mode==TOWER?a.gacha.towerFloor():0;
        if(floor>100){towerMenu();return;}
        player=p;enemy=e;playerArt=a.viewingBitmap(p,a.dp(195),a.dp(195));enemyArt=a.viewingBitmap(e,a.dp(195),a.dp(195));active=true;finished=false;won=false;busy=false;turn=1;energy=0;lastStun=-10;
        selectedSpecial="";playerMax=a.gacha.battleHp(p);
        enemyMax=mode==TOWER?Math.max(1,scaled(GrowthRules.BASE_HP,towerScale())):a.gacha.battleHp(e);
        playerHp=playerMax;enemyHp=enemyMax;
        log=(floor>0&&floor%10==0?"BOSS BATTLE！":"BATTLE START！")+"  "+e.name+" が出現！";
        a.battleAudio.startBattle();render();
        busy=true;actions.removeAllViews();a.label(actions,"BATTLE START！",20,a.GOLD);
        final Arena opening=arena;opening.post(()->{if(!active||arena!=opening||!busy)return;visualMove="START";speak(6,false,0,100,2200,BattleDialogue.START,BattleDialogue.START,()->{busy=false;render();});});
    }
    double towerScale(){return 1+floor*.014+(floor%10==0?.35:0);}
    int attackBase(Card c,int type){return c==player||mode!=TOWER?a.gacha.battleAttack(c):scaled(GrowthRules.BASE_ATTACK,towerScale());}
    void chooseSpecial(){
        if(!active||finished||busy||energy<100)return;
        ArrayList<String> learned=GrowthRules.learned(player,a.gacha.level(player));if(learned.isEmpty()){a.toast("Lv.5で最初の必殺技を習得します");return;}
        new AlertDialog.Builder(a).setTitle("必殺技を選択").setItems(learned.toArray(new String[0]),(d,w)->{selectedSpecial=learned.get(w);beginGauge(SPECIAL);}).setNegativeButton("戻る",null).show();
    }
    void render(){
        if(!active)return;
        a.screen(modeTitle()+"  /  "+(floor>0?floor+"F  •  ":"")+"TURN "+turn);
        arena=new Arena();a.body.addView(arena,new LinearLayout.LayoutParams(-1,a.dp(300)));
        info=a.text(log,15,a.WHITE);info.setBackground(a.bg(0xe6213442,8));a.body.addView(info);
        charge=a.text("必殺技ゲージ  "+energy+" / 100",15,a.GOLD);a.body.addView(charge);
        ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(energy);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(a.GOLD));a.body.addView(bar,new LinearLayout.LayoutParams(-1,a.dp(10)));
        actions=a.vertical();a.body.addView(actions);
        if(finished){
            if(mode==TOWER){
                if(won&&a.gacha.towerFloor()<=100)a.button(actions,"次の階へ挑戦",()->a.randomBattle(player));
                else if(!won)a.button(actions,"同じ階に再挑戦",()->a.randomBattle(player));
                a.button(actions,"タワーへ戻る",this::towerMenu);
            }else a.button(actions,"ランダムな相手と再戦",()->a.randomBattle(player));
            a.button(actions,"別のカード",()->a.choose(false));
            a.button(actions,"ホーム",a::home);return;
        }
        LinearLayout r1=new LinearLayout(a);actions.addView(r1);
        actionButton(r1,"通常攻撃",ATTACK,true);
        LinearLayout r2=new LinearLayout(a);actions.addView(r2);actionButton(r2,"防御",GUARD,true);actionButton(r2,"回避",DODGE,true);
        boolean unlocked=a.gacha.level(player)>=5;Button special=a.button(actions,unlocked?"必殺技  "+energy+"%":"必殺技（Lv.5で習得）",this::chooseSpecial);special.setEnabled(unlocked&&energy>=100);
        a.button(actions,"BGM・効果音設定",()->a.battleAudio.settings());a.button(actions,"対戦を終了",this::back);
    }
    void actionButton(LinearLayout row,String name,int type,boolean enabled){
        Button b=new Button(a);b.setAllCaps(false);b.setText(name);b.setTextColor(a.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(a.PANEL));row.addView(b,new LinearLayout.LayoutParams(0,a.dp(51),1));b.setEnabled(enabled);b.setOnClickListener(v->beginGauge(type));
    }
    String actionName(int type){return type==ATTACK?"通常攻撃":type==GUARD?"防御":type==DODGE?"回避":selectedSpecial.isEmpty()?"必殺技":selectedSpecial;}
    void beginGauge(int type){
        if(!active||finished||busy||(type==SPECIAL&&energy<100))return;
        busy=true;actions.removeAllViews();
        a.label(actions,actionName(type)+"  /  高い位置でSTOP！",17,a.GOLD);
        gauge=new TimingGauge(type==SPECIAL?780:type==DODGE?950:1150);
        actions.addView(gauge,new LinearLayout.LayoutParams(-1,a.dp(68)));
        Button stop=a.button(actions,"STOP！",()->{if(!busy||gauge==null||!gauge.running)return;int score=gauge.stop();a.battleAudio.play(BattleAudio.STOP);resolve(type,score);});
        stop.setContentDescription("ゲージを停止して成功度を確定");a.button(actions,"技選択へ戻る",()->{if(gauge!=null)gauge.running=false;busy=false;render();});
    }
    void resolve(int type,int score){
        if(!active||!busy||finished)return;
        actions.removeAllViews();a.label(actions,"STOP  "+score+" %"+(score>=95?"  PERFECT！":""),22,a.GOLD);
        double quality=score/100.0;String grade=score>=95?"PERFECT":score>=75?"GREAT":score>=45?"GOOD":"NORMAL";
        int inflicted=0,received=0;boolean skip=false,evaded=false;double reduction=0;
        log=actionName(type)+"  "+grade+"  "+score+"%";
        if(type==GUARD){reduction=.10+.80*quality;energy=Math.min(100,energy+25);log+=" / 防御率 "+Math.round(reduction*100)+"%";}
        else if(type==DODGE){double chance=score>=95?1:.05+.90*quality;evaded=a.random.nextDouble()<chance;energy=Math.min(100,energy+20);log+=" / 回避率 "+Math.round(chance*100)+"%";}
        else{
            double factor=type==SPECIAL?1.2+1.8*quality:.5+quality;
            inflicted=scaled(attackBase(player,type),factor);
            enemyHp=Math.max(0,enemyHp-inflicted);log+=" / "+inflicted+" ダメージ";
            if(type==SPECIAL)energy=0;else energy=Math.min(100,energy+30+(score>=95?10:0));
        }
        final boolean avoided=evaded;final double defense=reduction;final boolean blocked=skip;
        final int style=type==SPECIAL?4:type==GUARD?2:type==DODGE?3:1;
        final int hit=inflicted;
        visualMove=actionName(type);info.setText(log);charge.setText("必殺技ゲージ  "+energy+" / 100");
        speak(style,false,hit,score,type==SPECIAL?2800:1700,type==SPECIAL?BattleDialogue.SPECIAL:type==GUARD?BattleDialogue.GUARD:type==DODGE?BattleDialogue.DODGE:BattleDialogue.ATTACK,hit>0&&enemyHp>0?BattleDialogue.HIT:-1,()->{
            if(enemyHp<=0){complete(true);return;}
            if(blocked){nextTurn();return;}
            ArrayList<String> enemySkills=GrowthRules.learned(enemy,mode==TOWER?Math.min(100,floor):a.gacha.level(enemy));boolean second=!enemySkills.isEmpty()&&turn%4==0&&a.random.nextBoolean();String cpuMove=second?enemySkills.get(a.random.nextInt(enemySkills.size())):"通常攻撃";
            int incoming=scaled(attackBase(enemy,ATTACK),(.75+a.random.nextDouble()*.45)*(second?1.6:1));
            int damage=avoided?0:scaled(incoming,1-defense);
            playerHp=Math.max(0,playerHp-damage);
            log+="\nCPU："+cpuMove+" / "+(avoided?"回避成功！":damage+" ダメージ");
            visualMove=cpuMove;info.setText(log);
            speak(avoided?3:second?4:1,true,damage,50,avoided?1700:second?2800:1700,second?BattleDialogue.SPECIAL:BattleDialogue.ATTACK,avoided?BattleDialogue.DODGE:defense>0?BattleDialogue.GUARD:playerHp>0?BattleDialogue.HIT:-1,()->{if(playerHp<=0)complete(false);else nextTurn();});
        });
    }
    void nextTurn(){if(turn>=60){finished=true;won=false;log+="\n60ターン終了 / 引き分け";resultDialogue(false,true);return;}turn++;busy=false;render();}
    void complete(boolean victory){
        won=victory;finished=true;
        if(victory){
            int reward=mode==TOWER?200+floor*10+(floor%10==0?500:0):200;
            int xp=mode==TOWER?60+floor*2:50;int oldLv=a.gacha.level(player);
            if(a.gacha.battleReward(player,reward,xp,floor)){
                player.wins++;if(!a.save())player.wins--;
                log+="\nWIN！ "+reward+" P / "+xp+" XP"+(a.gacha.level(player)>oldLv?" / LEVEL UP！":"");
                int newLv=a.gacha.level(player);ArrayList<String> learned=GrowthRules.learned(player,newLv);for(int i=oldLv/5;i<learned.size();i++)log+="\n必殺技習得！ "+learned.get(i);if(floor==100)log+=" / 100階制覇！";
            }else log+="\nWIN！ 報酬保存に失敗しました";
        }else log+="\nLOSE… "+(mode==TOWER?"進行階は維持されます":"");
        info.setText(log);
        speak(5,victory?false:true,0,100,1650,BattleDialogue.DESTROY,-1,()->resultDialogue(victory,false));
    }
    void resultDialogue(boolean victory,boolean draw){
        visualMove="RESULT";int kind=draw?BattleDialogue.DRAW:victory?BattleDialogue.WIN:BattleDialogue.LOSE;
        int other=draw?BattleDialogue.DRAW:victory?BattleDialogue.LOSE:BattleDialogue.WIN;
        speak(7,false,0,100,2400,kind,other,()->{a.battleAudio.stopBattle();if(!draw)a.battleAudio.play(victory?BattleAudio.WIN:BattleAudio.LOSE);busy=false;render();});
    }
    void speak(int style,boolean fromEnemy,int damage,int score,int duration,int kind,int reactionKind,Runnable done){
        Card source=(style==5?!fromEnemy:fromEnemy)?enemy:player,other=fromEnemy?player:enemy;
        String spoken=dialogue.next(kind,false,a.random),reaction=reactionKind<0?"":dialogue.next(reactionKind,false,a.random);
        log+="\n"+source.name+"："+spoken;if(!reaction.isEmpty())log+="\n"+other.name+"："+reaction;
        info.setText(log);info.setMaxLines(6);info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        animate(style,fromEnemy,damage,score,duration,kind,reactionKind,spoken,reaction,done);
    }
    void animate(int style,boolean fromEnemy,int damage,int score,int duration,int kind,int reactionKind,String spoken,String reaction,Runnable done){
        if(!active)return;final Arena target=arena;target.style=style;target.fromEnemy=fromEnemy;target.damage=damage;target.score=score;target.move=visualMove;target.fxType=CombatFx.type(visualMove);target.progress=0;target.spoken=spoken;target.reaction=reaction;target.kind=kind;target.reactionKind=reactionKind;
        if(style<=5)a.battleAudio.play(style==5?BattleAudio.DESTROY:style==4?BattleAudio.SPECIAL:style==2?BattleAudio.GUARD:style==3?BattleAudio.DODGE:CombatFx.sound(target.fxType));
        effect=ValueAnimator.ofFloat(0,1);effect.setDuration(duration);
        final boolean[] cues={false,false};final long[] last={0};effect.addUpdateListener(v->{target.progress=(Float)v.getAnimatedValue();if(style==4&&!cues[0]&&target.progress>=.34f){cues[0]=true;a.battleAudio.play(CombatFx.sound(target.fxType));}if(damage>0&&!cues[1]&&target.progress>=(style==4?.64f:.48f)){cues[1]=true;a.battleAudio.play(BattleAudio.HIT);}long now=SystemClock.uptimeMillis();if(now-last[0]>=33||target.progress>=1){last[0]=now;target.invalidate();}});
        effect.addListener(new AnimatorListenerAdapter(){boolean cancelled;
            @Override public void onAnimationCancel(Animator animator){cancelled=true;}
            @Override public void onAnimationEnd(Animator animator){if(!cancelled&&active&&target.isAttachedToWindow()){target.style=0;target.invalidate();done.run();}}
        });effect.start();
    }
    void back(){
        if(!active){selectionBack();return;}
        if(busy){if(gauge!=null&&gauge.running){gauge.running=false;busy=false;render();return;}a.toast("戦闘演出中です");return;}
        if(finished){if(mode==TOWER)towerMenu();else a.home();return;}
        new AlertDialog.Builder(a).setTitle("対戦終了").setMessage("現在の対戦を終了しますか？").setPositiveButton("終了",(d,w)->{if(mode==TOWER)towerMenu();else a.home();}).setNegativeButton("続ける",null).show();
    }
    final class TimingGauge extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final long start=SystemClock.uptimeMillis();final int period;
        boolean running=true;int shown=0;
        TimingGauge(int period){super(a);this.period=period;setContentDescription("タイミングゲージ");}
        int stop(){running=false;invalidate();return shown;}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight(),l=a.dp(13),r=w-l,t=h*.33f,b=h*.77f;
            if(r<=l)return;
            if(running){double phase=((SystemClock.uptimeMillis()-start)%(period*2L))/(double)period;shown=(int)Math.round(100*(phase<=1?phase:2-phase));}
            p.setShader(new LinearGradient(l,t,r,t,new int[]{0xffbd384d,0xffe6a338,0xff62d6ae,0xfff8ed88},new float[]{0,.45f,.75f,1},Shader.TileMode.CLAMP));c.drawRoundRect(new RectF(l,t,r,b),a.dp(5),a.dp(5),p);p.setShader(null);
            p.setColor(0x66ffffff);c.drawRect(l+(r-l)*.95f,t,r,b,p);
            float x=l+(r-l)*shown/100f;p.setColor(Color.BLACK);p.setStrokeWidth(a.dp(5));c.drawLine(x,t-a.dp(5),x,b+a.dp(4),p);p.setColor(Color.WHITE);p.setStrokeWidth(a.dp(2));c.drawLine(x,t-a.dp(5),x,b+a.dp(4),p);
            p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(a.dp(14));p.setTextAlign(Paint.Align.CENTER);c.drawText(shown+"%",w/2,h*.24f,p);
            if(running)postInvalidateOnAnimation();
        }
    }
    final class Arena extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final Bitmap pArt=playerArt,eArt=enemyArt;
        final Random particles=new Random(821);final float[] seeds=new float[100];
        int style,damage,score,fxType,kind,reactionKind;boolean fromEnemy;float progress;String move="",spoken="",reaction="";
        Arena(){super(a);for(int i=0;i<seeds.length;i++)seeds[i]=particles.nextFloat();setContentDescription("バトルフィールド "+player.name+" 対 "+enemy.name);}
        void fill(Canvas c,RectF r,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRect(r,p);}
        void line(Canvas c,float x,float y,float xx,float yy,int color,float width){p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(color);c.drawLine(x,y,xx,yy,p);p.setStyle(Paint.Style.FILL);}
        void text(Canvas c,String s,float x,float y,float size,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.DEFAULT_BOLD);p.setColor(color);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);}
        void circle(Canvas c,float x,float y,float r,int color){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,Math.max(0,r),p);}
        void card(Canvas c,Bitmap art,RectF slot,boolean dead,boolean burning,boolean hit){
            if(dead&&!burning)return;
            c.save();if(hit)c.translate((float)Math.sin(progress*35)*8*(1-progress),0);
            float remaining=burning?Math.max(0,1-progress):1;int alpha=burning?(int)(255*Math.min(1,remaining*2)):255;
            RectF dst=new RectF(slot);
            if(art!=null){float k=Math.min(slot.width()/art.getWidth(),slot.height()/art.getHeight()),w=art.getWidth()*k,h=art.getHeight()*k;dst.set(slot.centerX()-w/2,slot.centerY()-h/2,slot.centerX()+w/2,slot.centerY()+h/2);}
            if(burning)c.clipRect(dst.left,dst.top,dst.right,dst.top+dst.height()*remaining);
            p.setShader(null);p.setColor(Color.WHITE);p.setAlpha(alpha);if(art!=null)c.drawBitmap(art,null,dst,p);else{fill(c,dst,0xff354b60);text(c,"CARD",dst.centerX(),dst.centerY(),16,Color.WHITE);}p.setAlpha(255);c.restore();
            if(burning){float edge=dst.top+dst.height()*remaining;for(int i=0;i<55;i++){
                float t=seeds[i],x=dst.left+t*dst.width(),y=edge+(seeds[i+1]-.5f)*60-progress*40;
                float radius=(4+seeds[i+2]*14)*(1-progress*.65f);
                circle(c,x,y,radius,((int)(200*(1-progress*.65f))<<24)|0xff5200);
                circle(c,x+2,y-4,radius*.48f,0xdfffde58);
            }text(c,"DESTROYED",dst.centerX(),Math.min(dst.bottom,dst.centerY()+15),17,0xffffc064);}
        }
        void hp(Canvas c,RectF r,String name,int value,int max,int color){
            fill(c,r,0xc50a1522);float l=r.left+5,top=r.top+24,w=r.width()-10;
            String shortName=name.length()>14?name.substring(0,14)+"…":name;
            text(c,shortName,r.centerX(),r.top+15,13,Color.WHITE);
            fill(c,new RectF(l,top,l+w,top+7),0xff4e4652);fill(c,new RectF(l,top,l+w*Math.max(0,value)/(float)Math.max(1,max),top+7),color);
            text(c,"HP "+value+" / "+max,r.centerX(),r.top+46,12,Color.WHITE);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float scale=Math.min(getWidth()/340f,getHeight()/300f);if(scale<=0)return;
            c.save();c.translate((getWidth()-340*scale)/2,(getHeight()-300*scale)/2);c.scale(scale,scale);
            p.setShader(new LinearGradient(0,0,340,300,new int[]{0xff172a43,0xff3c2848,0xff091420},null,Shader.TileMode.CLAMP));p.setColor(Color.WHITE);c.drawRoundRect(new RectF(0,0,340,300),12,12,p);p.setShader(null);
            for(int i=0;i<9;i++){float y=180+i*i*1.6f;if(y<300)line(c,0,y,340,y,0x336fc6ed,1);}
            for(int i=-4;i<=4;i++)line(c,170+i*15,150,170+i*100,300,0x336fc6ed,1);
            RectF er=eArt!=null&&eArt.getWidth()>eArt.getHeight()?new RectF(8,16,132,157):new RectF(22,16,124,157),pr=pArt!=null&&pArt.getWidth()>pArt.getHeight()?new RectF(208,143,332,284):new RectF(216,143,318,284);
            boolean burnEnemy=style==5&&!fromEnemy,burnPlayer=style==5&&fromEnemy;
            card(c,eArt,er,enemyHp==0&&finished,burnEnemy,(style==1||style==4)&&!fromEnemy);
            card(c,pArt,pr,playerHp==0&&finished,burnPlayer,(style==1||style==4)&&fromEnemy);
            hp(c,new RectF(137,16,331,68),enemy.name,enemyHp,enemyMax,0xffef6e65);
            hp(c,new RectF(9,228,204,280),player.name+" Lv."+a.gacha.level(player),playerHp,playerMax,0xff52d5b1);
            text(c,floor>0&&floor%10==0?"BOSS":"VS",170,150,22,0xffdfc17a);
            float sx=fromEnemy?er.centerX():pr.centerX(),sy=fromEnemy?er.centerY():pr.centerY(),tx=fromEnemy?pr.centerX():er.centerX(),ty=fromEnemy?pr.centerY():er.centerY();
            if(style==1||style==4){
                boolean special=style==4;
                if(special&&progress<.34f){CombatFx.cinematic(c,p,fromEnemy?eArt:pArt,null,fromEnemy?enemy.name:player.name,move,fxType,progress,340,300,fromEnemy);}
                else{float q=CombatFx.phase(progress,special);CombatFx.attack(c,p,fxType,sx,sy,tx,ty,q,special,fromEnemy?eArt:pArt);
                    if(q>.45f)text(c,"-"+damage,tx,ty-22-q*16,23,0xffffe9a2);
                    if(special)CombatFx.text(c,p,move,170,113,21,320,0xffffd76b);}
            }else if(style==2||style==3){float x=pr.centerX(),y=pr.centerY();p.setStyle(Paint.Style.STROKE);p.setColor(style==2?0xff58cbff:0xff9bffdb);p.setStrokeWidth(4);c.drawCircle(x,y,38+progress*45,p);p.setStyle(Paint.Style.FILL);text(c,style==2?"GUARD":"DODGE",170,110,23,0xffa8ffff);}
            if(style==5){float k=1-progress;circle(c,tx,ty,20+25*k,((int)(90*k)<<24)|0xffa100);}
            if(style!=0&&!(style==4&&progress<.34f)){
                boolean reacting=reactionKind>=0&&progress>=(style==4?.70f:.50f);
                boolean side=style==5?!fromEnemy:reacting?!fromEnemy:fromEnemy;
                if(style>=5||reacting||progress<(style==4?.56f:.49f)||reactionKind<0&&progress<.78f)
                    BattleDialogue.draw(c,p,side?eArt:pArt,side?enemy.name:player.name,reacting?reaction:spoken,BattleDialogue.TITLES[reacting?reactionKind:kind],side,340,300);
            }
            c.restore();
        }
    }
}
