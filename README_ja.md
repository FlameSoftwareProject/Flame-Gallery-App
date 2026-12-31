<div align="center">

<img src="./docs/images/banner.png" width="100%" alt="Flame Gallery">

</div>

<h1 align="center">Flame Gallery</h1>

<div align="center">

*Material 3 Expressive で作られた、穏やかでプライバシー重視のオープンソース Android ギャラリー — 標準 MediaStore での閲覧、タイムスタンプブックマーク対応の高機能 Media3 動画プレーヤー、内蔵の写真・動画エディター、個人メモと統合検索、オンデバイス Gemma 4 AI。*

</div>

<div align="center">

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](./LICENSE)
![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-green)
![Language](https://img.shields.io/badge/Language-Kotlin-orange)

</div>

<div align="center">

[English](./README.md) | [简体中文](./README_zh-Hans.md) | [繁體中文](./README_zh-Hant.md) | **日本語** | [한국어](./README_ko.md) | [Español](./README_es.md) | [Русский](./README_ru.md)

</div>

> 翻訳はアプリ本体と同じ 7 言語に対応しています。

---

## スクリーンショット

<div align="center">
<table>
<tr>
<td><img src="./docs/images/photos-ja.jpg" width="210" alt="写真"></td>
<td><img src="./docs/images/player-ja.jpg" width="210" alt="動画プレーヤー"></td>
</tr>
<tr>
<td><img src="./docs/images/editor-ja.jpg" width="210" alt="写真エディター"></td>
<td><img src="./docs/images/search-ja.jpg" width="210" alt="統合検索"></td>
</tr>
</table>
</div>

## 主な機能

| 機能 | 詳細 |
| --- | --- |
| **写真とフォルダ**<br>日付ごとのレスポンシブグリッド（3 / 4 / 5 列切替）、スマートコレクション（お気に入り・動画・スクリーンショット・メモ付き・AI 分析済み）、フォルダのピン留め・非表示・並び替えに対応。移動・コピー・フォルダ作成・名前変更、Android 11+ のシステムゴミ箱および完全削除まで、すべて標準 Android MediaStore のみで動作し、「すべてのファイルへのアクセス」権限は不要です。 | **高機能 Media3 動画プレーヤー**<br>タイムスタンプブックマークのドットを可視化した Material 3 Expressive 波型シークバー、触覚フィードバック付きの滑らかな長押し倍速再生（最大 `8.0x`）、ダブルタップでの再生／一時停止、`±10s` ジャンプボタン、上下スワイプによる明るさ・音量調整、複数音声トラック切替、内蔵・外部字幕の読み込み（`.srt`、`.vtt`、`.ass`）、再生位置と字幕の記憶、横画面デュアルドック操作、**タイムスタンプブックマーク**、さらに分析結果をそのままブックマークへ保存できる**現在フレームの AI 分析**を備えています。 |
| **内蔵の写真エディター**<br>元に戻す／やり直し／リセットと 3 段階でドラッグ可能なツール引き出しを備えた本格的な非破壊編集スイート。自由／比率指定のトリミング、90° 回転と 3D ミラー反転、傾き補正、8 種類の階調調整＋自動補正、10 種類のカラーフィルター、**重ねがけできる 20 種類の Photoshop 風エフェクト**（ぼかし・変形・ノイズ・モザイク・シャープ・スタイライズ）、ブラシ／モザイク／ぼかし描画＋ベクター図形、**画像およびアニメーション GIF ステッカー**、カスタムテキスト、細部まで調整できる**ドロップシャドウ**（距離・スプレッド・サイズ・角度・不透明度・色）を搭載。コピーとして保存、元の写真を上書き、アニメーションステッカー使用時はアニメーション GIF として書き出せます。 | **内蔵の軽量動画エディター**<br>Jetpack Media3 Transformer を採用。ブックマークへのクイックジャンプと無劣化の高速トリミング最適化に対応したフィルムストリップ・トリミング、**現在のフレームを写真として保存**、アニメーション付きの 90° 回転・反転に対応した比率トリミング、音程を保つ `0.25x–4.0x` 再生速度調整＋ミュート・`0%–200%` 音量ゲイン、10 種類のフィルター＋リアルタイム色調補正、静止画・アニメーション GIF ステッカーおよびドロップシャドウ付きテキストを搭載。解像度（オリジナル / 1080p / 720p）と H.264 / H.265 を選び、**MP4 コピー**、**元の動画を上書き**（スコープドストレージの確認付き）、または**アニメーション GIF コピー**（15 秒以内）として書き出せます。 |
| **個人メモ・タグ・統合検索**<br>すべての写真や動画に個人メモとカスタムタグを追加可能。ファイル名、フォルダ、メモ、カスタムタグ、動画のタイムスタンプブックマーク（タップすると該当の秒数へ直接ジャンプ）、AI 要約・タグ・OCR テキスト、EXIF 情報をオフラインで瞬時に横断検索できます。 | **ローカル整理と JSON バックアップ**<br>完全ローカルの SHA-256 による完全一致重複ファイルの検出と大容量ファイル整理で、安全に空き容量を確保。メモ、カスタムタグ、タイムスタンプブックマーク、フォルダ設定、AI メタデータをローカル JSON としてバックアップ・復元できます。 |
| **プライバシー重視の AI（オンデバイス Gemma 4 またはカスタムエンドポイント）**<br>Google LiteRT-LM（`.litertlm`、Apache 2.0、64 ビット端末）により、**Gemma 4 E2B（約 2.58 GB）** または **Gemma 4 E4B（約 3.65 GB）** を完全オフラインで実行できます。モデルは Google 公式 Hugging Face リポジトリからオンデマンドでマルチスレッド・レジューム対応ダウンロードできるほか、任意のカスタムミラー（明確な信頼通知付き）やローカル `.litertlm` ファイルの読み込みにも対応。あるいは自ホストの LAN 上の Ollama / llama.cpp / vLLM（API キー任意）や完全に信頼するプロバイダー向けの **OpenAI 互換エンドポイント**を接続できます。商用クラウドのプリセットは意図的に省いています。 | **Material 3 Expressive と HCT テーマ**<br>Google HCT ダイナミックカラーに対応。ライト・ダーク・システム連動に加えて AMOLED ピュアブラックモード、8 種類のカラーシードと HSV カスタムカラーピッカー、4 種類のパレットスタイル（Tonal Spot、Fidelity、Expressive、Vibrant）、豊かなシェイプモーフィングとスプリングモーションを備えています。 |
| **7 言語対応**<br>English、简体中文、繁體中文、日本語、한국어、Español、Русский（およびシステム設定に従う）を、ちらつきなく瞬時に切り替えられます。 | **アプリ内アップデート確認**<br>「このアプリについて」から GitHub Releases を直接確認でき、外部の更新サービスは一切使用しません。 |

## ダウンロード

[<img src="./assets/badges/get-it-on-github.svg" alt="Get it on GitHub Release" width="200">](https://github.com/FlameSoftwareProject/Flame-Gallery-App/releases)

お使いの端末のアーキテクチャに合った APK をインストールしてください（多くの現行スマートフォンは `arm64-v8a` です）。各リリースでは `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` のビルドを公開しています。LiteRT-LM によるオンデバイス Gemma 4 の実行には 64 ビット端末（`arm64-v8a` など）が必要です。

## ソースからビルド

要件：最新版の Android Studio、JDK 17、Android SDK 37。

```bash
git clone https://github.com/FlameSoftwareProject/Flame-Gallery-App.git
cd Flame-Gallery-App
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

署名付きリリースビルドを作成するには、`keystore.properties.example` を `keystore.properties` にコピーし、ご自身のキーストアを指定してください（いずれも `.gitignore` 対象のためコミットしないでください）。未設定の場合、リリースビルドは未署名のまま生成されます。

**最小対応バージョン：** Android 8.0（API 26）

**技術スタック：** Kotlin · Jetpack Compose（Material 3 Expressive）· Coil 3 · Media3 ExoPlayer & Transformer · LiteRT-LM（Gemma 4）· ExifInterface · OkHttp · DataStore · kotlinx.serialization · Material color utilities（Google HCT）

## 権限・ストレージ・AI モード

| 項目 | 詳細 |
| --- | --- |
| メディアへのアクセス | 標準 Android MediaStore のみ — 「すべてのファイルへのアクセス」（`MANAGE_EXTERNAL_STORAGE`）権限は**不要** |
| 削除とゴミ箱 | Android 11+ のシステムゴミ箱および完全削除 |
| 写真・動画の編集 | 端末内で完全にオフライン処理＆Media3 Transformer による書き出し（MP4 / JPEG / PNG / GIF） |
| メモ・タグ・バックアップ | 端末内にローカル保存。ローカル JSON でバックアップ・復元可能 |
| オンデバイス AI（LiteRT-LM） | Gemma 4 E2B（約 2.58 GB）· Gemma 4 E4B（約 3.65 GB）（`.litertlm`、Apache 2.0、64 ビット端末）— `litert-community/gemma-4-E2B-it-litert-lm` / `litert-community/gemma-4-E4B-it-litert-lm` からのオンデマンドダウンロード、任意のカスタムミラー（信頼通知付き）、またはローカル `.litertlm` インポート |
| カスタム AI エンドポイント | OpenAI 互換エンドポイント（LAN 上の Ollama / llama.cpp / vLLM などは API キー任意、または信頼できるプロバイダー）；商用クラウドのプリセットは意図的に非搭載 |

## プライバシー

Flame Gallery は徹底したローカルファースト設計です。写真、動画、編集内容、個人メモ、カスタムタグ、タイムスタンプブックマーク、AI メタデータはすべてお使いの端末内にとどまります。標準の MediaStore API のみを使用するため、「すべてのファイルへのアクセス」権限を要求することはありません。オンデバイス Gemma 4 を使えば、モデルのダウンロードまたはインポート後は完全にオフラインで分析できます。カスタム OpenAI 互換エンドポイントを設定した場合も、明示的に分析を実行したときに限り、選択した画像または動画フレームだけが指定のエンドポイントへ送信されます。広告なし、アナリティクスなし、トラッキングなし、アカウント不要。

## ライセンス

[Apache License 2.0](./LICENSE) のもとで公開されています。
