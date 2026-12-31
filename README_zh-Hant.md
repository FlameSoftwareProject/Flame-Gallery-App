<div align="center">

<img src="./docs/images/banner.png" width="100%" alt="Flame Gallery">

</div>

<h1 align="center">Flame Gallery</h1>

<div align="center">

*一款以 Material 3 Expressive 打造的寧靜、隱私優先開源 Android 圖庫——本機 MediaStore 瀏覽、支援時間點書籤的增強 Media3 影片播放器、內建相片與影片編輯器、個人備註與統一搜尋，以及裝置端 Gemma 4 AI。*

</div>

<div align="center">

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](./LICENSE)
![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-green)
![Language](https://img.shields.io/badge/Language-Kotlin-orange)

</div>

<div align="center">

[English](./README.md) | [简体中文](./README_zh-Hans.md) | **繁體中文** | [日本語](./README_ja.md) | [한국어](./README_ko.md) | [Español](./README_es.md) | [Русский](./README_ru.md)

</div>

> 翻譯版本與應用程式支援的 7 種語言保持一致。

---

## 介面預覽

<div align="center">
<table>
<tr>
<td><img src="./docs/images/photos-zh_hant.jpg" width="210" alt="相片"></td>
<td><img src="./docs/images/player-zh_hant.jpg" width="210" alt="影片播放器"></td>
</tr>
<tr>
<td><img src="./docs/images/editor-zh_hant.jpg" width="210" alt="相片編輯器"></td>
<td><img src="./docs/images/search-zh_hant.jpg" width="210" alt="統一搜尋"></td>
</tr>
</table>
</div>

## 主要功能

| 功能 | 說明 |
| --- | --- |
| **相片與資料夾**<br>依日期分組的響應式格線（支援 3 / 4 / 5 欄切換），內建智慧合集（收藏、影片、截圖、已備註、AI 已索引）；支援資料夾釘選、隱藏與排序，以及移動、複製、建立資料夾、重新命名、Android 11+ 系統垃圾桶與永久刪除——全程僅使用標準 Android MediaStore，不申請「所有檔案存取權」。 | **增強 Media3 影片播放器**<br>Material 3 Expressive 波浪形進度條，直覺標示時間點書籤圓點；支援滑順長按倍速（最高可達 `8.0x` 並附帶觸覺回饋）、雙擊播放/暫停、`±10s` 倒轉/快轉按鈕、上下滑動調整亮度與音量；支援多音軌切換、內嵌與外掛字幕匯入（`.srt`、`.vtt`、`.ass`）、播放進度與字幕記憶、橫向雙停靠控制列、**時間點書籤**，以及**目前畫面 AI 分析**（結果可直接儲存為書籤）。 |
| **內建相片編輯器**<br>全功能無損編輯套件，支援復原/重做/重設與三段式可拖曳工具抽屜：自由/比例裁切、90° 旋轉與 3D 鏡像翻轉、拉直、8 項色調調整與自動增強、10 款色彩濾鏡、**20 種可疊加的 Photoshop 風格特效**（模糊、扭曲、雜訊、像素化、銳利化、風格化）、畫筆/馬賽克/模糊塗抹與向量形狀、**圖片與動態 GIF 貼圖**、自訂文字，以及完整可調的**投影**效果（距離、展開、尺寸、角度、不透明度、顏色）。支援另存為副本、覆寫原圖，包含動態貼圖時可匯出為動態 GIF。 | **內建輕量影片編輯器**<br>由 Jetpack Media3 Transformer 驅動：膠捲縮圖時間軸修剪，支援從書籤快速定位與無損快速修剪最佳化；**將目前畫面儲存為相片**；依比例裁切並搭配動畫 90° 旋轉與翻轉；`0.25x–4.0x` 保持音高變速、靜音及 `0%–200%` 音訊增益；10 款濾鏡與即時色彩調整；靜態與動態 GIF 貼圖及附帶投影的文字。支援匯出為 **MP4 副本**、**覆寫原影片**（經分區儲存系統授權確認）或**動態 GIF 副本**（最長 15 秒），並可自選解析度（原始 / 1080p / 720p）與 H.264 / H.265 編碼。 |
| **個人備註、自訂標籤與統一搜尋**<br>為任何相片或影片加上個人備註與自訂標籤。全離線即時搜尋，一次涵蓋檔案名稱、資料夾、個人備註、自訂標籤、影片時間點書籤（點按相符結果即可直達該精確秒數）、AI 摘要/標籤/OCR 文字與 EXIF 中繼資料。 | **本機清理與 JSON 備份**<br>純本機 SHA-256 完全重複檔案比對與大型檔案清理，安心釋放儲存空間。可將你的個人備註、自訂標籤、時間點書籤、資料夾偏好設定與 AI 中繼資料匯出為本機 JSON 檔案，隨時備份與還原。 |
| **隱私優先 AI（裝置端 Gemma 4 或自訂端點）**<br>透過 Google LiteRT-LM（`.litertlm`，Apache 2.0，64 位元裝置）完全離線執行 **Gemma 4 E2B（約 2.58 GB）** 或 **Gemma 4 E4B（約 3.65 GB）**——依需求從 Google 官方 Hugging Face 儲存庫下載，支援多執行緒續傳、選用自訂鏡像（附帶明確信任提醒）或本機 `.litertlm` 檔案匯入。亦可連接你自己的 **OpenAI 相容端點**（自架區域網路 Ollama / llama.cpp / vLLM 可免填 API Key，或選擇你完全信任的服務商），刻意不內建商業雲端預設。 | **Material 3 Expressive 與 HCT 主題**<br>採用 Google HCT 動態色彩，提供淺色、深色、跟隨系統與 AMOLED 純黑模式；8 種配色種子與 HSV 自訂取色器、4 種配色風格（柔和 / 保真 / 表達 / 鮮豔），並貫穿全應用程式的形狀變形與彈簧動效。 |
| **7 種語言**<br>支援 English、简体中文、繁體中文、日本語、한국어、Español、Русский 與跟隨系統，應用程式內切換即時生效且無閃爍。 | **應用程式內檢查更新**<br>於「關於」頁面直接檢查 GitHub Releases 新版本，不經過任何第三方更新服務。 |

## 下載安裝

[<img src="./assets/badges/get-it-on-github.svg" alt="Get it on GitHub Release" width="200">](https://github.com/FlameSoftwareProject/Flame-Gallery-App/releases)

請安裝符合裝置架構的 APK（大多數現代手機請選擇 `arm64-v8a`）。每次發佈皆提供 `arm64-v8a`、`armeabi-v7a`、`x86` 與 `x86_64` 四種建置。透過 LiteRT-LM 進行裝置端 Gemma 4 推論需要 64 位元裝置（例如 `arm64-v8a`）。

## 從原始碼建置

環境需求：Android Studio（較新版本即可）、JDK 17、Android SDK 37。

```bash
git clone https://github.com/FlameSoftwareProject/Flame-Gallery-App.git
cd Flame-Gallery-App
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

如需建置正式簽署的 Release 版本，請將 `keystore.properties.example` 複製為 `keystore.properties` 並指向你自己的金鑰庫檔案（兩者皆已加入 `.gitignore`，切勿提交）。若未設定，Release 建置將維持未簽署狀態。

**最低支援版本：** Android 8.0（API 26）

**技術堆疊：** Kotlin · Jetpack Compose（Material 3 Expressive）· Coil 3 · Media3 ExoPlayer & Transformer · LiteRT-LM（Gemma 4）· ExifInterface · OkHttp · DataStore · kotlinx.serialization · Material color utilities（Google HCT）

## 權限、儲存與 AI 模式

| 項目 | 說明 |
| --- | --- |
| 媒體存取權限 | 僅使用標準 Android MediaStore——**不申請**「所有檔案存取權」（`MANAGE_EXTERNAL_STORAGE`） |
| 刪除與垃圾桶 | 支援 Android 11+ 系統垃圾桶與永久刪除 |
| 相片與影片編輯 | 完全離線於裝置本機算圖，並透過 Media3 Transformer 匯出（MP4 / JPEG / PNG / GIF） |
| 備註、標籤與備份 | 僅儲存於裝置本機；支援可攜式本機 JSON 備份與還原 |
| 裝置端 AI（LiteRT-LM） | Gemma 4 E2B（約 2.58 GB）· Gemma 4 E4B（約 3.65 GB）（`.litertlm`，Apache 2.0，64 位元裝置）——依需求從 `litert-community/gemma-4-E2B-it-litert-lm` / `litert-community/gemma-4-E4B-it-litert-lm` 下載，支援選用自訂鏡像（附帶信任提醒）或本機 `.litertlm` 檔案匯入 |
| 自訂 AI 端點 | OpenAI 相容端點（自架區域網路 Ollama / llama.cpp / vLLM 可免填 API Key，或使用完全信任的服務商）；刻意不內建商業雲端預設 |

## 隱私聲明

Flame Gallery 始終堅持純本機優先。你的相片、影片、編輯內容、個人備註、自訂標籤、時間點書籤與 AI 中繼資料皆保留於裝置本機；應用程式僅透過標準 MediaStore API 存取媒體，絕不要求「所有檔案存取權」。使用裝置端 Gemma 4 時，模型下載或匯入後所有分析皆完全離線執行。若你設定了自訂 OpenAI 相容端點，僅在你主動觸發分析時，才會將該張圖片或影片影格傳送至你所指定的端點。無廣告、無分析統計、無追蹤、無需帳號。

## 授權條款

本專案採用 [Apache License 2.0](./LICENSE) 授權條款開源。
