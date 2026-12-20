# DONIX CARD BATTLE
Android用カードコレクション＆CPUバトル 初期版 v0.1.0

## 使い方
1. 「カード画像を取り込む」を押し、ギャラリーやファイルから画像を選択（複数選択可）。
2. 日本語OCRでカード情報を抽出。カード画像と照合して、名前・HP・技・攻撃力などを訂正して保存します。
3. 2枚以上登録したら「CPU対戦」から自分のカードと相手のカードを選択します。ランダム選択も可能です。
4. 技や防御を選び、HPを0にした側が勝利。40ターンで引き分け。
5. バックアップで画像、能力、勝利数をZIPに保存。復元は追加方式で同じIDをスキップします。

## 実装内容
- Google ML Kit 日本語文字認識（モデル内蔵型、APIキー不要）。認識結果の自動解析は虫神器に近いレイアウトを想定。
- 名前、シリーズ、HP、コスト、属性、レアリティ、カード番号、技2つ、追加効果を編集可能。
- 画像の端末内保存、拡大、名前・シリーズ検索、30枚単位の表示、削除。
- CPUとの1対1対戦、属性相性（青→赤、赤→緑、緑→青を2倍）、防御（半減）、技2の簡易効果（行動不能・回復・防御）、勝利数。
- 行動不能は相手の次の攻撃をスキップ、3ターンの再使用間隔。回復は最大HPの1/4。CPUは攻撃技のみ使用。
- ZIPバックアップ / 追加復元。バックアップ復元の展開上限3 GiB、画像1枚30 MiB、データ64 MiB。
- カード画像は同梱しません。利用者自身が取り込む方式です。

## これはオリジナルの簡易バトルです
虫神器その他の公式ルールの再現ではありません。コストは保存・表示用のデータであり、対戦では消費しません。OCRは写真やレイアウトによって誤認識するため確認必須です。技の自由文をすべて解釈する機能は未実装です。「裏返す」等は簡易効果の候補として抽出します。カメラ直接撮影、自動背景切り抜き、デッキ編成、複数対戦、トーナメント、冒険、実況、BGMは今後の拡張候補です。Android 9未満の写真は向きが正しくならない場合があります。

## APKの作成（GitHub Actions）
1. Actions → Android APK → Run workflow を実行（mainへのpushでも開始）。
2. 成功した実行の Artifacts → DONIX-CARD-BATTLE-signed をダウンロード。解凍後 DONIX-CARD-BATTLE.apk をAndroid端末にインストール。

GitHub Actions の Secrets (KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) を用いて固定の署名鍵で署名し、署名を検証します。鍵とパスワードは公開しないでください。同じ鍵と applicationId を維持し、versionCode を下げなければ上書き更新できます。旧デバッグ版とは署名が異なるため、移行前に必ずバックアップしてください。

## ローカルビルド
JDK 17、Gradle 8.9、Android SDK 35を用意し、ルートで `gradle :app:assembleDebug` を実行。Android Studioでもプロジェクトを開けます（Gradle wrapper未同梱）。対応 Android 6.0以降（minSdk 23）。

## 検証状況
純Javaの文字列解析・相性・防御テストは実行済み（tests/CardRulesTest.java）。テストのOCR入力はカードの転記テキストです。Android SDKのない環境で作成したため、Androidビルド、実機OCR、画面操作、バックアップ復元の実機テストは未実施。

```sh
javac -encoding UTF-8 -d /tmp/donix-test app/src/main/java/com/donix/cardbattle/CardRules.java tests/CardRulesTest.java
java -cp /tmp/donix-test com.donix.cardbattle.CardRulesTest
```

参考: https://developers.google.com/ml-kit/vision/text-recognition/v2/android
