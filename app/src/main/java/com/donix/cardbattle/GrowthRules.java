package com.donix.cardbattle;

import java.util.*;
import com.donix.cardbattle.CardRules.Card;

/** Uniform battle stats and reproducible, non-repeating learned skills. */
final class GrowthRules {
    static final int BASE_HP=1000, BASE_ATTACK=250;
    static final int FIRST_SKILL_LEVEL=5, LEVEL_STEP=5;
    private static final String[] PREFIX={"紅蓮","蒼天","漆黒","閃光","雷鳴","疾風","流星","幻影","烈火","氷結","大地","天空","暗黒","白銀","黄金","龍神","月影","太陽","星雲","次元"};
    private static final String[] SUFFIX={"撃","斬","連撃","波動","衝撃","爆裂","旋風","突撃","乱舞","破砕","閃弾","砲","嵐","陣","奥義"};
    private static final String[] GUNDAM={"バルカン","ビームソード","ビームキャノン","キャノン","ファンネル","体当たり","キック","パンチ"};
    static void init(Card c){
        if(c.skillTheme.isEmpty())c.skillTheme=CardRules.normalize(c.series).contains("ガンダム")?"gundam":"normal";
        c.hp=BASE_HP;c.attack1=BASE_ATTACK;c.attack2=0;c.cost=0;c.move1="通常攻撃";c.move2="";c.effect="なし";c.attribute="無";
    }
    static ArrayList<String> learned(Card c,int level){
        ArrayList<String> pool=new ArrayList<>(308);
        for(String x:PREFIX)for(String y:SUFFIX)pool.add(x+y);
        long seed=0xcbf29ce484222325L;for(int i=0;i<c.id.length();i++){seed^=c.id.charAt(i);seed*=0x100000001b3L;}
        Random random=new Random(seed);Collections.shuffle(pool,random);
        if("gundam".equals(c.skillTheme)){
            ArrayList<String> themed=new ArrayList<>(Arrays.asList(GUNDAM));Collections.shuffle(themed,random);
            for(int i=0;i<themed.size();i++)pool.add(i*2,themed.get(i));
        }
        int count=Math.max(0,Math.min(20,level/LEVEL_STEP));
        return new ArrayList<>(pool.subList(0,count));
    }
}
