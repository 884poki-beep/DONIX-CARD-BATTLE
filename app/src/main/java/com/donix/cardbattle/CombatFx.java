package com.donix.cardbattle;
import android.graphics.*;

/** Shared card-preserving cinematic and move-specific effects; no image decoding in onDraw. */
final class CombatFx {
    static final int BEAM=0,SLASH=1,MELEE=2,VOLLEY=3,FUNNEL=4,LIGHTNING=5,FLAME=6,ICE=7,WAVE=8,GRAVITY=9;
    static final String[] LABEL={"BEAM","SLASH","MELEE","VOLLEY","FUNNEL","LIGHTNING","FLAME","ICE","SHOCK WAVE","GRAVITY"};
    static final int[] COLORS={0xff56e4ff,0xff86ffdc,0xffffb260,0xffffd467,0xffb6a0ff,0xffe3e96c,0xffff713c,0xffa7eaff,0xff72efd3,0xffb98aff};
    static int type(String name){
        if(name==null)return WAVE;
        if(name.matches(".*(ファンネル|ドラグーン|ビット|オールレンジ).*"))return FUNNEL;
        if(name.matches(".*(バルカン|ミサイル|バズーカ|ロケット|閃弾|連射).*"))return VOLLEY;
        if(name.matches(".*(ソード|サーベル|斬|剣|スラッシュ|刀).*"))return SLASH;
        if(name.matches(".*(パンチ|キック|体当たり|突進|突撃|連撃|乱舞|通常攻撃).*"))return MELEE;
        if(name.matches(".*(ビーム|キャノン|ライフル|砲).*"))return BEAM;
        if(name.matches(".*(雷|電|閃光).*"))return LIGHTNING;
        if(name.matches(".*(紅蓮|烈火|炎|太陽|爆裂).*"))return FLAME;
        if(name.matches(".*(氷|白銀|凍).*"))return ICE;
        if(name.matches(".*(次元|暗黒|漆黒|月影|幻影|重力).*"))return GRAVITY;
        return WAVE;
    }
    static int sound(int type){switch(type){case BEAM:case FUNNEL:return BattleAudio.BEAM;case SLASH:return BattleAudio.SLASH;case MELEE:case VOLLEY:return BattleAudio.ATTACK;case FLAME:return BattleAudio.DESTROY;default:return BattleAudio.SPECIAL;}}
    static float clamp(float x){return Math.max(0,Math.min(1,x));}
    static float phase(float p,boolean special){return special?clamp((p-.34f)/.66f):p;}
    static void line(Canvas c,Paint p,float x,float y,float X,float Y,int color,float width){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,X,Y,p);p.setStyle(Paint.Style.FILL);}
    static void dot(Canvas c,Paint p,float x,float y,float r,int color){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,Math.max(0,r),p);}
    static void ring(Canvas c,Paint p,float x,float y,float r,int color,float w){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);c.drawCircle(x,y,Math.max(0,r),p);p.setStyle(Paint.Style.FILL);}
    static void fit(Canvas c,Paint p,Bitmap b,RectF r){if(b==null)return;float k=Math.min(r.width()/b.getWidth(),r.height()/b.getHeight());float w=b.getWidth()*k,h=b.getHeight()*k;p.setShader(null);p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);c.drawBitmap(b,null,new RectF(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2),p);}
    static void text(Canvas c,Paint p,String s,float x,float y,float size,float maxWidth,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);float w=p.measureText(s);if(w>maxWidth)p.setTextSize(size*maxWidth/w);p.setColor(color);c.drawText(s,x,y,p);}
    static void cinematic(Canvas c,Paint p,Bitmap art,Bitmap pilot,String card,String move,int type,float progress,float w,float h,boolean enemy){
        if(progress>=.34f)return;
        float q=clamp(progress/.34f),zoom=.83f+.17f*clamp(q*3),cx=w/2,cy=h*.48f;int accent=COLORS[type];
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(0xe9091421);c.drawRect(0,0,w,h,p);
        for(int i=0;i<18;i++){double angle=i*Math.PI/9+q*.22;line(c,p,cx+(float)Math.cos(angle)*w*.21f,cy+(float)Math.sin(angle)*h*.20f,cx+(float)Math.cos(angle)*w,cy+(float)Math.sin(angle)*h,0x55000000|(accent&0xffffff),1.8f);}
        ring(c,p,cx,cy,h*.30f+q*h*.025f,accent,2);
        RectF artSlot=new RectF(cx-w*.34f*zoom,cy-h*.34f*zoom,cx+w*.34f*zoom,cy+h*.34f*zoom);
        fit(c,p,art,artSlot);
        if(pilot!=null){RectF r=new RectF(w*.75f,h*.44f,w*.96f,h*.78f);p.setColor(0xea14232f);c.drawRoundRect(r,5,5,p);fit(c,p,pilot,r);}
        text(c,p,enemy?"ENEMY SPECIAL ATTACK":"SPECIAL ATTACK",cx,h*.085f,w*.052f,w*.9f,accent);
        text(c,p,card,cx,h*.85f,w*.038f,w*.91f,Color.WHITE);
        text(c,p,move,cx,h*.95f,w*.067f,w*.94f,0xffffe5a6);
    }
    static void attack(Canvas c,Paint p,int type,float sx,float sy,float tx,float ty,float q,boolean special,Bitmap source){
        q=clamp(q);float t=clamp(q*2.3f),x=sx+(tx-sx)*t,y=sy+(ty-sy)*t,boost=special?1.45f:1f;
        int col=COLORS[type],glow=0x88000000|(col&0xffffff);
        float dx=tx-sx,dy=ty-sy,len=Math.max(1,(float)Math.hypot(dx,dy)),nx=-dy/len,ny=dx/len;
        switch(type){
            case SLASH:
                for(int i=0;i<(special?3:1);i++){float f=clamp(q*3-i*.22f),o=(i-1)*15;line(c,p,tx-48+o,ty+42-30*f,tx+48+o,ty-45+15*f,glow,17*boost);line(c,p,tx-48+o,ty+42-30*f,tx+48+o,ty-45+15*f,Color.WHITE,3);}
                break;
            case MELEE:
                if(q<.56f){float r=25*boost;fit(c,p,source,new RectF(x-r,y-r,x+r,y+r));}
                for(int i=0;i<5;i++){float o=(i-2)*7;line(c,p,sx+nx*o,sy+ny*o,x+nx*o,y+ny*o,glow,2);}
                ring(c,p,tx,ty,5+q*43*boost,col,4);break;
            case VOLLEY:
                for(int i=0;i<7;i++){float z=clamp(q*2.9f-i*.12f),o=(i-3)*11;float px=sx+dx*z+nx*o*(1-z),py=sy+dy*z+ny*o*(1-z);line(c,p,px-dx*.08f,py-dy*.08f,px,py,col,3*boost);dot(c,p,px,py,4*boost,Color.WHITE);if(z>=.99f)dot(c,p,tx+nx*o*.5f,ty+ny*o*.5f,9*boost,glow);}break;
            case FUNNEL:
                for(int i=0;i<6;i++){double a=i*Math.PI/3+q*4;float ox=tx+(float)Math.cos(a)*65,oy=ty+(float)Math.sin(a)*48;float px=sx+(ox-sx)*t,py=sy+(oy-sy)*t;dot(c,p,px,py,5*boost,col);if(q>.25f)line(c,p,px,py,tx,ty,glow,4*boost);}break;
            case LIGHTNING:
                for(int i=0;i<3;i++){float ax=sx,ay=sy;for(int j=1;j<=8;j++){float z=j/8f*t,off=j==8?0:(float)Math.sin(j*2.7+i*3+q*17)*20*boost;float bx=sx+dx*z+nx*off,by=sy+dy*z+ny*off;line(c,p,ax,ay,bx,by,i==1?Color.WHITE:col,2.5f*boost);ax=bx;ay=by;}}break;
            case FLAME:
                for(int i=0;i<20;i++){double a=i*2.4;float f=clamp(q*2-i*.025f),r=8+q*22;dot(c,p,sx+dx*f+(float)Math.cos(a)*r,sy+dy*f+(float)Math.sin(a)*r,5*boost+(i%4),i%3==0?0xffffeb82:glow);}break;
            case ICE:
                for(int i=0;i<8;i++){double a=i*Math.PI/4;float r=(14+q*50)*boost,px=tx+(float)Math.cos(a)*r,py=ty+(float)Math.sin(a)*r;line(c,p,tx,ty,px,py,col,3);line(c,p,px,py,px-(float)Math.cos(a+.6)*12,py-(float)Math.sin(a+.6)*12,Color.WHITE,2);}break;
            case GRAVITY:
                for(int i=0;i<4;i++)ring(c,p,tx,ty,(12+(1-q)*55+i*10)*boost, i%2==0?col:glow,3);dot(c,p,tx,ty,12+q*14,0xc921123d);break;
            case WAVE:
                for(int i=0;i<3;i++)ring(c,p,x,y,(10+q*45+i*10)*boost,glow,3*boost);break;
            default:line(c,p,sx,sy,x,y,glow,16*boost);line(c,p,sx,sy,x,y,col,8*boost);line(c,p,sx,sy,x,y,Color.WHITE,3);
        }
        if(q>.45f){float k=(q-.45f)/.55f;for(int i=0;i<18;i++){double a=i*2.4;float r=k*(20+(i%6)*8)*boost;dot(c,p,tx+(float)Math.cos(a)*r,ty+(float)Math.sin(a)*r,(3+i%3)*(1-.6f*k),0xaaffb34d);}ring(c,p,tx,ty,k*45*boost,0x99ffe3a0,2);}
    }
}
