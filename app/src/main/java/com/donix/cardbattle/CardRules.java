package com.donix.cardbattle;
import java.text.Normalizer;
import java.util.regex.*;
import java.util.*;

public final class CardRules {
    static class Card {
        String id="", name="", series="虫神器", attribute="無", rarity="", number="", move1="", move2="", effect="なし", raw="";
        int hp=0, cost=0, attack1=0, attack2=0, wins=0, viewRotation=0;
    }
    static String normalize(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).replaceAll("[ \\t　]+"," ").replace("\r","\n");}
    static int integer(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
    static String match(String s,String p){Matcher m=Pattern.compile(p,Pattern.MULTILINE).matcher(s);return m.find()?m.group(1):"";}
    static boolean technique(String t){return !t.isEmpty()&&t.length()<=28&&t.matches(".*[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}].*")&&!t.matches(".*(体力|体カ|HP|ダメージ|コスト|ライフ|解説|レア|ターン|相手|自分|この虫|その虫|選び|裏返|カード|体長|分布|以下|以上|属性|への|まで|点回復|場合).*")&&!t.matches("[赤青緑黄紫白黒]");}
    static void moves(Card c,String text){
        String s=normalize(text);
        Matcher m=Pattern.compile("(?m)^\\s*([\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}ー・A-Za-z !！]{2,30}?)[ :：]*\\s*(\\d{1,6})(?=\\s|$|[SRLN])").matcher(s);
        while(m.find()){String n=m.group(1).trim();if(!technique(n)||n.equals(c.name)||n.equals(c.move1)||n.equals(c.move2))continue;int power=integer(m.group(2));if(c.move1.isEmpty()){c.move1=n;c.attack1=power;}else if(c.move2.isEmpty()){c.move2=n;c.attack2=power;}else break;}
    }
    static int hp(String s){return integer(match(normalize(s),"(?i)(?:体\\s*[力カ]|HP|ライフ)\\s*[:：]?\\s*(\\d{1,6})"));}
    static Card parse(String raw){
        Card c=new Card(); c.raw=raw; String s=normalize(raw);
        c.hp=hp(s);
        c.cost=integer(match(s,"(?:^|\\n)\\s*(\\d{1,2})(?:\\s|$)"));
        c.rarity=match(s,"(?<![A-Z])(LR|UR|SSR|SR|R|N|PR)(?![A-Z])");
        c.number=match(s,"(\\d{1,4}\\s*/\\s*\\d{1,4})").replace(" ","");
        for(String line:s.split("\\n")){
            String t=line.trim(); if(t.matches("[赤青緑黄紫白黒]"))c.attribute=t;
            String candidate=t.replaceFirst("^\\d{1,2}\\s+","");
            if(c.name.isEmpty() && technique(candidate) && candidate.matches("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}ー・A-Za-z0-9 ]{2,35}") && !candidate.matches(".*\\d$"))c.name=candidate;
        }
        moves(c,s);
        effect(c,s);
        return c;
    }
    static void effect(Card c,String s){if(s.contains("裏返")||s.contains("行動不能"))c.effect="行動不能";}
    static void mergeRegions(Card c,String title,String hpText,String tech1,String tech2,String attacks){
        String t=normalize(title).trim();
        for(String line:t.split("\\n")){String n=line.trim().replaceFirst("^\\d{1,2}\\s+","");if(technique(n)&&n.matches("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}ー・A-Za-z0-9 ]{2,35}")&&!n.matches(".*\\d$")){c.name=n;break;}}
        int h=hp(hpText);if(h==0){String v=match(normalize(hpText),"(?m)^\\s*(\\d{2,6})\\s*$");h=integer(v);}if(h>0)c.hp=h;
        Card rows=new Card();rows.name=c.name;moves(rows,tech1);moves(rows,tech2);
        Card all=new Card();all.name=c.name;moves(all,attacks);
        if(!rows.move1.isEmpty()&&!rows.move2.isEmpty()){c.move1=rows.move1;c.attack1=rows.attack1;c.move2=rows.move2;c.attack2=rows.attack2;}
        else if(!all.move1.isEmpty()&&!all.move2.isEmpty()){c.move1=all.move1;c.attack1=all.attack1;c.move2=all.move2;c.attack2=all.attack2;}
        else if(c.move1.isEmpty()){Card best=rows.move1.isEmpty()?all:rows;c.move1=best.move1;c.attack1=best.attack1;}
        else if(c.move2.isEmpty()){for(Card x:new Card[]{rows,all})if(!x.move1.isEmpty()&&!x.move1.equals(c.move1)){c.move2=x.move1;c.attack2=x.attack1;break;}}
        effect(c,attacks);
    }
    static int damage(int base,String a,String b,boolean guard){
        long d=Math.max(0,base); if((a.equals("青")&&b.equals("赤"))||(a.equals("赤")&&b.equals("緑"))||(a.equals("緑")&&b.equals("青")))d*=2;
        if(guard)d/=2;return (int)Math.min(Integer.MAX_VALUE,d);
    }
}
