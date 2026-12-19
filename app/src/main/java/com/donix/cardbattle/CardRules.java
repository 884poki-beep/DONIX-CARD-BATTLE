package com.donix.cardbattle;
import java.text.Normalizer;
import java.util.regex.*;
import java.util.*;

public final class CardRules {
    static class Card {
        String id="", name="", series="虫神器", attribute="無", rarity="", number="", move1="", move2="", effect="なし", raw="";
        int hp=0, cost=0, attack1=0, attack2=0, wins=0;
    }
    static String normalize(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).replaceAll("[ \\t　]+"," ");}
    static int integer(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
    static String match(String s,String p){Matcher m=Pattern.compile(p,Pattern.MULTILINE).matcher(s);return m.find()?m.group(1):"";}
    static Card parse(String raw){
        Card c=new Card(); c.raw=raw; String s=normalize(raw);
        c.hp=integer(match(s,"(?:体\\s*力|HP|ライフ)\\s*[:：]?\\s*(\\d{1,6})"));
        c.cost=integer(match(s,"(?:^|\\n)\\s*(\\d{1,2})(?:\\s|$)"));
        c.rarity=match(s,"(?<![A-Z])(LR|UR|SSR|SR|R|N|PR)(?![A-Z])");
        c.number=match(s,"(\\d{1,4}/\\d{1,4})");
        for(String line:s.split("\\n")){
            String t=line.trim(); if(t.matches("[赤青緑黄紫白黒]"))c.attribute=t;
            if(c.name.isEmpty() && t.matches("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}ー・A-Za-z0-9 ]{2,35}") && !t.matches(".*(体力|ダメージ|レア|解説|MUSHI|HP|コスト|赤への|青への|緑への).*") && !t.matches("[0-9 ]+|[A-Z]{1,4}"))c.name=t;
            Matcher m=Pattern.compile("^([\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}ー・A-Za-z][\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}ー・A-Za-z ]{1,30})\\s+(\\d{1,6})$").matcher(t);
            if(m.matches()&&!m.group(1).matches(".*(体力|HP|ダメージ|コスト|ライフ).*")){
                if(c.move1.isEmpty()){c.move1=m.group(1).trim();c.attack1=integer(m.group(2));}
                else if(c.move2.isEmpty()){c.move2=m.group(1).trim();c.attack2=integer(m.group(2));}
            }
        }
        if(s.contains("裏返")||s.contains("行動不能"))c.effect="行動不能";
        if(c.name.isEmpty() && s.contains("カブトムシ"))c.name="カブトムシ";
        return c;
    }
    static int damage(int base,String a,String b,boolean guard){
        long d=Math.max(0,base); if((a.equals("青")&&b.equals("赤"))||(a.equals("赤")&&b.equals("緑"))||(a.equals("緑")&&b.equals("青")))d*=2;
        if(guard)d/=2;return (int)Math.min(Integer.MAX_VALUE,d);
    }
}
