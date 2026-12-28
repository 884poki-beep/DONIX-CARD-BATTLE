package com.donix.cardbattle;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.io.InputStream;

/** Resolution-independent game UI. Optional full-resolution brand assets can be bundled in assets/. */
final class DonixTheme {
    static final int NAVY=0xff041323,CYAN=0xff63e8fa,GOLD=0xfff1cc77,WHITE=0xfff2f7ff;
    static final int GACHA=0,BOOK=1,CARDS=2,SWORD=3,MECH=4,VS=5,TOWER=6,GROW=7,BACKUP=8,RESET=9,IMAGE=10,SOUND=11,MUSIC=12,SEARCH=13;
    static Bitmap asset(Context c,String name){
        try(InputStream in=c.getAssets().open(name)){return BitmapFactory.decodeStream(in);}
        catch(Exception ignored){return null;}
    }
    static void line(Canvas c,Paint p,float x,float y,float xx,float yy,int color,float width){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,p);p.setStyle(Paint.Style.FILL);}
    static Path polygon(float... points){Path path=new Path();path.moveTo(points[0],points[1]);for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);path.close();return path;}
    static void shape(Canvas c,Paint p,Path path,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawPath(path,p);}
    static void outline(Canvas c,Paint p,Path path,int color,float width){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);}
    static void box(Canvas c,Paint p,float l,float t,float r,float b,float round,int col,boolean stroke){p.setShader(null);p.setColor(col);p.setStyle(stroke?Paint.Style.STROKE:Paint.Style.FILL);p.setStrokeWidth(2);c.drawRoundRect(new RectF(l,t,r,b),round,round,p);p.setStyle(Paint.Style.FILL);}
    static void circle(Canvas c,Paint p,float x,float y,float r,int col,boolean stroke){p.setShader(null);p.setColor(col);p.setStyle(stroke?Paint.Style.STROKE:Paint.Style.FILL);p.setStrokeWidth(2);c.drawCircle(x,y,r,p);p.setStyle(Paint.Style.FILL);}
    static void label(Canvas c,Paint p,String text,float x,float y,float size,int col,float max){
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);float measured=p.measureText(text);if(measured>max)p.setTextSize(size*max/measured);p.setColor(col);c.drawText(text,x,y,p);
    }
    static void logo(Canvas c,Paint p,float x,float y,float size){
        c.save();c.translate(x,y);c.scale(size/108,size/108);
        Path back=polygon(16,25,63,12,78,74,32,87);shape(c,p,back,0xff172e45);outline(c,p,back,GOLD,4);
        Path front=polygon(42,25,91,35,77,96,28,85);shape(c,p,front,0xff062036);outline(c,p,front,CYAN,4.5f);
        Path bolt=polygon(66,38,48,63,61,63,51,83,77,54,64,54);p.setShader(new LinearGradient(45,37,75,83,new int[]{0xfffff2bb,0xffe9a525},null,Shader.TileMode.CLAMP));p.setStyle(Paint.Style.FILL);c.drawPath(bolt,p);p.setShader(null);c.restore();
    }
    static void mech(Canvas c,Paint p){
        shape(c,p,polygon(10,18,22,8,33,15,46,8,54,19,48,45,32,56,17,45),0xff274867);
        shape(c,p,polygon(10,18,4,2,26,17,32,5,38,17,60,2,54,18,45,27,19,27),0xff91c3e7);
        shape(c,p,polygon(16,26,31,23,48,26,44,35,20,35),0xff051827);
        shape(c,p,polygon(19,28,30,30,30,34,21,32),CYAN);shape(c,p,polygon(34,30,45,28,43,32,34,34),CYAN);
        shape(c,p,polygon(21,38,32,34,43,38,40,50,32,55,24,50),0xff9db8d1);
        line(c,p,32,37,32,49,0xff294865,2);
    }
    static final class MenuFrame extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final boolean active;
        MenuFrame(boolean active){this.active=active;}
        @Override public void draw(Canvas canvas){
            Rect b=getBounds();float w=b.width(),h=b.height();if(w<10||h<10)return;float bevel=Math.min(h*.19f,14f*getDensity());canvas.save();canvas.translate(b.left,b.top);
            Path panel=polygon(1,bevel,bevel,1,w-bevel,1,w-1,bevel,w-1,h-bevel,w-bevel,h-1,bevel,h-1,1,h-bevel);
            p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,0,0,h,active?new int[]{0xff256078,0xff174358,0xff082238}:new int[]{0xf51c4057,0xf5082338,0xf5031628},null,Shader.TileMode.CLAMP));canvas.drawPath(panel,p);p.setShader(null);
            canvas.save();canvas.clipPath(panel);
            float icon=Math.min(w*.19f,h*1.04f);shape(canvas,p,polygon(0,0,icon+h*.15f,0,icon-h*.12f,h,0,h),0x55217496);
            for(int i=0;i<4;i++){float x=w*.78f+i*h*.14f;line(canvas,p,x,h,x+h*.34f,h*.63f,0x33278db4,1);}
            line(canvas,p,icon+h*.15f,3,icon-h*.12f,h-3,GOLD,2.3f*getDensity());
            line(canvas,p,bevel+2,2,w-bevel-3,2,0x99e4faff,1.2f*getDensity());
            canvas.restore();outline(canvas,p,panel,active?0xffc5ffff:0xff429ab5,1.15f*getDensity());
            line(canvas,p,2,bevel,bevel,2,GOLD,2*getDensity());line(canvas,p,w-bevel,h-2,w-2,h-bevel,GOLD,2*getDensity());
            line(canvas,p,bevel+3,h-2,w-bevel-4,h-2,0xff49cce2,1.3f*getDensity());
            canvas.restore();
        }
        float getDensity(){return android.content.res.Resources.getSystem().getDisplayMetrics().density;}
        @Override public void setAlpha(int a){}@Override public void setColorFilter(ColorFilter f){}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    static final class Icon extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final int kind;
        Icon(Context c,int kind){super(c);this.kind=kind;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){float k=Math.min(getWidth(),getHeight())/72f;c.save();c.translate((getWidth()-64*k)/2,(getHeight()-64*k)/2);c.scale(k,k);int a=CYAN,b=GOLD;
            switch(kind){
            case GACHA:circle(c,p,32,32,23,0xff164b69,false);c.save();c.clipRect(6,32,58,59);circle(c,p,32,32,23,0xffb88b3d,false);c.restore();circle(c,p,32,32,23,a,true);line(c,p,11,32,53,32,b,3);circle(c,p,32,32,5,WHITE,false);circle(c,p,24,20,5,0x99ffffff,false);break;
            case BOOK:shape(c,p,polygon(7,14,28,17,32,22,36,17,57,14,57,49,36,52,32,56,28,52,7,49),0xff163b57);outline(c,p,polygon(7,14,28,17,32,22,36,17,57,14,57,49,36,52,32,56,28,52,7,49),a,2);line(c,p,32,23,32,53,b,2);for(int i=0;i<4;i++){line(c,p,12,24+i*6,25,27+i*6,a,1.5f);line(c,p,39,27+i*6,52,24+i*6,a,1.5f);}break;
            case CARDS:case VS:case GROW:case SEARCH:
                c.save();c.rotate(-12,27,32);box(c,p,10,10,42,54,4,0xff173c59,false);box(c,p,10,10,42,54,4,b,true);c.restore();
                c.save();c.rotate(8,36,33);box(c,p,23,12,54,57,4,0xff102b42,false);box(c,p,23,12,54,57,4,a,true);c.restore();
                if(kind==VS)label(c,p,"VS",39,39,18,b,29);
                if(kind==GROW){shape(c,p,polygon(43,29,55,16,67,29,60,29,60,51,50,51,50,29),b);}
                if(kind==SEARCH){circle(c,p,44,39,13,0xff0d2942,false);circle(c,p,44,39,13,a,true);line(c,p,53,49,63,59,a,5);}break;
            case SWORD:for(int i=0;i<2;i++){c.save();if(i==1){c.translate(64,0);c.scale(-1,1);}shape(c,p,polygon(10,9,20,13,50,46,45,51,13,20),a);line(c,p,35,48,49,34,b,4);line(c,p,44,45,54,55,WHITE,5);c.restore();}break;
            case MECH:mech(c,p);break;
            case TOWER:for(int i=0;i<4;i++){float z=12+i*5;box(c,p,32-z,9+i*12,32+z,19+i*12,2,0xff173c59,false);box(c,p,32-z,9+i*12,32+z,19+i*12,2,a,true);line(c,p,27,14+i*12,37,14+i*12,b,2);}break;
            case BACKUP:circle(c,p,21,33,12,a,true);circle(c,p,34,23,16,a,true);circle(c,p,49,34,11,a,true);box(c,p,10,30,58,45,8,0xff183d56,false);line(c,p,12,45,54,45,a,2);line(c,p,26,52,26,28,b,3);line(c,p,19,35,26,28,b,3);line(c,p,26,28,33,35,b,3);line(c,p,42,29,42,54,a,3);line(c,p,35,47,42,54,a,3);line(c,p,42,54,49,47,a,3);break;
            case RESET:circle(c,p,32,32,22,a,true);for(int i=0;i<8;i++){double t=i*Math.PI/4;line(c,p,32+(float)Math.cos(t)*21,32+(float)Math.sin(t)*21,32+(float)Math.cos(t)*27,32+(float)Math.sin(t)*27,a,6);}circle(c,p,32,32,10,b,true);break;
            case IMAGE:box(c,p,7,12,57,52,4,a,true);circle(c,p,44,22,5,b,false);shape(c,p,polygon(11,47,26,29,36,40,44,33,54,47),a);break;
            case SOUND:shape(c,p,polygon(8,25,20,25,34,13,34,51,20,39,8,39),a);p.setColor(b);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawArc(new RectF(21,12,61,52),-55,110,false,p);c.drawArc(new RectF(26,20,53,44),-55,110,false,p);p.setStyle(Paint.Style.FILL);break;
            case MUSIC:circle(c,p,18,47,9,a,false);circle(c,p,44,40,9,a,false);line(c,p,26,45,26,13,a,5);line(c,p,52,38,52,7,a,5);line(c,p,26,13,52,7,b,6);break;
            }
            c.restore();
        }
    }
    static void menu(MainActivity a,LinearLayout parent,int icon,String title,String subtitle,Runnable action){
        LinearLayout row=new LinearLayout(a);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(a.dp(7),a.dp(5),a.dp(8),a.dp(5));row.setMinimumHeight(a.dp(subtitle==null?54:70));
        StateListDrawable states=new StateListDrawable();states.addState(new int[]{android.R.attr.state_pressed},new MenuFrame(true));states.addState(new int[]{android.R.attr.state_focused},new MenuFrame(true));states.addState(new int[]{},new MenuFrame(false));row.setBackground(states);
        row.addView(new Icon(a,icon),new LinearLayout.LayoutParams(a.dp(45),a.dp(42)));
        LinearLayout texts=a.vertical();texts.setPadding(a.dp(13),a.dp(1),a.dp(2),a.dp(1));row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
        TextView t=new TextView(a);t.setText(title);t.setTextColor(WHITE);t.setTextSize(16);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setMaxLines(Integer.MAX_VALUE);t.setHorizontallyScrolling(false);texts.addView(t,new LinearLayout.LayoutParams(-1,-2));
        if(subtitle!=null){TextView s=new TextView(a);s.setText(subtitle);s.setTextColor(0xffb6e8f2);s.setTextSize(13);s.setMaxLines(Integer.MAX_VALUE);s.setHorizontallyScrolling(false);texts.addView(s,new LinearLayout.LayoutParams(-1,-2));}
        TextView arrow=new TextView(a);arrow.setText("»");arrow.setTextSize(29);arrow.setTextColor(CYAN);arrow.setGravity(Gravity.CENTER);row.addView(arrow,new LinearLayout.LayoutParams(a.dp(27),-2));arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,a.dp(3),0,a.dp(3));parent.addView(row,lp);row.setFocusable(true);row.setClickable(true);row.setContentDescription(title+(subtitle==null?"":" "+subtitle));row.setOnClickListener(v->action.run());
    }
    static final class Header extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final String count,points;final Bitmap art;
        Header(MainActivity a){super(a);count="COLLECTION  •  "+a.cards.size()+" 枚登録";points="POINTS  "+a.gacha.points()+" P";art=asset(a,"donix_header.jpg");setContentDescription("DONIX CARD BATTLE "+count+" "+points);}
        @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();if(w==0||h==0)return;c.save();c.scale(w/500f,h/112f);
            p.setShader(new LinearGradient(0,0,500,112,new int[]{0xff06243c,0xff041220,0xff15384e},null,Shader.TileMode.CLAMP));c.drawRect(0,0,500,112,p);p.setShader(null);
            if(art!=null){float k=Math.max(160f/art.getWidth(),112f/art.getHeight());float bw=art.getWidth()*k,bh=art.getHeight()*k;c.save();c.clipRect(339,0,500,112);p.setColor(Color.WHITE);c.drawBitmap(art,null,new RectF(419-bw/2,56-bh/2,419+bw/2,56+bh/2),p);c.restore();}
            else {c.save();c.translate(363,3);c.scale(1.9f,1.9f);mech(c,p);c.restore();}
            p.setShader(new LinearGradient(310,0,420,0,new int[]{0xff051928,0x00051928},null,Shader.TileMode.CLAMP));c.drawRect(310,0,420,112,p);p.setShader(null);
            label(c,p,"DONIX / CARD BATTLE",177,34,31,GOLD,335);line(c,p,14,44,335,44,GOLD,1.3f);
            label(c,p,count,177,68,21,CYAN,331);label(c,p,points,177,92,17,WHITE,330);
            line(c,p,1,1,500,1,CYAN,2);line(c,p,1,110,500,110,CYAN,2);line(c,p,2,110,20,91,GOLD,3);line(c,p,479,110,499,91,GOLD,3);c.restore();
        }
    }
    static final class Splash extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);final Bitmap image;
        Splash(Context c){super(c);image=asset(c,"donix_splash.jpg");setContentDescription("DONIX CARD BATTLE 起動中");}
        @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();if(w==0||h==0)return;c.drawColor(NAVY);
            if(image!=null){float k=Math.min(w/image.getWidth(),h/image.getHeight());float bw=image.getWidth()*k,bh=image.getHeight()*k;p.setColor(Color.WHITE);c.drawBitmap(image,null,new RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),p);return;}
            float scale=Math.min(w/400,h/720);c.save();c.translate((w-400*scale)/2,(h-720*scale)/2);c.scale(scale,scale);
            p.setShader(new RadialGradient(200,310,330,new int[]{0xff0e3c58,0xff041321},null,Shader.TileMode.CLAMP));c.drawRect(0,0,400,720,p);p.setShader(null);
            for(int i=0;i<4;i++)circle(c,p,200,265,111+i*15,0x6652c5e9,true);
            for(int i=0;i<48;i++){double t=i*Math.PI/24;float x=(float)Math.cos(t),y=(float)Math.sin(t);line(c,p,200+134*x,265+134*y,200+(i%4==0?145:139)*x,265+(i%4==0?145:139)*y,i%4==0?GOLD:0xff296a89,1.2f);}
            logo(c,p,102,160,196);label(c,p,"DONIX",200,470,87,GOLD,330);label(c,p,"C A R D   B A T T L E",200,507,24,CYAN,340);
            line(c,p,25,517,100,517,GOLD,2);line(c,p,300,517,375,517,GOLD,2);
            for(int i=0;i<3;i++)circle(c,p,184+i*16,590,3,CYAN,false);
            label(c,p,"SYSTEM INITIALIZING",200,622,12,0xff8db9ca,300);line(c,p,24,28,130,28,CYAN,2);line(c,p,24,28,5,47,GOLD,2);line(c,p,270,692,376,692,CYAN,2);line(c,p,376,692,395,673,GOLD,2);c.restore();
        }
    }
}
