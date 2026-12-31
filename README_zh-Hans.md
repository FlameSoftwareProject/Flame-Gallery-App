<div align="center">

<img src="./docs/images/banner.png" width="100%" alt="Flame Gallery">

</div>

<h1 align="center">Flame Gallery</h1>

<div align="center">

*一款采用 Material 3 Expressive 打造的宁静、隐私优先开源 Android 图库——本地 MediaStore 浏览、支持时间点书签的增强 Media3 视频播放器、内置照片与视频编辑器、个人备注与统一搜索，以及端侧 Gemma 4 AI。*

</div>

<div align="center">

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](./LICENSE)
![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-green)
![Language](https://img.shields.io/badge/Language-Kotlin-orange)

</div>

<div align="center">

[English](./README.md) | **简体中文** | [繁體中文](./README_zh-Hant.md) | [日本語](./README_ja.md) | [한국어](./README_ko.md) | [Español](./README_es.md) | [Русский](./README_ru.md)

</div>

> 翻译版本与应用支持的 7 种语言保持一致。

---

## 界面预览

<div align="center">
<table>
<tr>
<td><img src="./docs/images/photos-zh_hans.jpg" width="210" alt="照片"></td>
<td><img src="./docs/images/player-zh_hans.jpg" width="210" alt="视频播放器"></td>
</tr>
<tr>
<td><img src="./docs/images/editor-zh_hans.jpg" width="210" alt="照片编辑器"></td>
<td><img src="./docs/images/search-zh_hans.jpg" width="210" alt="统一搜索"></td>
</tr>
</table>
</div>

## 主要功能

| 功能 | 说明 |
| --- | --- |
| **照片与文件夹**<br>按日期分组的响应式网格（支持 3 / 4 / 5 列切换），内置智能合集（收藏、视频、截图、已备注、AI 已索引）；支持文件夹置顶、隐藏与排序，以及移动、复制、新建文件夹、重命名、Android 11+ 系统回收站和永久删除——全程仅使用标准 Android MediaStore，不申请“所有文件访问权限”。 | **增强 Media3 视频播放器**<br>Material 3 Expressive 波浪形进度条，直观标注时间点书签圆点；支持丝滑长按倍速（最高可达 `8.0x` 并伴随触觉反馈）、双击播放/暂停、`±10s` 快退/快进按钮、上下滑动调节亮度与音量；支持多音轨切换、内嵌与外挂字幕导入（`.srt`、`.vtt`、`.ass`）、播放进度与字幕记忆、横屏双停靠控制栏、**时间点书签**，以及**当前帧 AI 分析**（结果可直接保存为书签）。 |
| **内置照片编辑器**<br>全功能无损编辑套件，支持撤销/重做/重置与三段式可拖拽工具抽屉：自由/比例裁剪、90° 旋转与 3D 镜像翻转、拉直、8 项色调调节与自动增强、10 款色彩滤镜、**20 种可叠加的 Photoshop 风格特效**（模糊、扭曲、杂色、像素化、锐化、风格化）、画笔/马赛克/模糊涂抹与矢量形状、**图片与动态 GIF 贴纸**、自定义文字，以及完整可调的**投影**效果（距离、扩展、大小、角度、不透明度、颜色）。支持另存为副本、覆盖原图，包含动态贴纸时可导出为动态 GIF。 | **内置轻量视频编辑器**<br>基于 Jetpack Media3 Transformer 驱动：胶片缩略图时间轴修剪，支持从书签快速定位与无损快速修剪优化；**将当前帧保存为照片**；按比例裁剪并配合带过渡动画的 90° 旋转与翻转；`0.25x–4.0x` 保持音调变速、静音及 `0%–200%` 音量增益；10 款滤镜与实时色彩调节；静态及动态 GIF 贴纸与带投影文字。支持导出为 **MP4 副本**、**覆盖原视频**（经分区存储系统授权确认）或**动态 GIF 副本**（最长 15 秒），并可自选分辨率（原始 / 1080p / 720p）与 H.264 / H.265 编码。 |
| **个人备注、自定义标签与统一搜索**<br>为任意照片或视频添加个人备注与自定义标签。全离线瞬时搜索，一次覆盖文件名、文件夹、个人备注、自定义标签、视频时间点书签（点按匹配结果即可直达精确秒数）、AI 摘要/标签/OCR 文字以及 EXIF 元数据。 | **本地清理与 JSON 备份**<br>纯本地 SHA-256 完全重复文件查找与大文件清理，安全释放存储空间。可将你的个人备注、自定义标签、时间点书签、文件夹偏好设置与 AI 元数据导出为本地 JSON 文件，随时备份与恢复。 |
| **隐私优先 AI（端侧 Gemma 4 或自定义端点）**<br>通过 Google LiteRT-LM（`.litertlm`，Apache 2.0，64 位设备）完全离线运行 **Gemma 4 E2B（约 2.58 GB）** 或 **Gemma 4 E4B（约 3.65 GB）**——按需从 Google 官方 Hugging Face 仓库下载，支持多线程断点续传、可选自定义镜像（附带明确信任提示）或本地 `.litertlm` 文件导入。也可连接你自己的 **OpenAI 兼容端点**（自托管局域网 Ollama / llama.cpp / vLLM 可不填 API Key，或填写你完全信任的服务商），刻意不预置商业云服务商。 | **Material 3 Expressive 与 HCT 主题**<br>基于 Google HCT 动态取色，提供浅色、深色、跟随系统与 AMOLED 纯黑模式；8 种色彩种子与 HSV 自定义取色器、4 种配色风格（柔和 / 保真 / 表达 / 鲜艳），并贯穿全应用的形态过渡与弹簧动效。 |
| **7 种语言**<br>支持 English、简体中文、繁體中文、日本語、한국어、Español、Русский 与跟随系统，应用内切换即刻生效且无闪烁。 | **应用内检查更新**<br>在“关于”页面直接检查 GitHub Releases 新版本，不经过任何第三方更新服务。 |

## 下载安装

[<img src="./assets/badges/get-it-on-github.svg" alt="Get it on GitHub Release" width="200">](https://github.com/FlameSoftwareProject/Flame-Gallery-App/releases)

请安装与设备架构匹配的 APK（绝大多数现代手机请选择 `arm64-v8a`）。每个版本均发布 `arm64-v8a`、`armeabi-v7a`、`x86` 与 `x86_64` 四个构建包。通过 LiteRT-LM 进行端侧 Gemma 4 推理需要 64 位设备（例如 `arm64-v8a`）。

## 从源码构建

环境要求：Android Studio（较新版本即可）、JDK 17、Android SDK 37。

```bash
git clone https://github.com/FlameSoftwareProject/Flame-Gallery-App.git
cd Flame-Gallery-App
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

如需构建正式签名版 Release 包，请将 `keystore.properties.example` 复制为 `keystore.properties` 并指向你自己的签名密钥文件（两者均已列入 `.gitignore`，切勿提交）。未配置时，Release 构建将保持未签名状态。

**最低支持版本：** Android 8.0（API 26）

**技术栈：** Kotlin · Jetpack Compose（Material 3 Expressive）· Coil 3 · Media3 ExoPlayer & Transformer · LiteRT-LM（Gemma 4）· ExifInterface · OkHttp · DataStore · kotlinx.serialization · Material color utilities（Google HCT）

## 权限、存储与 AI 模式

| 项目 | 说明 |
| --- | --- |
| 媒体访问权限 | 仅使用标准 Android MediaStore——**不申请**“所有文件访问权限”（`MANAGE_EXTERNAL_STORAGE`） |
| 删除与回收站 | 支持 Android 11+ 系统回收站与永久删除 |
| 照片与视频编辑 | 完全离线在设备本地渲染，并通过 Media3 Transformer 导出（MP4 / JPEG / PNG / GIF） |
| 备注、标签与备份 | 仅保存在设备本地；支持便携的本地 JSON 备份与恢复 |
| 端侧 AI（LiteRT-LM） | Gemma 4 E2B（约 2.58 GB）· Gemma 4 E4B（约 3.65 GB）（`.litertlm`，Apache 2.0，64 位设备）——按需从 `litert-community/gemma-4-E2B-it-litert-lm` / `litert-community/gemma-4-E4B-it-litert-lm` 下载，支持可选自定义镜像（附带信任提示）或本地 `.litertlm` 文件导入 |
| 自定义 AI 端点 | OpenAI 兼容端点（自托管局域网 Ollama / llama.cpp / vLLM 可选填 API Key，或使用完全信任的服务商）；刻意不预置商业云服务商 |

## 隐私说明

Flame Gallery 始终坚持纯本地优先。你的照片、视频、编辑内容、个人备注、自定义标签、时间点书签及 AI 元数据全部保存在设备本地；应用仅通过标准 MediaStore API 访问媒体，绝不申请“所有文件访问权限”。使用端侧 Gemma 4 时，模型下载或导入后所有分析均完全离线运行。如你配置了自定义 OpenAI 兼容端点，仅在你主动发起分析时才会将单张图片或视频帧发送至你指定的端点。无广告、无数据统计、无追踪、无需账号。

## 开源许可

本项目基于 [Apache License 2.0](./LICENSE) 协议开源。
