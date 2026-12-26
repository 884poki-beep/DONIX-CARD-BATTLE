package com.donix.cardbattle;

import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import com.donix.cardbattle.CardRules.Card;

/** Non-destructive red-channel viewing and adjustable crop for vintage cards. */
final class Scouter {
    static final int NORMAL=0, RED=1, CONTRAST=2, DOTS=3;
    static RectF rotate(RectF r,int degrees){
        int n=((degrees%360)+360)%360;
        if(n==90)return new RectF(1-r.bottom,r.left,1-r.top,r.right);
        if(n==180)return new RectF(1-r.right,1-r.bottom,1-r.left,1-r.top);
        if(n==270)return new RectF(r.top,1-r.right,r.bottom,1-r.left);
        return new RectF(r);
    }
    static RectF bounds(Card c,int rotation){
        if(c.scouterW<=0||c.scouterH<=0)return new RectF(.21f,.03f,.79f,.18f);
        RectF r=new RectF(c.scouterX/1000f,c.scouterY/1000f,(c.scouterX+c.scouterW)/1000f,(c.scouterY+c.scouterH)/1000f);
        return rotate(r,rotation);
    }
    static Bitmap crop(Bitmap src,RectF region){
        int w=src.getWidth(),h=src.getHeight();
        int x=Math.max(0,Math.min(w-1,Math.round(region.left*w))),y=Math.max(0,Math.min(h-1,Math.round(region.top*h)));
        int right=Math.max(x+1,Math.min(w,Math.round(region.right*w))),bottom=Math.max(y+1,Math.min(h,Math.round(region.bottom*h)));
        return Bitmap.createBitmap(src,x,y,right-x,bottom-y);
    }
    static int clamp(int n){return Math.max(0,Math.min(255,n));}
    static Bitmap filter(Bitmap src,int mode,int strength){
        if(mode==NORMAL)return src;
        int w=src.getWidth(),h=src.getHeight(),size=w*h;
        int[] px=new int[size],red=new int[size];src.getPixels(px,0,w,0,0,w,h);
        for(int i=0;i<size;i++)red[i]=Color.red(px[i]);
        if(mode==DOTS){
            int radius=Math.max(1,Math.min(12,Math.round(w/125f)));
            red=blur(red,w,h,radius);
        }
        int[] histogram=new int[256];for(int v:red)histogram[v]++;
        int threshold=Math.max(1,size/50),lo=0,hi=255,sum=0;
        while(lo<254&&(sum+=histogram[lo])<threshold)lo++;
        sum=0;while(hi>1&&(sum+=histogram[hi])<threshold)hi--;
        if(hi-lo<8){lo=Math.max(0,lo-4);hi=Math.min(255,hi+4);}
        final float mix=Math.max(0,Math.min(100,strength))/100f;
        for(int i=0;i<size;i++){
            int v=red[i],enhanced=clamp(Math.round((v-lo)*255f/Math.max(1,hi-lo)));
            int a=Color.alpha(px[i]);
            if(mode==RED){int intensity=clamp(Math.round(v*(1+.15f*mix)));px[i]=Color.argb(a,intensity,Math.round(intensity*(1-mix)*.75f),Math.round(intensity*(1-mix)*.75f));}
            else{int q=clamp(Math.round(v*(1-mix)+enhanced*mix));px[i]=Color.argb(a,q,q,q);}
        }
        return Bitmap.createBitmap(px,w,h,Bitmap.Config.ARGB_8888);
    }
    private static int[] blur(int[] in,int w,int h,int radius){
        int[] mid=new int[in.length],out=new int[in.length];int span=radius*2+1;
        for(int y=0;y<h;y++){
            int base=y*w,sum=0;for(int k=-radius;k<=radius;k++)sum+=in[base+Math.max(0,Math.min(w-1,k))];
            for(int x=0;x<w;x++){mid[base+x]=sum/span;sum+=in[base+Math.min(w-1,x+radius+1)]-in[base+Math.max(0,x-radius)];}
        }
        for(int x=0;x<w;x++){
            int sum=0;for(int k=-radius;k<=radius;k++)sum+=mid[Math.max(0,Math.min(h-1,k))*w+x];
            for(int y=0;y<h;y++){out[y*w+x]=sum/span;sum+=mid[Math.min(h-1,y+radius+1)*w+x]-mid[Math.max(0,y-radius)*w+x];}
        }return out;
    }
    static void show(MainActivity a,Card card,Bitmap oriented,int rotation){
        if(oriented==null)return;
        if(a.cards.contains(card)&&a.gacha.count(card)==0){a.toast("入手済みカードでスカウターを使用できます");return;}
        Dialog dlg=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        LinearLayout panel=a.vertical();panel.setBackgroundColor(0xff101820);panel.setPadding(a.dp(8),a.dp(6),a.dp(8),a.dp(6));
        TextView title=a.text("DONIX SCOUTER / "+card.name,18,a.GOLD);title.setGravity(Gravity.CENTER);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);panel.addView(title);
        ScrollView sc=new ScrollView(a);panel.addView(sc,new LinearLayout.LayoutParams(-1,0,1));LinearLayout body=a.vertical();sc.addView(body);
        final RectF region=bounds(card,rotation);
        final int[] mode={RED},strength={85};
        a.label(body,"枠をドラッグして隠し文字の範囲を指定",14,a.TEAL);
        RegionView preview=new RegionView(a,oriented,region);body.addView(preview,new LinearLayout.LayoutParams(-1,a.dp(210)));
        ImageView result=new ImageView(a);result.setScaleType(ImageView.ScaleType.FIT_CENTER);result.setBackgroundColor(0xff20232a);
        a.label(body,"拡大プレビュー",15,a.GOLD);body.addView(result,new LinearLayout.LayoutParams(-1,a.dp(145)));
        Runnable refresh=()->{
            Bitmap area=crop(oriented,region);
            // Limit work during interactive adjustment while retaining the sampled source.
            if(area.getWidth()>900||area.getHeight()>900){float f=900f/Math.max(area.getWidth(),area.getHeight());area=Bitmap.createScaledBitmap(area,Math.max(1,Math.round(area.getWidth()*f)),Math.max(1,Math.round(area.getHeight()*f)),true);}
            result.setImageBitmap(filter(area,mode[0],strength[0]));preview.invalidate();
        };
        preview.changed=refresh;
        LinearLayout modes=new LinearLayout(a);body.addView(modes);
        String[] names={"通常","赤フィルター","強調","粒除去"};
        for(int i=0;i<names.length;i++){final int m=i;Button b=new Button(a);b.setText(names[i]);b.setTextSize(12);modes.addView(b,new LinearLayout.LayoutParams(0,a.dp(48),1));b.setOnClickListener(v->{mode[0]=m;refresh.run();});}
        TextView amount=a.text("強調度 "+strength[0]+"%",14,a.TEAL);body.addView(amount);SeekBar slider=new SeekBar(a);slider.setMax(100);slider.setProgress(strength[0]);body.addView(slider);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){strength[0]=n;amount.setText("強調度 "+n+"%");}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){refresh.run();}
        });
        LinearLayout arrows=new LinearLayout(a);body.addView(arrows);
        String[] keys={"←","→","↑","↓","－","＋"};
        for(int i=0;i<keys.length;i++){final int k=i;Button b=new Button(a);b.setText(keys[i]);arrows.addView(b,new LinearLayout.LayoutParams(0,a.dp(44),1));b.setOnClickListener(v->{
            if(k<4){float dx=k==0?-.01f:k==1?.01f:0,dy=k==2?-.01f:k==3?.01f:0;region.offset(dx,dy);}
            else{float f=k==4?.9f:1.1f,cx=region.centerX(),cy=region.centerY(),w=Math.max(.03f,Math.min(1,region.width()*f)),h=Math.max(.03f,Math.min(1,region.height()*f));region.set(cx-w/2,cy-h/2,cx+w/2,cy+h/2);}
            constrain(region);refresh.run();
        });}
        a.button(body,"範囲を初期位置に戻す",()->{region.set(.21f,.03f,.79f,.18f);refresh.run();});
        a.label(body,"赤色成分の差を使って表示します。印刷や画像圧縮で情報が失われていると読めない場合があります。",12,a.MUTED);
        a.button(panel,"このカードの範囲を保存",()->{
            RectF r=rotate(region,-rotation);int ox=card.scouterX,oy=card.scouterY,ow=card.scouterW,oh=card.scouterH;
            card.scouterX=Math.round(r.left*1000);card.scouterY=Math.round(r.top*1000);card.scouterW=Math.max(1,Math.round(r.right*1000)-card.scouterX);card.scouterH=Math.max(1,Math.round(r.bottom*1000)-card.scouterY);
            if(a.cards.contains(card)&&!a.save()){card.scouterX=ox;card.scouterY=oy;card.scouterW=ow;card.scouterH=oh;return;}
            a.toast("スカウター範囲を保存しました");
        });
        a.button(panel,"カード鑑賞へ戻る",dlg::dismiss);
        refresh.run();dlg.setContentView(panel);dlg.show();if(dlg.getWindow()!=null)dlg.getWindow().setLayout(-1,-1);
    }
    static void constrain(RectF r){
        if(r.left<0)r.offset(-r.left,0);if(r.right>1)r.offset(1-r.right,0);
        if(r.top<0)r.offset(0,-r.top);if(r.bottom>1)r.offset(0,1-r.bottom);
    }
    static final class RegionView extends View{
        final Bitmap image;final RectF region,display=new RectF();final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float x0,y0;Runnable changed;
        RegionView(MainActivity a,Bitmap b,RectF r){super(a);image=b;region=r;setContentDescription("スカウター範囲選択");}
        @Override protected void onDraw(Canvas c){
            float s=Math.min(getWidth()/(float)image.getWidth(),getHeight()/(float)image.getHeight()),w=image.getWidth()*s,h=image.getHeight()*s;
            display.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);c.drawBitmap(image,null,display,p);
            RectF r=new RectF(display.left+region.left*w,display.top+region.top*h,display.left+region.right*w,display.top+region.bottom*h);
            p.setColor(0x44ff3535);c.drawRect(r,p);p.setColor(0xffffd86a);p.setStrokeWidth(3);p.setStyle(Paint.Style.STROKE);c.drawRect(r,p);p.setStyle(Paint.Style.FILL);
        }
        float nx(float x){return Math.max(0,Math.min(1,(x-display.left)/Math.max(1,display.width())));}
        float ny(float y){return Math.max(0,Math.min(1,(y-display.top)/Math.max(1,display.height())));}
        @Override public boolean onTouchEvent(MotionEvent e){
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){if(!display.contains(e.getX(),e.getY()))return false;x0=nx(e.getX());y0=ny(e.getY());getParent().requestDisallowInterceptTouchEvent(true);return true;}
            if(e.getActionMasked()==MotionEvent.ACTION_MOVE||e.getActionMasked()==MotionEvent.ACTION_UP){
                float x=nx(e.getX()),y=ny(e.getY());
                if(Math.abs(x-x0)>=.025f&&Math.abs(y-y0)>=.025f){region.set(Math.min(x,x0),Math.min(y,y0),Math.max(x,x0),Math.max(y,y0));invalidate();}
                if(e.getActionMasked()==MotionEvent.ACTION_UP){getParent().requestDisallowInterceptTouchEvent(false);if(changed!=null)changed.run();performClick();}return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){getParent().requestDisallowInterceptTouchEvent(false);if(changed!=null)changed.run();return true;}
            return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
