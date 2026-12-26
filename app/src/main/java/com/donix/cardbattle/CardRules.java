package com.donix.cardbattle;
import java.text.Normalizer;
import java.util.regex.*;
import java.util.*;

public final class CardRules {
    static class Card {
        String id="", name="", series="虫神器", attribute="無", rarity="", number="", move1="", move2="", effect="なし", raw="", skillTheme="";
        int hp=0, cost=0, attack1=0, attack2=0, wins=0, viewRotation=0;
        int mobileType=0;
        int scouterX=0, scouterY=0, scouterW=0, scouterH=0;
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
    private static final String[] GENERATED_MOVES={"スピードアタック","パワーストライク","連続攻撃","突進","衝撃波","旋風撃","稲妻撃","ブレイクアタック","クロスブロー","ファイナルバースト","閃光撃","疾風斬","強襲","エネルギーショット","ソニックブロー","メテオクラッシュ","烈風撃","カウンターブロー","スパークショット","バーストインパクト","流星撃","スラッシュ","スマッシュ","パワーウェーブ"};
    static int randomHp(Random random){return 600+100*random.nextInt(7);}
    static int randomPower(Random random,boolean second){return (second?200:100)+100*random.nextInt(5);}
    private static final String[] GUNDAM_MOVES={"バルカン","ビームソード","ビームキャノン","キャノン","ファンネル","体当たり","キック","パンチ"};
    static String randomMove(Random random,String other){return randomMove(random,other,"",Collections.emptyList(),null);}
    static String randomMove(Random random,String other,String series,List<Card> existing,Card self){
        ArrayList<String> candidates=new ArrayList<>(Arrays.asList(GENERATED_MOVES));
        String album=normalize(series==null?"":series);
        if(album.contains("ガンダム"))candidates.addAll(Arrays.asList(GUNDAM_MOVES));
        HashMap<String,Integer> used=new HashMap<>();
        for(Card c:existing){
            if(c==self||(self!=null&&!self.id.isEmpty()&&self.id.equals(c.id))||!album.equals(normalize(c.series)))continue;
            if(!c.move1.isEmpty())used.put(c.move1,used.containsKey(c.move1)?used.get(c.move1)+1:1);
            if(!c.move2.isEmpty())used.put(c.move2,used.containsKey(c.move2)?used.get(c.move2)+1:1);
        }
        ArrayList<String> leastUsed=new ArrayList<>();int minimum=Integer.MAX_VALUE;
        for(String n:candidates){
            if(n.equals(other))continue;int count=used.containsKey(n)?used.get(n):0;
            if(count<minimum){minimum=count;leastUsed.clear();}
            if(count==minimum)leastUsed.add(n);
        }
        return leastUsed.get(random.nextInt(leastUsed.size()));
    }
    static void fillMissing(Card c,Random random,boolean missingPower1,boolean missingPower2,boolean generateSecond){
        fillMissing(c,random,missingPower1,missingPower2,generateSecond,Collections.emptyList());
    }
    static void fillMissing(Card c,Random random,boolean missingPower1,boolean missingPower2,boolean generateSecond,List<Card> existing){
        if(c.hp==0)c.hp=randomHp(random);
        if(c.move1.trim().isEmpty())c.move1=randomMove(random,c.move2,c.series,existing,c);
        if(missingPower1)c.attack1=randomPower(random,false);
        if(generateSecond||!c.move2.trim().isEmpty()||c.attack2>0){
            if(c.move2.trim().isEmpty())c.move2=randomMove(random,c.move1,c.series,existing,c);
            if(missingPower2)c.attack2=randomPower(random,true);
        }
    }
    static void fillImported(Card c,Random random){fillImported(c,random,Collections.emptyList());}
    static void fillImported(Card c,Random random,List<Card> existing){
        boolean noFirst=c.move1.trim().isEmpty(),noSecond=c.move2.trim().isEmpty();
        fillMissing(c,random,noFirst&&c.attack1==0,noSecond&&c.attack2==0,noFirst&&noSecond,existing);
    }
    static int damage(int base,String a,String b,boolean guard){
        long d=Math.max(0,base); if((a.equals("青")&&b.equals("赤"))||(a.equals("赤")&&b.equals("緑"))||(a.equals("緑")&&b.equals("青")))d*=2;
        if(guard)d/=2;return (int)Math.min(Integer.MAX_VALUE,d);
    }
}
