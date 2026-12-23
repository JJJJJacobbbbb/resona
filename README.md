# Resona

**零音频素材、100% 实时程序化合成（Procedural DSP）的开源 2D 空间白噪音与专注声景 Android 应用。**

Resona 不内置任何 MP3/WAV 音频文件。所有细雨、山风、远雷、海浪、壁炉、溪流、白/粉红/布朗噪音、黑胶底噪、藏式颂钵、氛围和弦、双耳节拍以及自定义模块化音源，全部由纯 Kotlin DSP 引擎在手机端实时演算生成，彻底消除循环接缝与版权依赖，支持完全离线运行与零闭源构建。

## 核心特性（v4.0.6）

- **13 种内置程序化声源**：覆盖气象、自然生态、色彩噪音、器乐质感与双耳脑波节拍，底层无锁多轨混音 + `tanh` 软限幅防削波。
- **5 模块自定义声音工坊（`CUSTOM_SYNTH`）**：支持从零或基于内置声源派生自定义音色，实时试听、保存至本地库，并通过开放配方口令分享。
- **黑胶转盘 2D 空间声场与 AGSL 光学水滴**：基于 Jetpack Compose Canvas 与 RuntimeShader（AGSL），拖拽水滴即可实时控制等功率立体声声像、反平方距离衰减与空气高频吸收低通滤波；开启转盘环绕后声源随唱片旋转动态环绕，支持固定分辨率离屏纹理缓存以保持高帧率流畅度。
- **平滑播放与切歌过渡**：支持自定义「开始与暂停渐入渐出」及「切换唱片渐入渐出」时长（余弦 S 曲线），统一主音量与定时自动切换唱片（支持 3/5/10/20 分钟及自定义间隔）。
- **开放声景配方**：一键将当前声场或自制音源编码为 `RESONA1:` 短口令或 JSON，便于社区分享与一键导入。
- **系统级完整集成**：
  - `Media3 (MediaSessionService)` 前台播放服务，支持锁屏控制、耳机线控、Android 14+ 合规。
  - `AudioFocus` 自动闪避（Ducking）与耳机拔出自动暂停（`ACTION_AUDIO_BECOMING_NOISY`）。
  - 助眠定时（末尾平滑淡出）与番茄专注钟（算法颂钵提示音 + 7 日统计图表）。
  - Jetpack Glance 桌面小组件与下拉状态栏快捷磁贴（`TileService`）。
- **隐私友好**：无网络、存储、定位等非必要权限，所有合成与数据均在设备本地完成。

## 模块架构

| 模块 | 职责 | 依赖关系 |
| :--- | :--- | :--- |
| `:core:dsp` | 纯 JVM 实时 DSP 合成器、5 模块自定义合成引擎、双二阶滤波器、2D 空间声像与无锁混音 | 零 Android 依赖 |
| `:core:audio` | 独立高优先级 `AudioTrack` 线程、`AudioFocus`、余弦淡入淡出与交叉淡化、定时器与 Media3 前台服务 | 仅依赖 `:core:dsp` |
| `:core:data` | Room 数据库（v2）、DataStore 偏好、开放配方 JSON/短口令编解码 | 仅依赖 `:core:dsp` |
| `:app` | Compose UI、黑胶 2D 声场与 AGSL 水滴渲染、声音工坊、Glance 微件与快捷磁贴 | 依赖以上三个核心模块 |

## 本地构建与测试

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

## 开源许可

本项目采用 [Apache License 2.0](LICENSE) 开源许可。
