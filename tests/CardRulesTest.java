package com.donix.cardbattle;
public class CardRulesTest {
 public static void main(String[] args) {
  CardRules.Card c=CardRules.parse("4\nカブトムシ\n体力\n800\n青\n赤へのダメージ\n×2\nツノ突進 500\nすくい投げ 0\n相手の虫を1つ選び、ターン終了時まで裏返す。\nSR\n40/130");
  if(!c.name.equals("カブトムシ")||c.hp!=800||c.cost!=4||!c.attribute.equals("青")||!c.move1.equals("ツノ突進")||c.attack1!=500||!c.move2.equals("すくい投げ")||c.attack2!=0||!c.effect.equals("行動不能")||!c.rarity.equals("SR")||!c.number.equals("40/130"))throw new AssertionError("Card parser");
  if(CardRules.damage(500,"青","赤",false)!=1000||CardRules.damage(500,"青","赤",true)!=500||CardRules.damage(500,"赤","青",false)!=500)throw new AssertionError("Damage");
  if(CardRules.parse("HP １２００").hp!=1200)throw new AssertionError("Fullwidth HP");
  System.out.println("PASS: parser, type damage, guard, fullwidth digits");
 }
}
