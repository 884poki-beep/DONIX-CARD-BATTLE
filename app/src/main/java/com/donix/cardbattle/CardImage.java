package com.donix.cardbattle;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Non-destructive removal of bright neutral padding at the outside of a card. */
final class CardImage {
    private CardImage(){}
    private static boolean blank(int c){return blank(c,false);}
    private static boolean blank(int c,boolean soft){
        int r=Color.red(c),g=Color.green(c),b=Color.blue(c);
        int min=Math.min(r,Math.min(g,b)),max=Math.max(r,Math.max(g,b));
        return Color.alpha(c)<24||(min>=(soft?218:232)&&max-min<=(soft?26:22));
    }
    private static boolean line(int[] pixels,int w,int h,int pos,boolean row,int start,int end,boolean soft){
        int length=end-start,step=Math.max(1,length/240),good=0,total=0;
        for(int i=start;i<end;i+=step){int c=row?pixels[pos*w+i]:pixels[i*w+pos];if(blank(c,soft))good++;total++;}
        return total>0&&good>=total*(soft?0.94:0.965);
    }
    private static int edge(int[] p,int w,int h,boolean row,boolean reverse,int start,int end){
        int size=row?h:w,limit=Math.max(1,size*18/100),n=0;
        while(n<limit&&line(p,w,h,reverse?size-1-n:n,row,start,end,false))n++;
        if(n==limit)return 0;
        // A short second pass catches off-white JPEG fringes, but never
        // extends deeply into a pale printed card border.
        int softLimit=Math.min(limit,n+Math.max(2,size*3/100)),m=n;
        while(m<softLimit&&line(p,w,h,reverse?size-1-m:m,row,start,end,true))m++;
        return m==softLimit?n:m;
    }
    static Bitmap trim(Bitmap source){
        if(source==null||source.getWidth()<30||source.getHeight()<30)return source;
        int w=source.getWidth(),h=source.getHeight();
        int[] p=new int[w*h];source.getPixels(p,0,w,0,0,w,h);
        // Ignore the outermost corners when deciding whether a whole edge is white.
        int l=edge(p,w,h,false,false,h/12,h-h/12);
        int r=edge(p,w,h,false,true,h/12,h-h/12);
        int t=edge(p,w,h,true,false,w/12,w-w/12);
        int b=edge(p,w,h,true,true,w/12,w-w/12);
        int cw=w-l-r,ch=h-t-b;
        Bitmap result=(l+r+t+b==0)?source:Bitmap.createBitmap(source,l,t,cw,ch);
        // Rounded cards can leave small white triangles after rectangular trimming.
        // Only clear edge-connected neutral pixels in tiny corner regions when the
        // diagonal inside the corner is clearly colored/dark.
        int radius=Math.max(1,Math.min(cw,ch)*5/100);
        if(radius<3)return result;
        Bitmap mutable=null;
        for(int corner=0;corner<4;corner++){
            boolean right=(corner&1)!=0,bottom=(corner&2)!=0;
            int sx=right?cw-1:0,sy=bottom?ch-1:0,dx=right?-1:1,dy=bottom?-1:1;
            if(!blank(result.getPixel(sx,sy))||blank(result.getPixel(sx+dx*radius,sy+dy*radius)))continue;
            if(blank(result.getPixel(sx+dx*radius,sy))||blank(result.getPixel(sx,sy+dy*radius)))continue;
            boolean[] seen=new boolean[radius*radius];int[] queue=new int[radius*radius];int head=0,tail=1;queue[0]=0;seen[0]=true;
            while(head<tail){int k=queue[head++],x=k%radius,y=k/radius;
                if(!blank(result.getPixel(sx+dx*x,sy+dy*y)))continue;
                if(mutable==null)mutable=result.copy(Bitmap.Config.ARGB_8888,true);
                if(mutable==null)return result;
                mutable.setPixel(sx+dx*x,sy+dy*y,Color.TRANSPARENT);
                if(x>0&&!seen[k-1]){seen[k-1]=true;queue[tail++]=k-1;}
                if(x+1<radius&&!seen[k+1]){seen[k+1]=true;queue[tail++]=k+1;}
                if(y>0&&!seen[k-radius]){seen[k-radius]=true;queue[tail++]=k-radius;}
                if(y+1<radius&&!seen[k+radius]){seen[k+radius]=true;queue[tail++]=k+radius;}
            }
        }
        return mutable==null?result:mutable;
    }
}
