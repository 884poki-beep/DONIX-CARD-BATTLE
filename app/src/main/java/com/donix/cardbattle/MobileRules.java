package com.donix.cardbattle;
import java.util.Locale;
import com.donix.cardbattle.CardRules.Card;

/** Conservative name/OCR classifier. Unknown cards remain unclassified. */
final class MobileRules {
    static final int AUTO=0,MECH=1,PILOT=2,OTHER=3;
    static final String[] LABELS={"自動判定","機体","パイロット","その他"};
    private static final String[] PILOTS={
        "アムロ","シャア","カミーユ","ジュドー","ハマーン","シロッコ","クワトロ","セイラ","ブライト","フラウ","カイシデン","ハヤト","ランバラル","ガルマ","ドズル","ギレン","キシリア","マクベ","デニム","ジーン","スレンダー","クラウン","ララァ","アナベルガトー","コウウラキ","シローアマダ","アイナサハリン","バーナードワイズマン","クリスチーナ","クリス","ノリス","サンダース","カレン","エマシーン","レコア","フォウ","ロザミア","ジェリド","ヤザン","カツコバヤシ","ライラ","マウアー","アポリー","ロベルト","ルールカ","エルピープル","プルツー","グレミー","マシュマー","キャラストーン","ギュネイ","クェス","チェーン","ケーラ","ハサウェイ","シーブック","セシリー","ザビーネ","ウッソ","シャクティ","クロノクル","カテジナ","ドモン","レイン","東方不敗","マスターアジア","チボデー","サイサイシー","ジョルジュ","アルゴ","シュバルツ","アレンビー","ヒイロ","デュオ","トロワ","カトル","張五飛","ゼクス","トレーズ","リリーナ","ノイン","ガロード","ティファ","ジャミル","シャギア","オルバ","ロラン","ディアナ","キエル","ギムギンガナム","キラヤマト","アスラン","シンアスカ","ラクス","カガリ","ルナマリア","メイリン","ディアッカ","イザーク","ニコル","ムウ","ラウルクルーゼ","ステラ","レイザバレル","スティング","アウル","オルガサブナック","クロト","シャニ","刹那","ロックオン","アレルヤ","ティエリア","グラハム","ミスターブシドー","ソーマ","セルゲイ","パトリック","リボンズ","バナージ","ミネバ","オードリー","フルフロンタル","マリーダ","リディ","アンジェロ","フリット","アセム","キオ","ゼハート","三日月","オルガイツカ","昭弘","シノ","マクギリス","ガエリオ","ジュリエッタ","スレッタ","ミオリネ","グエル","エラン","シャディク","チュチュ","ソフィ","ノレア","イオフレミング","ダリルローレンツ","ククルスドアン",
        "AMURORAY","CHARAZNABLE","KAMILLEBIDAN","JUDAUASHTA","KIRAYAMATO","ATHRUNZALA","SHINNASUKA","MIKAZUKIAUGUS","DEARKAELSman","DEARKAELSMAN","YISTAKJULE","YZAKJULE","GARODRAN","HEEROYUY","DUOMAXWELL","BANAGHERLINKS","SULETTAMERCURY","GILDORASANT","GILBOASANT"};
    private static final String[] MECHS={
        "ガンダム","ザク","グフ","ドム","ゲルググ","ジオング","ゴッグ","ズゴック","アッガイ","ゾック","ジュアッグ","アッグ","ギャン","ガンタンク","ガンキャノン","ジム","サザビー","キュベレイ","百式","リックディアス","メタス","ハイザック","マラサイ","ガブスレイ","メッサーラ","ハンブラビ","アッシマー","バウンドドック","パラスアテネ","ボリノークサマーン","ジオ","バウ","ドーベンウルフ","ゲーマルク","クィンマンサ","ズサ","ガザ","ジャムルフィン","ジェガン","ギラドーガ","ヤクトドーガ","リガズィ","ネモ","ユニコーン","バンシィ","シナンジュ","クシャトリヤ","デルタプラス","リゼル","ギラズール","ローゼンズール","ジェスタ","フェネクス","ペーネロペー","メッサー","F91","クロスボーン","ビギナギナ","ベルガ","デナン","ゾロ","シャッコー","リグコンティオ","ゴトラタン","ゲドラフ","ゾロアット","ウイング","トールギス","リーオー","エアリーズ","ヴァイエイト","メリクリウス","デスサイズ","ヘビーアームズ","サンドロック","アルトロン","ターンエー","ターンX","ウォドム","スモー","カプル","バルバトス","グシオン","フラウロス","バエル","キマリス","グレイズ","レギンレイズ","ヴィダール","エアリアル","ダリルバルデ","ファラクト","ディランザ","デミトレーナー","ルブリス","キャリバーン","シュバルゼッテ","デスティニー","インパルス","ストライク","フリーダム","ジャスティス","デュエル","バスター","ブリッツ","イージス","プロヴィデンス","レジェンド","アカツキ","ムラサメ","ジン","ゲイツ","バクゥ","ラゴゥ","シグー","ザウート","ウィンダム","エクシア","デュナメス","キュリオス","ヴァーチェ","ケルディム","アリオス","セラヴィー","ダブルオー","クアンタ","スサノオ","フラッグ","ティエレン","ジンクス","アルケー","リボーンズ","AGE1","AGE2","AGE3","AGEFX","GUNDAM","ZAKU","GOUF","DOM","GELGOOG","GM","SAZABI","QUBELEY","BARBATOS","AERIAL","STRIKE","FREEDOM","JUSTICE","UNICORN","SINANJU","GUNCANNON","GUNTANK","JEGAN"};
    private static final java.util.regex.Pattern KEY_SEPARATORS=java.util.regex.Pattern.compile("[\\s・･·.．\\-‐ー―_：:（）()]+");
    private static final java.util.regex.Pattern NORMAL_SPACES=java.util.regex.Pattern.compile("[ \\t　]+");
    private static final java.util.regex.Pattern EQUIPMENT=java.util.regex.Pattern.compile(".*(ビームライフル|ビームサーベル|ビームソード|シールド|サポートカード|武器カード|装備カード).*");
    private static final java.util.regex.Pattern MODEL=java.util.regex.Pattern.compile(".*(?:RX|MS|MSM|RGM|ZGMF|GAT|ASW|GN|XXXG|OZ|AMX|RMS|YMS)[0-9].*");
    private static final java.util.regex.Pattern RAW_MECH=java.util.regex.Pattern.compile("(?s).*(?:^|\\n)\\s*(MOBILE SUIT|モビルスーツ|機体カード|MS CARD)\\s*(?:\\n|$).*");
    private static final java.util.regex.Pattern RAW_PILOT=java.util.regex.Pattern.compile("(?s).*(?:^|\\n)\\s*(PILOT|パイロット|パイロットカード|PL CARD)\\s*(?:\\n|$).*");
    private static final String[] MECH_KEYS=normalizedKeys(MECHS),PILOT_KEYS=normalizedKeys(PILOTS);
    private static final String[] SHORT_NAMES={"ザク","ジム","グフ","ドム","ジオ","バウ","ネモ","ジン","GM","DOM","GOUF","ZAKU"};
    private static String normalized(String s){return NORMAL_SPACES.matcher(java.text.Normalizer.normalize(s==null?"":s,java.text.Normalizer.Form.NFKC)).replaceAll(" ").replace("\r","\n");}
    static String key(String s){return KEY_SEPARATORS.matcher(normalized(s).toUpperCase(Locale.ROOT)).replaceAll("");}
    private static String[] normalizedKeys(String[] source){String[] keys=new String[source.length];for(int i=0;i<source.length;i++)keys[i]=key(source[i]);return keys;}
    static boolean has(String name,String[] keys){for(String k:keys){if(k.length()<3){if(name.equals(k))return true;}else if(name.contains(k))return true;}return false;}
    static int type(Card c){
        if(c.mobileType>=MECH&&c.mobileType<=OTHER)return c.mobileType;
        String name=key(c.name),album=key(c.series);
        boolean gundam=album.contains("ガンダム")||album.contains("GUNDAM")||album.contains("アーセナルベース")||album.contains("トライエイジ")||"gundam".equals(c.skillTheme);
        if(name.isEmpty())return OTHER;
        if(EQUIPMENT.matcher(name).matches()&&!name.contains("ガンダム"))return OTHER;
        boolean mech=has(name,MECH_KEYS)||MODEL.matcher(name).matches();
        boolean pilot=has(name,PILOT_KEYS);
        if(gundam){
            for(String shortName:SHORT_NAMES)if(name.startsWith(shortName)||name.endsWith(shortName)||name.contains(shortName+"II")||name.contains(shortName+"III"))mech=true;
            if(name.equals("キラ")||name.equals("シン")||name.equals("カイ")||name.equals("アムロレイ")||name.equals("シャアアズナブル"))pilot=true;
        }
        if(mech&&pilot&&(name.contains("専用")||name.contains("CUSTOM")))return MECH;
        if(mech&&!pilot)return MECH;if(pilot&&!mech)return PILOT;
        if(mech&&pilot)return OTHER;
        if(gundam){String raw=normalized(c.raw).toUpperCase(Locale.ROOT);
            boolean m=RAW_MECH.matcher(raw).matches();
            boolean p=RAW_PILOT.matcher(raw).matches();
            if(m&&!p)return MECH;if(p&&!m)return PILOT;
        }
        return OTHER;
    }
    static boolean affinity(Card m,Card p){
        if(m==null||p==null)return false;
        String x=key(m.name),y=key(p.name);
        return (x.contains("バルバトス")||x.contains("BARBATOS"))&&(y.contains("三日月")||y.contains("MIKAZUKI"))
            ||(x.contains("ストライク")||x.contains("フリーダム")||x.contains("STRIKE")||x.contains("FREEDOM"))&&(y.contains("キラ")||y.contains("KIRAYAMATO"))
            ||(x.equals("ガンダム")||x.contains("RX78")||x.contains("Νガンダム"))&&(y.contains("アムロ")||y.contains("AMURO"))
            ||(x.contains("シャア専用")||x.contains("サザビー")||x.contains("SAZABI"))&&(y.contains("シャア")||y.contains("CHARAZNABLE"))
            ||x.contains("エアリアル")&&y.contains("スレッタ")
            ||x.contains("ユニコーン")&&y.contains("バナージ")
            ||x.contains("デスティニー")&&y.contains("シンアスカ");
    }
}
