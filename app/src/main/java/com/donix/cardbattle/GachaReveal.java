package com.donix.cardbattle;

import android.animation.*;
import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import com.donix.cardbattle.CardRules.Card;

/** Ten-draw presentation only. All ownership and point changes are committed before this screen. */
final class GachaReveal extends View {
    interface Listener { void stateChanged(int index,boolean open,boolean busy,boolean ready);void sound(int type);void finished(); }
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Camera camera=new Camera();final Matrix matrix=new Matrix();
    final ArrayList<Gacha.DrawResult> results;
    final Bitmap[] art;final boolean[] ready;
    final File store;final Listener listener;final float density;
    int index=0;boolean open,busy,closed;float turn,depart,shine=1;
    ValueAnimator motion,glint;Thread loader;
    final Handler main=new Handler(Looper.getMainLooper());
    GachaReveal(Context context,File store,ArrayList<Gacha.DrawResult> results,Listener listener){
        super(context);this.store=store;this.results=new ArrayList<>(results);this.listener=listener;
        density=getResources().getDisplayMetrics().density;art=new Bitmap[results.size()];ready=new boolean[results.size()];
        setClickable(true);setFocusable(true);setOnClickListener(v->advance());setContentDescription("未開封カード。タップしてめくる");
    }
    static int rarity(Card c){
        String s=c.rarity==null?"":c.rarity.trim().toUpperCase(Locale.ROOT);
        if(s.matches("SSR|UR|LR|PR|SEC|SP|HR|SAR"))return 2;
        if(s.matches("SR|RR|RRR|AR"))return 1;return 0;
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();if(loader!=null||closed)return;
        loader=new Thread(()->{
            HashMap<String,Bitmap> loaded=new HashMap<>();
            for(int i=0;i<results.size();i++){
                if(Thread.currentThread().isInterrupted())return;
                Card card=results.get(i).card;String key=card.id+":"+card.viewRotation;
                Bitmap b=loaded.get(key);if(!loaded.containsKey(key)){b=MobileBattle.loadThumbnail(new File(store,card.id+".jpg").getPath(),card.viewRotation,960);loaded.put(key,b);}
                final Bitmap bitmap=b;final int slot=i;
                main.post(()->{if(closed)return;art[slot]=bitmap;ready[slot]=true;if(slot==index){notifyState();invalidate();}});
            }
        },"donix-ten-reveal");loader.start();
    }
    void notifyState(){if(!closed)listener.stateChanged(index,open,busy,ready[index]);}
    void advance(){
        if(closed||busy||!ready[index])return;
        if(!open){flip();return;}
        if(index+1>=results.size()){finish();return;}
        busy=true;notifyState();listener.sound(GachaSound.PAGE);
        motion=ValueAnimator.ofFloat(0,1);motion.setDuration(300);motion.setInterpolator(new AccelerateDecelerateInterpolator());
        motion.addUpdateListener(a->{depart=(Float)a.getAnimatedValue();invalidate();});
        motion.addListener(new AnimatorListenerAdapter(){boolean cancelled;@Override public void onAnimationCancel(Animator a){cancelled=true;}@Override public void onAnimationEnd(Animator a){if(cancelled||closed)return;index++;depart=0;turn=0;shine=1;open=false;busy=false;motion=null;setContentDescription((index+1)+"枚目の未開封カード。タップしてめくる");notifyState();invalidate();}});
        motion.start();
    }
    void flip(){
        busy=true;turn=0;shine=1;notifyState();listener.sound(GachaSound.FLIP);
        final int tier=rarity(results.get(index).card);motion=ValueAnimator.ofFloat(0,1);motion.setDuration(tier==2?800:560);motion.setInterpolator(new AccelerateDecelerateInterpolator());
        final boolean[] sounded={false};
        motion.addUpdateListener(a->{turn=(Float)a.getAnimatedValue();if(!sounded[0]&&turn>=.52f){sounded[0]=true;if(tier>0)listener.sound(tier==2?GachaSound.JACKPOT:GachaSound.RARE);}invalidate();});
        motion.addListener(new AnimatorListenerAdapter(){boolean cancelled;@Override public void onAnimationCancel(Animator a){cancelled=true;}@Override public void onAnimationEnd(Animator a){if(cancelled||closed)return;open=true;busy=false;turn=1;motion=null;setContentDescription(results.get(index).card.name+"。タップして次へ");notifyState();startShine(tier);invalidate();}});
        motion.start();
    }
    void startShine(int tier){
        if(glint!=null){glint.removeAllListeners();glint.cancel();}
        shine=0;glint=ValueAnimator.ofFloat(0,1);glint.setDuration(tier==2?1050:tier==1?750:440);glint.addUpdateListener(a->{shine=(Float)a.getAnimatedValue();invalidate();});glint.start();
    }
    void finish(){if(closed)return;listener.sound(GachaSound.PAGE);stop();listener.finished();}
    void stop(){
        if(closed)return;closed=true;main.removeCallbacksAndMessages(null);if(loader!=null)loader.interrupt();
        if(motion!=null){motion.removeAllListeners();motion.removeAllUpdateListeners();motion.cancel();motion=null;}
        if(glint!=null){glint.removeAllListeners();glint.removeAllUpdateListeners();glint.cancel();glint=null;}
    }
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    static void fill(Paint p,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);}
    static void back(Canvas c,Paint p,RectF r){
        float w=r.width(),h=r.height(),unit=Math.min(w,h);if(unit<=0)return;
        p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{0xff21445c,0xff071a2a,0xff102d43},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(r,unit*.035f,unit*.035f,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,unit*.016f));p.setColor(0xffd9b671);
        RectF inner=new RectF(r);inner.inset(unit*.045f,unit*.045f);c.drawRoundRect(inner,unit*.022f,unit*.022f,p);
        inner.inset(unit*.027f,unit*.027f);p.setColor(0xff49c6db);p.setStrokeWidth(Math.max(1,unit*.006f));c.drawRoundRect(inner,unit*.02f,unit*.02f,p);p.setStyle(Paint.Style.FILL);
        float logo=unit*.62f;DonixTheme.logo(c,p,r.centerX()-logo/2,r.centerY()-logo*.65f,logo);
        DonixTheme.label(c,p,"DONIX",r.centerX(),r.centerY()+logo*.47f,unit*.16f,0xffe4c478,w*.78f);
        DonixTheme.label(c,p,"CARD BATTLE",r.centerX(),r.centerY()+logo*.70f,unit*.069f,0xffa8e6ee,w*.76f);
    }
    void front(Canvas c,RectF r,Bitmap bitmap,int tier){
        if(bitmap==null){fill(p,0xff203545);c.drawRoundRect(r,4*density,4*density,p);DonixTheme.label(c,p,"画像なし",r.centerX(),r.centerY(),16*density,Color.WHITE,r.width()*.9f);return;}
        // Preserve the actual card aspect and orientation. The small paper edge is separate.
        fill(p,0xff101922);c.drawRoundRect(r,3*density,3*density,p);
        float scale=Math.min(r.width()/bitmap.getWidth(),r.height()/bitmap.getHeight());
        float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;
        RectF face=new RectF(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2);
        fill(p,Color.WHITE);c.drawBitmap(bitmap,null,face,p);
        if(shine<1&&open){
            c.save();c.clipRect(face);float x=face.left-face.width()*.9f+shine*face.width()*2.8f;
            int[] colors=tier==2?new int[]{0x00ffffff,0x667bdcff,0x99fff1b7,0x77ffc4f2,0x00ffffff}:new int[]{0x00ffffff,tier==1?0x88fff3b9:0x44ffffff,0x00ffffff};
            p.setShader(new LinearGradient(x,face.top,x+face.width()*.62f,face.bottom,colors,null,Shader.TileMode.CLAMP));p.setStyle(Paint.Style.FILL);c.drawRect(face,p);p.setShader(null);c.restore();
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        Bitmap bitmap=art[index];boolean showing=open||turn>=.5f;int tier=showing?rarity(results.get(index).card):0;
        float ratio=bitmap!=null&&showing?bitmap.getWidth()/(float)bitmap.getHeight():.714f;
        // Keep a portrait-size deck while closed; landscape fronts unfold into a wide card.
        float f=open?1:Math.max(0,Math.min(1,(turn-.5f)*2));
        ratio=.714f+(ratio-.714f)*f;
        float offset=2.0f*density,layers=results.size()-index-1;
        float cw=Math.min(w-36*density-layers*offset,(h-38*density-layers*offset)*ratio),ch=cw/Math.max(.2f,ratio);if(cw<=0||ch<=0)return;
        float x=(w-cw-layers*offset)/2,y=(h-ch-layers*offset)/2;
        RectF r=new RectF(x,y,x+cw,y+ch);
        fill(p,0x66000000);c.drawRoundRect(new RectF(x+4*density,y+7*density,x+cw+layers*offset+7*density,y+ch+layers*offset+9*density),8*density,8*density,p);
        for(int i=(int)layers;i>=1;i--){float z=i*offset;RectF edge=new RectF(x+z,y+z,x+cw+z,y+ch+z);fill(p,i%2==0?0xffd5d8d3:0xffabb7bf);c.drawRoundRect(edge,2*density,2*density,p);fill(p,0xff6a8190);c.drawRect(edge.left+3*density,edge.bottom-1*density,edge.right-2*density,edge.bottom,p);}
        if(depart>0&&layers>0){back(c,p,r);}
        float lift=(float)Math.sin(turn*Math.PI)*12*density;
        if(tier>0&&showing&&shine<1){float glow=(1-shine);p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(r.centerX(),r.centerY(),Math.max(cw,ch)*.69f,new int[]{tier==2?0x88df8cff:0x88ffe6a3,0x00000000},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);for(int i=0;i<(tier==2?16:8);i++){double angle=i*2.399+shine*.5;float rr=Math.min(cw,ch)*(.48f+.3f*shine);float px=r.centerX()+(float)Math.cos(angle)*rr,py=r.centerY()+(float)Math.sin(angle)*rr;fill(p,((int)(170*glow)<<24)|(tier==2?0xc9faff:0xffdd8c));c.drawCircle(px,py,2.5f*density,p);}}
        c.save();c.translate(-depart*w*.9f,-lift-depart*h*.12f);c.rotate(-depart*13,r.centerX(),r.centerY());
        if(turn>0&&turn<1){camera.save();camera.setLocation(0,0,-12);camera.rotateY(showing?(turn-1)*180:turn*180);camera.getMatrix(matrix);camera.restore();matrix.preTranslate(-r.centerX(),-r.centerY());matrix.postTranslate(r.centerX(),r.centerY());c.concat(matrix);}
        fill(p,0x77000000);c.drawRoundRect(new RectF(r.left+2*density,r.top+5*density,r.right+3*density,r.bottom+5*density),4*density,4*density,p);
        fill(p,0xffe1dfd5);c.drawRoundRect(new RectF(r.left,r.top+1*density,r.right+1.2f*density,r.bottom+1.6f*density),3*density,3*density,p);
        if(showing)front(c,r,bitmap,tier);else back(c,p,r);
        c.restore();
    }
}
