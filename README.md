<p align="center">
  <img src="docs/assets/social-preview.png" alt="Resona — Zero-Asset Procedural DSP 2D Spatial White Noise & Focus Soundscapes for Android" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/JJJJJacobbbbb/resona/releases/latest">
    <img src="https://img.shields.io/github/v/release/JJJJJacobbbbb/resona?display_name=tag&color=DA4B24" alt="GitHub Release" />
  </a>
  <a href="https://github.com/JJJJJacobbbbb/resona/actions/workflows/android-ci.yml">
    <img src="https://github.com/JJJJJacobbbbb/resona/actions/workflows/android-ci.yml/badge.svg" alt="Android CI" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License: Apache 2.0" />
  </a>
  <a href="app/build.gradle.kts">
    <img src="https://img.shields.io/badge/Android-API_26%2B-3DDC84.svg?logo=android&logoColor=white" alt="Android API 26+" />
  </a>
  <a href="https://github.com/JJJJJacobbbbb/resona/discussions">
    <img src="https://img.shields.io/github/discussions/JJJJJacobbbbb/resona?label=Recipes%20%26%20Discussions" alt="GitHub Discussions" />
  </a>
</p>

<p align="center">
  <a href="#简体中文"><strong>简体中文</strong></a> · <a href="#english"><strong>English</strong></a> · <a href="https://github.com/JJJJJacobbbbb/resona/releases/latest"><strong>下载 APK / Download APK</strong></a>
</p>

### 实机演示与界面 / Live Demo & Screenshots

<p align="center">
  <img src="docs/assets/demo.gif" width="19%" alt="Live 2D Spatial Vinyl & AGSL Droplets Demo" />
  <img src="docs/assets/screenshots/01_turntable.png" width="19%" alt="2D Vinyl Turntable & AGSL Optical Droplets" />
  <img src="docs/assets/screenshots/02_crate.png" width="19%" alt="Vinyl Crate & Soundscapes" />
  <img src="docs/assets/screenshots/03_workshop.png" width="19%" alt="5-Module Custom Sound Workshop" />
  <img src="docs/assets/screenshots/04_mixer.png" width="19%" alt="Track Mixer Waveform Scrubbers" />
</p>

---

## 简体中文

**零音频素材、100% 实时程序化合成（Procedural DSP）的开源 2D 空间白噪音与专注声景 Android 应用。**

Resona 不内置任何 MP3/WAV 音频文件。所有细雨、山风、远雷、海浪、壁炉、溪流、白/粉红/布朗噪音、黑胶底噪、藏式颂钵、氛围和弦、双耳节拍以及自定义模块化音源，全部由纯 Kotlin DSP 引擎在手机端实时演算生成，彻底消除循环接缝与版权依赖，支持完全离线运行与零闭源构建。

### 下载安装

