package com.donix.cardbattle;

import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import com.donix.cardbattle.CardRules.Card;

/** Non-destructive red-channel viewing and adjustable crop for vintage cards. */
final class Scouter {
    static final int NORMAL=0, RED=1, CONTRAST=2, DOTS=3, GREEN=4, BLUE=5, RG=6, RB=7, GB=8, AUTO=9;
    static final String[] MODES={"通常","赤フィルター","赤・強調","粒除去（赤）","緑成分","青成分","赤－緑","赤－青","緑－青","自動候補"};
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
    static int[] channel(int[] pixels,int mode){
        int[] out=new int[pixels.length];
        for(int i=0;i<pixels.length;i++){int c=pixels[i],r=Color.red(c),g=Color.green(c),b=Color.blue(c);
            out[i]=mode==GREEN?g:mode==BLUE?b:mode==RG?(r-g+255)/2:mode==RB?(r-b+255)/2:mode==GB?(g-b+255)/2:r;
        }return out;
    }
    static int[] range(int[] values){
        int[] hist=new int[256];for(int v:values)hist[v]++;
        int threshold=Math.max(1,values.length/100),lo=0,hi=255,sum=0;
        while(lo<255&&(sum+=hist[lo])<threshold)lo++;
        sum=0;while(hi>0&&(sum+=hist[hi])<threshold)hi--;
        if(hi-lo<10){int center=(lo+hi)/2;lo=Math.max(0,center-5);hi=Math.min(255,center+5);}
        return new int[]{lo,hi};
    }
    // Prefer a channel with coherent low-frequency variation over high-frequency dot noise.
    // This is only a suggested candidate; it does not recognize or invent text.
    static int suggest(int[] pixels,int w,int h,int radius){
        int best=CONTRAST;double bestScore=-1;
        for(int mode:new int[]{CONTRAST,GREEN,BLUE,RG,RB,GB}){
            int[] v=channel(pixels,mode),smooth=blur(v,w,h,Math.max(1,radius));
            int[] r=range(smooth);double residual=0,edge=0;int n=0,step=Math.max(1,Math.min(w,h)/120);
            for(int y=step;y<h;y+=step)for(int x=step;x<w;x+=step){int k=y*w+x;residual+=Math.abs(v[k]-smooth[k]);edge+=Math.abs(smooth[k]-smooth[k-step])+Math.abs(smooth[k]-smooth[k-step*w]);n++;}
            double score=(r[1]-r[0])*(edge/Math.max(1,n)+.5)/(1+residual/Math.max(1,n));
            if(score>bestScore){bestScore=score;best=mode;}
        }return best;
    }
    static Bitmap filter(Bitmap src,int mode,int strength,int brightness,int dots,boolean invert,int[] selectedMode){
        int w=src.getWidth(),h=src.getHeight(),size=w*h;
        if(mode==NORMAL){selectedMode[0]=NORMAL;return src;}
        int[] px=new int[size];src.getPixels(px,0,w,0,0,w,h);
        int radius=dots==0?0:Math.min(20,Math.max(1,Math.round(dots*Math.max(w,h)/600f)));
        int actual=mode==AUTO?suggest(px,w,h,Math.max(1,radius)):mode;selectedMode[0]=actual;
        int[] values=channel(px,actual);
        if(actual!=RED&&(radius>0||actual==DOTS||mode==AUTO))values=blur(values,w,h,Math.max(1,radius));
        int[] r=range(values);int lo=r[0],hi=r[1];float mix=Math.max(0,Math.min(100,strength))/100f;
        for(int i=0;i<size;i++){
            int v=values[i],enhanced=clamp(Math.round((v-lo)*255f/Math.max(1,hi-lo)));
            int q=clamp(Math.round(v*(1-mix)+enhanced*mix)+brightness);
            if(invert)q=255-q;
            int a=Color.alpha(px[i]);
            if(actual==RED)px[i]=Color.argb(a,q,Math.round(q*.12f),Math.round(q*.12f));
            else px[i]=Color.argb(a,q,q,q);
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
        TextView title=a.text("DONIX SCOUTER PRO / "+card.name,18,a.GOLD);title.setGravity(Gravity.CENTER);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);panel.addView(title);
        ScrollView sc=new ScrollView(a);panel.addView(sc,new LinearLayout.LayoutParams(-1,0,1));LinearLayout body=a.vertical();sc.addView(body);
        final RectF region=bounds(card,rotation);
        final int[] mode={AUTO},strength={90},brightness={0},dots={2},selectedMode={AUTO};final boolean[] invert={false};
        a.label(body,"枠をドラッグして隠し文字の範囲を指定",14,a.TEAL);
        RegionView preview=new RegionView(a,oriented,region);body.addView(preview,new LinearLayout.LayoutParams(-1,a.dp(210)));
        ImageView result=new ImageView(a);result.setScaleType(ImageView.ScaleType.FIT_CENTER);result.setBackgroundColor(0xff20232a);
        TextView resultLabel=a.text("拡大プレビュー",15,a.GOLD);body.addView(resultLabel);body.addView(result,new LinearLayout.LayoutParams(-1,a.dp(165)));
        Runnable refresh=()->{
            Bitmap area=crop(oriented,region);
            // Limit work during interactive adjustment while retaining the sampled source.
            if(area.getWidth()>1200||area.getHeight()>1200){float f=1200f/Math.max(area.getWidth(),area.getHeight());area=Bitmap.createScaledBitmap(area,Math.max(1,Math.round(area.getWidth()*f)),Math.max(1,Math.round(area.getHeight()*f)),true);}
            result.setImageBitmap(filter(area,mode[0],strength[0],brightness[0],dots[0],invert[0],selectedMode));resultLabel.setText("拡大プレビュー / "+(mode[0]==AUTO?"自動候補：":"")+MODES[selectedMode[0]]+"  "+area.getWidth()+"×"+area.getHeight());preview.invalidate();
        };
        preview.changed=refresh;
        a.label(body,"解析モード",14,a.TEAL);
        Spinner modes=new Spinner(a);ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,MODES);modes.setAdapter(adapter);modes.setSelection(AUTO);body.addView(modes);
        modes.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> parent,View v,int pos,long id){mode[0]=pos;refresh.run();}
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
        });
        addSlider(a,body,"コントラスト",strength,0,100,refresh);
        addSlider(a,body,"明るさ",brightness,-100,100,refresh);
        addSlider(a,body,"粒除去の強さ",dots,0,12,refresh);
        CheckBox reverse=new CheckBox(a);reverse.setText("白黒反転");reverse.setTextColor(a.WHITE);body.addView(reverse);reverse.setOnCheckedChangeListener((v,on)->{invert[0]=on;refresh.run();});
        a.button(body,"自動候補を再解析",()->{mode[0]=AUTO;modes.setSelection(AUTO);refresh.run();});
        LinearLayout arrows=new LinearLayout(a);body.addView(arrows);
        String[] keys={"←","→","↑","↓","－","＋"};
        for(int i=0;i<keys.length;i++){final int k=i;Button b=new Button(a);b.setText(keys[i]);arrows.addView(b,new LinearLayout.LayoutParams(0,a.dp(44),1));b.setOnClickListener(v->{
            if(k<4){float dx=k==0?-.01f:k==1?.01f:0,dy=k==2?-.01f:k==3?.01f:0;region.offset(dx,dy);}
            else{float f=k==4?.9f:1.1f,cx=region.centerX(),cy=region.centerY(),w=Math.max(.03f,Math.min(1,region.width()*f)),h=Math.max(.03f,Math.min(1,region.height()*f));region.set(cx-w/2,cy-h/2,cx+w/2,cy+h/2);}
            constrain(region);refresh.run();
        });}
        a.button(body,"範囲を初期位置に戻す",()->{region.set(.21f,.03f,.79f,.18f);refresh.run();});
        a.label(body,"画像の色差を解析します。自動候補は文字の読み取り結果ではありません。粒除去を強くしすぎると文字もぼやけます。元画像の情報が失われている場合は復元できません。",12,a.MUTED);
        a.button(panel,"このカードの範囲を保存",()->{
            RectF r=rotate(region,-rotation);int ox=card.scouterX,oy=card.scouterY,ow=card.scouterW,oh=card.scouterH;
            card.scouterX=Math.round(r.left*1000);card.scouterY=Math.round(r.top*1000);card.scouterW=Math.max(1,Math.round(r.right*1000)-card.scouterX);card.scouterH=Math.max(1,Math.round(r.bottom*1000)-card.scouterY);
            if(a.cards.contains(card)&&!a.save()){card.scouterX=ox;card.scouterY=oy;card.scouterW=ow;card.scouterH=oh;return;}
            a.toast("スカウター範囲を保存しました");
        });
        a.button(panel,"カード鑑賞へ戻る",dlg::dismiss);
        refresh.run();dlg.setContentView(panel);dlg.show();if(dlg.getWindow()!=null)dlg.getWindow().setLayout(-1,-1);
    }
    static void addSlider(MainActivity a,LinearLayout body,String label,int[] value,int min,int max,Runnable refresh){
        TextView text=a.text(label+" "+value[0],14,a.TEAL);body.addView(text);
        SeekBar bar=new SeekBar(a);bar.setMax(max-min);bar.setProgress(value[0]-min);body.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int n,boolean user){value[0]=n+min;text.setText(label+" "+value[0]);}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){refresh.run();}
        });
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
