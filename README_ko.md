<div align="center">

<img src="./docs/images/banner.png" width="100%" alt="Flame Gallery">

</div>

<h1 align="center">Flame Gallery</h1>

<div align="center">

*Material 3 Expressive로 만든 차분하고 프라이버시 우선인 오픈소스 Android 갤러리 — 로컬 MediaStore 탐색, 타임스탬프 북마크를 지원하는 향상된 Media3 동영상 플레이어, 내장 사진 및 동영상 편집기, 개인 메모와 통합 검색, 온디바이스 Gemma 4 AI.*

</div>

<div align="center">

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](./LICENSE)
![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-green)
![Language](https://img.shields.io/badge/Language-Kotlin-orange)

</div>

<div align="center">

[English](./README.md) | [简体中文](./README_zh-Hans.md) | [繁體中文](./README_zh-Hant.md) | [日本語](./README_ja.md) | **한국어** | [Español](./README_es.md) | [Русский](./README_ru.md)

</div>

> 번역은 앱 본체와 동일한 7개 언어를 지원합니다.

---

## 스크린샷

<div align="center">
<table>
<tr>
<td><img src="./docs/images/photos-ko.jpg" width="210" alt="사진"></td>
<td><img src="./docs/images/player-ko.jpg" width="210" alt="동영상 플레이어"></td>
</tr>
<tr>
<td><img src="./docs/images/editor-ko.jpg" width="210" alt="사진 편집기"></td>
<td><img src="./docs/images/search-ko.jpg" width="210" alt="통합 검색"></td>
</tr>
</table>
</div>

## 주요 기능

| 기능 | 상세 내용 |
| --- | --- |
| **사진 및 폴더**<br>날짜별 반응형 그리드(3 / 4 / 5열 전환), 스마트 컬렉션(즐겨찾기, 동영상, 스크린샷, 메모 있음, AI 분석됨), 폴더 고정·숨기기·정렬을 지원합니다. 이동, 복사, 폴더 만들기, 이름 변경, Android 11+ 시스템 휴지통 및 영구 삭제까지 모두 표준 Android MediaStore만 사용하며 ‘모든 파일 접근 권한’을 요구하지 않습니다. | **향상된 Media3 동영상 플레이어**<br>타임스탬프 북마크 점이 표시되는 Material 3 Expressive 물결형 탐색 막대, 햅틱 피드백이 포함된 부드러운 길게 눌러 배속 재생(최대 `8.0x`), 두 번 탭하여 재생/일시정지, `±10s` 이동 버튼, 세로 스와이프 밝기·음량 조절, 다중 오디오 트랙 전환, 내장 및 외부 자막 불러오기(`.srt`, `.vtt`, `.ass`), 재생 위치와 자막 기억, 가로 화면 듀얼 독 컨트롤, **타임스탬프 북마크**, 그리고 분석 결과를 바로 북마크에 저장할 수 있는 **현재 프레임 AI 분석**을 제공합니다. |
| **내장 사진 편집기**<br>실행 취소/다시 실행/초기화와 3단계 드래그 도구 서랍을 갖춘 비파괴 풀 편집 도구 모음입니다. 자유/비율 자르기, 90° 회전 및 3D 좌우·상하 반전, 수평 맞추기, 8가지 톤 보정 + 자동 보정, 10가지 컬러 필터, **중첩 적용 가능한 20가지 Photoshop 스타일 효과**(흐림, 왜곡, 노이즈, 픽셀화, 선명하게, 스타일화), 브러시/모자이크/흐림 그리기 + 벡터 도형, **이미지 및 애니메이션 GIF 스티커**, 사용자 지정 텍스트, 세밀하게 조절할 수 있는 **드롭 섀도우**(거리, 퍼짐, 크기, 각도, 불투명도, 색상)를 지원합니다. 사본으로 내보내기, 원본 덮어쓰기, 애니메이션 스티커 사용 시 애니메이션 GIF 내보내기를 지원합니다. | **내장 경량 동영상 편집기**<br>Jetpack Media3 Transformer 기반으로 동작합니다. 북마크 빠른 이동과 무손실 고속 자르기 최적화를 지원하는 필름스트립 자르기, **현재 프레임을 사진으로 저장**, 애니메이션이 적용된 90° 회전 및 반전이 가능한 화면 비율 자르기, 음높이를 유지하는 `0.25x–4.0x` 배속 + 음소거 및 `0%–200%` 오디오 게인, 10가지 필터 + 실시간 색감 보정, 정적·애니메이션 GIF 스티커 및 드롭 섀도우가 적용된 텍스트를 지원합니다. 해상도(원본 / 1080p / 720p)와 H.264 / H.265를 선택해 **MP4 사본**, **원본 덮어쓰기**(범위 지정 저장소 동의 포함), 또는 **애니메이션 GIF 사본**(15초 이하)으로 내보낼 수 있습니다. |
| **개인 메모, 태그 및 통합 검색**<br>모든 사진과 동영상에 개인 메모와 사용자 지정 태그를 남길 수 있습니다. 파일 이름, 폴더, 메모, 사용자 지정 태그, 동영상 타임스탬프 북마크(탭하면 정확한 초 단위로 바로 이동), AI 요약·태그·OCR 텍스트, EXIF 정보를 오프라인에서 즉시 통합 검색합니다. | **로컬 정리 및 JSON 백업**<br>순수 로컬 SHA-256 기반 완전 중복 파일 찾기 및 대용량 파일 정리로 안전하게 저장 공간을 확보하세요. 메모, 사용자 지정 태그, 타임스탬프 북마크, 폴더 설정, AI 메타데이터를 로컬 JSON 파일로 백업하고 복원할 수 있습니다. |
| **프라이버시 우선 AI (온디바이스 Gemma 4 또는 사용자 지정 엔드포인트)**<br>Google LiteRT-LM(`.litertlm`, Apache 2.0, 64비트 기기)을 통해 **Gemma 4 E2B(약 2.58 GB)** 또는 **Gemma 4 E4B(약 3.65 GB)** 를 완전히 오프라인으로 실행할 수 있습니다. 공식 Google Hugging Face 저장소에서 필요할 때 멀티스레드 이어받기로 다운로드하거나, 선택형 사용자 지정 미러(명확한 신뢰 안내 포함) 또는 로컬 `.litertlm` 파일 가져오기를 지원합니다. 또는 직접 호스팅한 LAN 환경의 Ollama / llama.cpp / vLLM(API 키 선택 사항)이나 전적으로 신뢰하는 제공업체의 **OpenAI 호환 엔드포인트**를 연결할 수 있습니다. 상용 클라우드 프리셋은 의도적으로 제외했습니다. | **Material 3 Expressive 및 HCT 테마**<br>Google HCT 다이내믹 컬러를 기반으로 라이트·다크·시스템 모드와 AMOLED 퓨어 블랙을 지원합니다. 8가지 색상 시드와 HSV 사용자 지정 색상 선택기, 4가지 팔레트 스타일(Tonal Spot, Fidelity, Expressive, Vibrant), 자연스러운 형태 모핑과 스프링 모션이 앱 전반에 적용되어 있습니다. |
| **7개 언어**<br>English, 简体中文, 繁體中文, 日本語, 한국어, Español, Русский 및 시스템 언어 따르기를 깜박임 없이 즉시 전환합니다. | **앱 내 업데이트 확인**<br>정보 화면에서 GitHub Releases를 직접 확인하며, 별도의 외부 업데이트 서비스를 사용하지 않습니다. |

## 다운로드

[<img src="./assets/badges/get-it-on-github.svg" alt="Get it on GitHub Release" width="200">](https://github.com/FlameSoftwareProject/Flame-Gallery-App/releases)

기기 아키텍처에 맞는 APK를 설치하세요(대부분의 최신 스마트폰은 `arm64-v8a`입니다). 모든 릴리스에는 `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` 빌드가 함께 제공됩니다. LiteRT-LM 기반 온디바이스 Gemma 4 실행에는 64비트 기기(예: `arm64-v8a`)가 필요합니다.

## 소스에서 빌드

요구 사항: 최신 버전의 Android Studio, JDK 17, Android SDK 37.

```bash
git clone https://github.com/FlameSoftwareProject/Flame-Gallery-App.git
cd Flame-Gallery-App
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

서명된 릴리스 빌드를 만들려면 `keystore.properties.example`을 `keystore.properties`로 복사한 뒤 본인 키스토어 정보를 지정하세요(둘 다 `.gitignore`에 포함되어 있으므로 커밋하지 마세요). 설정하지 않으면 릴리스 빌드는 서명되지 않은 상태로 생성됩니다.

**최소 지원 버전:** Android 8.0 (API 26)

**기술 스택:** Kotlin · Jetpack Compose (Material 3 Expressive) · Coil 3 · Media3 ExoPlayer & Transformer · LiteRT-LM (Gemma 4) · ExifInterface · OkHttp · DataStore · kotlinx.serialization · Material color utilities (Google HCT)

## 권한, 저장소 및 AI 모드

| 항목 | 상세 내용 |
| --- | --- |
| 미디어 접근 | 표준 Android MediaStore만 사용 — ‘모든 파일 접근 권한’(`MANAGE_EXTERNAL_STORAGE`) **미요구** |
| 삭제 및 휴지통 | Android 11+ 시스템 휴지통 및 영구 삭제 |
| 사진 및 동영상 편집 | 기기 내 완전 오프라인 렌더링 및 Media3 Transformer 내보내기 (MP4 / JPEG / PNG / GIF) |
| 메모, 태그 및 백업 | 기기 로컬 저장소에 보관; 휴대 가능한 로컬 JSON 백업 및 복원 지원 |
| 온디바이스 AI (LiteRT-LM) | Gemma 4 E2B (약 2.58 GB) · Gemma 4 E4B (약 3.65 GB) (`.litertlm`, Apache 2.0, 64비트) — `litert-community/gemma-4-E2B-it-litert-lm` / `litert-community/gemma-4-E4B-it-litert-lm`에서 필요 시 다운로드, 선택형 사용자 지정 미러(신뢰 안내 포함), 또는 로컬 `.litertlm` 파일 가져오기 |
| 사용자 지정 AI 엔드포인트 | OpenAI 호환 엔드포인트(자체 호스팅 LAN Ollama / llama.cpp / vLLM은 API 키 선택 사항, 또는 신뢰하는 제공업체); 상용 클라우드 프리셋 의도적 미포함 |

## 개인정보 보호

Flame Gallery는 철저하게 로컬 우선으로 설계되었습니다. 사진, 동영상, 편집 내역, 개인 메모, 사용자 지정 태그, 타임스탬프 북마크, AI 메타데이터는 모두 기기에만 머무르며, 표준 MediaStore API만 사용해 모든 파일 접근 권한을 절대 요청하지 않습니다. 온디바이스 Gemma 4를 사용하면 모델을 다운로드하거나 가져온 이후 모든 분석이 완전히 오프라인으로 실행됩니다. 사용자 지정 OpenAI 호환 엔드포인트를 직접 설정한 경우에도 사용자가 명시적으로 분석을 요청할 때만 해당 이미지나 동영상 프레임이 지정한 엔드포인트로 전송됩니다. 광고 없음, 분석 없음, 추적 없음, 계정 불필요.

## 라이선스

[Apache License 2.0](./LICENSE) 라이선스에 따라 배포됩니다.