- **直接下载 APK**：前往 [GitHub Releases](https://github.com/JJJJJacobbbbb/resona/releases/latest) 下载最新安装包（支持 Android 8.0 / API 26 及以上）。
- **Obtainium 自动更新**：在 [Obtainium](https://github.com/ImranR98/Obtainium) 中添加仓库地址 `https://github.com/JJJJJacobbbbb/resona` 即可自动获取后续版本更新。

### 核心特性（v4.0.6）

- **13 种内置程序化声源**：覆盖气象、自然生态、色彩噪音、器乐质感与双耳脑波节拍，底层无锁多轨混音 + `tanh` 软限幅防削波。
- **5 模块自定义声音工坊（`CUSTOM_SYNTH`）**：支持从零或基于内置声源派生自定义音色，实时试听、保存至本地库，并通过开放配方口令分享。
- **黑胶转盘 2D 空间声场与 AGSL 光学水滴**：基于 Jetpack Compose Canvas 与 RuntimeShader（AGSL），拖拽水滴即可实时控制等功率立体声声像、反平方距离衰减与空气高频吸收低通滤波；开启转盘环绕后声源随唱片旋转动态环绕，支持固定分辨率离屏纹理缓存以保持高帧率流畅度。
- **平滑播放与切歌过渡**：支持自定义「开始与暂停渐入渐出」及「切换唱片渐入渐出」时长（余弦 S 曲线），统一主音量与定时自动切换唱片（支持 3/5/10/20 分钟及自定义间隔）。
- **开放声景配方**：一键将当前声场或自制音源编码为 `RESONA1:` 短口令或 JSON，欢迎在 [GitHub Discussions](https://github.com/JJJJJacobbbbb/resona/discussions) 分享你的配方并一键导入社区作品。
- **系统级完整集成**：
  - `Media3 (MediaSessionService)` 前台播放服务，支持锁屏控制、耳机线控、Android 14+ 合规。
  - `AudioFocus` 自动闪避（Ducking）与耳机拔出自动暂停（`ACTION_AUDIO_BECOMING_NOISY`）。
  - 助眠定时（末尾平滑淡出）与番茄专注钟（算法颂钵提示音 + 7 日统计图表）。
  - Jetpack Glance 桌面小组件与下拉状态栏快捷磁贴（`TileService`）。
- **隐私友好**：无网络、存储、定位等非必要权限，所有合成与数据均在设备本地完成。

### 模块架构

| 模块 | 职责 | 依赖关系 |
| :--- | :--- | :--- |
| `:core:dsp` | 纯 JVM 实时 DSP 合成器、5 模块自定义合成引擎、双二阶滤波器、2D 空间声像与无锁混音 | 零 Android 依赖 |
| `:core:audio` | 独立高优先级 `AudioTrack` 线程、`AudioFocus`、余弦淡入淡出与交叉淡化、定时器与 Media3 前台服务 | 仅依赖 `:core:dsp` |
| `:core:data` | Room 数据库（v2）、DataStore 偏好、开放配方 JSON/短口令编解码 | 仅依赖 `:core:dsp` |
| `:app` | Compose UI、黑胶 2D 声场与 AGSL 水滴渲染、声音工坊、Glance 微件与快捷磁贴 | 依赖以上三个核心模块 |

### 本地构建与测试

环境要求：JDK 17、Android Studio Ladybug (2024.2+) 或 Gradle 8.9+、Android SDK 35（`minSdk = 26`）。

```bash
# 运行纯 JVM DSP 引擎与配方编解码单元测试
gradle :core:dsp:test :core:data:testDebugUnitTest

# 构建 Debug APK
gradle :app:assembleDebug

# 构建开启 R8 混淆压缩的 Release APK
gradle :app:assembleRelease
```

> 提示：当前仓库使用系统 Gradle 8.9 构建；如需使用 `./gradlew`，可在本地执行一次 `gradle wrapper --gradle-version 8.9` 生成启动脚本。

### 开源许可

本项目采用 [Apache License 2.0](LICENSE) 开源许可。

---

## English

**An open-source, zero-asset, 100% real-time procedural DSP 2D spatial white noise & focus soundscape app for Android.**

Resona bundles **no** MP3 or WAV audio files. Every sound—light rain, mountain wind, distant thunder, ocean waves, fireplace crackle, brook, white/pink/brown noise, vinyl crackle, Tibetan singing bowl, ambient chords, binaural beats, and custom modular synths—is synthesized in real time on-device by a pure Kotlin DSP engine. This completely eliminates loop seams and audio licensing dependencies, enabling fully offline playback and a 100% open-source build.

### Download & Install

- **Direct APK**: Grab the latest APK from [GitHub Releases](https://github.com/JJJJJacobbbbb/resona/releases/latest) (Android 8.0 / API 26+).
- **Obtainium**: Add `https://github.com/JJJJJacobbbbb/resona` in [Obtainium](https://github.com/ImranR98/Obtainium) to track and install future updates automatically.

### Key Features (v4.0.6)

- **13 Built-in Procedural Sound Sources**: Covers weather, nature, colored noise, musical textures, and binaural beats, powered by lock-free multi-track mixing and `tanh` soft clipping to prevent distortion.
- **5-Module Custom Sound Workshop (`CUSTOM_SYNTH`)**: Create custom timbres from scratch or derive them from built-in presets, preview in real time, save to your local library, and share via open recipe codes.
- **Vinyl Turntable 2D Spatial Soundstage & AGSL Optical Droplets**: Built with Jetpack Compose Canvas and `RuntimeShader` (AGSL). Drag droplets to control equal-power stereo panning, inverse-square distance attenuation, and air-absorption high-frequency low-pass filtering in real time. Enable turntable rotation for dynamic orbiting spatialization, backed by fixed-resolution offscreen texture caching for smooth high-FPS rendering.
- **Smooth Playback & Scene Transitions**: Configurable cosine S-curve fade-in/fade-out durations for both play/pause and record switching, unified master volume control, and scheduled auto-switching (3/5/10/20 min presets or custom intervals).
- **Open Soundscape Recipes**: Encode the current spatial mix or custom synth patch into a compact `RESONA1:` short code or JSON. Share and discover community patches in [GitHub Discussions](https://github.com/JJJJJacobbbbb/resona/discussions).
- **Deep Android System Integration**:
  - `Media3 (MediaSessionService)` foreground playback service with lock-screen controls, headset media button support, and Android 14+ compliance.
  - `AudioFocus` auto-ducking and automatic pause when headphones disconnect (`ACTION_AUDIO_BECOMING_NOISY`).
  - Sleep timer (with smooth end fade-out) and Pomodoro focus timer (procedurally synthesized singing bowl chime + 7-day focus statistics chart).
  - Jetpack Glance home screen widget and Quick Settings tile (`TileService`).
- **Privacy-First & Offline-First**: Requests no unnecessary permissions (no network, storage, or location access). All synthesis and data stay strictly on-device.

### Module Architecture

| Module | Responsibility | Dependencies |
| :--- | :--- | :--- |
| `:core:dsp` | Pure JVM real-time DSP synthesizers, 5-module custom synth engine, biquad filters, 2D spatial panning, and lock-free mixing | Zero Android dependencies |
| `:core:audio` | Dedicated high-priority `AudioTrack` thread, `AudioFocus`, cosine fade/crossfade, timers, and Media3 foreground service | `:core:dsp` only |
| `:core:data` | Room database (v2), DataStore preferences, and open recipe JSON / short-code codec | `:core:dsp` only |
| `:app` | Jetpack Compose UI, 2D vinyl soundstage & AGSL droplet rendering, Sound Workshop, Glance widget, and Quick Settings tile | All three core modules |

### Build & Test Locally

Requirements: JDK 17, Android Studio Ladybug (2024.2+) or Gradle 8.9+, Android SDK 35 (`minSdk = 26`).

```bash
# Run pure JVM DSP engine and recipe codec unit tests
gradle :core:dsp:test :core:data:testDebugUnitTest

# Build Debug APK
gradle :app:assembleDebug

# Build Release APK with R8 minification & resource shrinking
gradle :app:assembleRelease
```

> Note: This repository is built with system Gradle 8.9. If you prefer `./gradlew`, run `gradle wrapper --gradle-version 8.9` locally to generate the wrapper scripts.

### License

Licensed under the [Apache License 2.0](LICENSE).
