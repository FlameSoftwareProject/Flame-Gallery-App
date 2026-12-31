<div align="center">

<img src="./docs/images/banner.png" width="100%" alt="Flame Gallery">

</div>

<h1 align="center">Flame Gallery</h1>

<div align="center">

*Una galería de Android de código abierto, serena y centrada en la privacidad, creada con Material 3 Expressive: exploración local con MediaStore, reproductor de vídeo Media3 mejorado con marcadores de tiempo, editores integrados de fotos y vídeos, notas personales con búsqueda unificada e IA local Gemma 4 en el dispositivo.*

</div>

<div align="center">

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](./LICENSE)
![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-green)
![Language](https://img.shields.io/badge/Language-Kotlin-orange)

</div>

<div align="center">

[English](./README.md) | [简体中文](./README_zh-Hans.md) | [繁體中文](./README_zh-Hant.md) | [日本語](./README_ja.md) | [한국어](./README_ko.md) | **Español** | [Русский](./README_ru.md)

</div>

> Las traducciones cubren los mismos 7 idiomas que la propia aplicación.

---

## Capturas de pantalla

<div align="center">
<table>
<tr>
<td><img src="./docs/images/photos-es.jpg" width="210" alt="Fotos"></td>
<td><img src="./docs/images/player-es.jpg" width="210" alt="Reproductor de vídeo"></td>
</tr>
<tr>
<td><img src="./docs/images/editor-es.jpg" width="210" alt="Editor de fotos"></td>
<td><img src="./docs/images/search-es.jpg" width="210" alt="Búsqueda unificada"></td>
</tr>
</table>
</div>

## Características

| Característica | Detalles |
| --- | --- |
| **Fotos y carpetas**<br>Cuadrícula adaptable agrupada por fecha (3, 4 o 5 columnas), colecciones inteligentes (Favoritos, Vídeos, Capturas de pantalla, Con notas, Analizados con IA), fijado, ocultación y ordenación de carpetas, además de Mover, Copiar, Crear carpeta, Renombrar, Papelera del sistema de Android 11+ y eliminación permanente — todo mediante MediaStore estándar de Android, sin permiso de acceso a todos los archivos. | **Reproductor de vídeo Media3 mejorado**<br>Barra de progreso ondulada de Material 3 Expressive con puntos visuales para los marcadores de tiempo, aceleración fluida con pulsación larga (hasta `8.0x` con respuesta háptica), doble toque para reproducir/pausar, botones de salto `±10s`, deslizamiento vertical para brillo y volumen, cambio entre múltiples pistas de audio, subtítulos integrados e importación externa (`.srt`, `.vtt`, `.ass`), memoria de posición y subtítulos, controles de doble panel en modo horizontal, **Marcadores de tiempo** y **Análisis con IA del fotograma actual** guardado directamente en los marcadores. |
| **Editor de fotos integrado**<br>Suite completa de edición no destructiva con deshacer/rehacer/restablecer y un panel deslizable de herramientas de 3 estados: recorte libre o por relación de aspecto, giro de 90° y volteo espejo 3D, enderezado, 8 ajustes tonales + mejora automática, 10 filtros de color, **20 efectos apilables al estilo Photoshop** (desenfoques, distorsiones, ruido, pixelado, enfoque y estilizado), dibujo con pincel/mosaico/desenfoque + formas vectoriales, **stickers de imagen y GIF animados**, texto personalizado y **sombra paralela** totalmente ajustable (distancia, extensión, tamaño, ángulo, opacidad y color). Exporta como copia, sobrescribe el original o guarda como GIF animado cuando se usan stickers animados. | **Editor ligero de vídeo integrado**<br>Impulsado por Jetpack Media3 Transformer: recorte en tira de fotogramas con salto rápido a marcadores y optimización de recorte rápido sin pérdida, **guardar el fotograma actual como foto**, recorte por relación de aspecto con rotación animada de 90° y volteo, velocidad de `0.25x–4.0x` conservando el tono + silencio y ganancia de audio de `0%–200%`, 10 filtros + ajustes de color en vivo, stickers estáticos y GIF animados, y texto con sombra paralela. Exporta como **copia MP4**, **sobrescribir original** (con consentimiento de almacenamiento con ámbito) o **copia GIF animada** (≤15 s), eligiendo resolución (Original / 1080p / 720p) y códec H.264 / H.265. |
| **Notas personales, etiquetas y búsqueda unificada**<br>Añade notas personales y etiquetas personalizadas a cualquier foto o vídeo. Busca al instante y sin conexión en nombres de archivo, carpetas, notas, etiquetas personalizadas, marcadores de tiempo de vídeo (toca un resultado para saltar directamente a ese segundo exacto), resúmenes/etiquetas/OCR de IA y metadatos EXIF. | **Limpieza local y copia de seguridad JSON**<br>Buscador puramente local de duplicados exactos mediante SHA-256 y limpieza de archivos grandes para liberar espacio con tranquilidad. Haz copias de seguridad y restaura tus notas, etiquetas personalizadas, marcadores de tiempo, preferencias de carpetas y metadatos de IA en un archivo JSON local. |
| **IA centrada en la privacidad (Gemma 4 en el dispositivo o punto de conexión personalizado)**<br>Ejecuta **Gemma 4 E2B (~2.58 GB)** o **Gemma 4 E4B (~3.65 GB)** totalmente sin conexión mediante Google LiteRT-LM (`.litertlm`, Apache 2.0, dispositivos de 64 bits): descarga bajo demanda desde los repositorios oficiales de Google en Hugging Face con descarga multihilo reanudable, espejo personalizado opcional (con aviso claro de confianza) o importación local de archivos `.litertlm`. También puedes conectar tu propio **punto de conexión compatible con OpenAI** (clave API opcional para servidores locales en LAN como Ollama / llama.cpp / vLLM, o un proveedor en el que confíes plenamente). Los preajustes comerciales en la nube se omiten deliberadamente. | **Material 3 Expressive y temas HCT**<br>Color dinámico Google HCT con modos Claro, Oscuro y Sistema más Negro puro AMOLED, 8 semillas de color con selector HSV personalizado, 4 estilos de paleta (Tonal Spot, Fidelity, Expressive, Vibrant), metamorfosis de formas expresivas y movimiento elástico en toda la interfaz. |
| **7 idiomas**<br>Cambio instantáneo y sin parpadeos entre English, 简体中文, 繁體中文, 日本語, 한국어, Español y Русский, además de Seguir al sistema. | **Actualizaciones en la app**<br>Comprueba GitHub Releases directamente desde Acerca de, sin servicios externos de actualización. |

## Descarga

[<img src="./assets/badges/get-it-on-github.svg" alt="Get it on GitHub Release" width="200">](https://github.com/FlameSoftwareProject/Flame-Gallery-App/releases)

Instala el APK que corresponda a la arquitectura de tu dispositivo (`arm64-v8a` en la mayoría de los teléfonos modernos). Cada lanzamiento publica compilaciones para `arm64-v8a`, `armeabi-v7a`, `x86` y `x86_64`. La ejecución de Gemma 4 en el dispositivo con LiteRT-LM requiere un dispositivo de 64 bits (como `arm64-v8a`).

## Compilar desde el código fuente

Requisitos: Android Studio (versión reciente), JDK 17, Android SDK 37.

```bash
git clone https://github.com/FlameSoftwareProject/Flame-Gallery-App.git
cd Flame-Gallery-App
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Para generar una compilación de lanzamiento firmada, copia `keystore.properties.example` a `keystore.properties` y señala tu propio almacén de claves (ambos están ignorados por Git; nunca los subas al repositorio). Sin este archivo, las compilaciones de lanzamiento permanecerán sin firmar.

**Versión mínima compatible:** Android 8.0 (API 26)

**Stack tecnológico:** Kotlin · Jetpack Compose (Material 3 Expressive) · Coil 3 · Media3 ExoPlayer & Transformer · LiteRT-LM (Gemma 4) · ExifInterface · OkHttp · DataStore · kotlinx.serialization · Material color utilities (Google HCT)

## Permisos, almacenamiento y modos de IA

| Área | Detalles |
| --- | --- |
| Acceso multimedia | Solo Android MediaStore estándar — **sin** permiso de acceso a todos los archivos (`MANAGE_EXTERNAL_STORAGE`) |
| Eliminación y papelera | Papelera del sistema de Android 11+ y eliminación permanente |
| Edición de fotos y vídeos | Renderizado totalmente sin conexión en el dispositivo y exportación con Media3 Transformer (MP4 / JPEG / PNG / GIF) |
| Notas, etiquetas y respaldo | Almacenados localmente en el dispositivo; copia de seguridad y restauración local en JSON |
| IA en el dispositivo (LiteRT-LM) | Gemma 4 E2B (~2.58 GB) · Gemma 4 E4B (~3.65 GB) (`.litertlm`, Apache 2.0, 64 bits) — descarga bajo demanda desde `litert-community/gemma-4-E2B-it-litert-lm` / `litert-community/gemma-4-E4B-it-litert-lm`, espejo personalizado opcional (con aviso de confianza) o importación local de `.litertlm` |
| Punto de conexión IA personalizado | Punto de conexión compatible con OpenAI (clave API opcional para Ollama / llama.cpp / vLLM en LAN, o un proveedor de confianza); sin preajustes comerciales en la nube |

## Privacidad

Flame Gallery prioriza estrictamente lo local. Tus fotos, vídeos, ediciones, notas personales, etiquetas personalizadas, marcadores de tiempo y metadatos de IA permanecen en tu dispositivo, y el uso de las API estándar de MediaStore garantiza que nunca se solicite permiso de acceso a todos los archivos. Con Gemma 4 en el dispositivo, el análisis funciona completamente sin conexión una vez descargado o importado el modelo. Si configuras un punto de conexión personalizado compatible con OpenAI, una imagen o fotograma de vídeo solo se envía cuando solicitas explícitamente un análisis, y únicamente al destino que hayas configurado. Sin anuncios, sin analíticas, sin rastreo y sin cuentas.

## Licencia

Distribuido bajo la licencia [Apache License 2.0](./LICENSE).
