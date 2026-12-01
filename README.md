# SIPTV · Android 原生 IPTV 空壳播放器

一个**不内置任何直播源**的 Android 原生 IPTV 播放器。App 本身是"空壳"：安装后频道列表为空，需要你导入自己的 M3U / M3U8 直播源与 XMLTV 电子节目单（EPG），才能正常使用。

> **免责声明**
> 本项目仅提供播放与解析能力，不提供、不分发、不代理任何频道内容。使用前请自行确认所导入直播源与节目单的合法性，因使用第三方内容产生的一切后果由使用者自行承担。

---

## 1. 功能概览

### 频道管理
- 导入 M3U / M3U8 / TXT 直播源（本地文件或网络地址）
- 解析 `#EXTINF` 属性：`tvg-id`、`tvg-logo`、`group-title`、`tvg-name`
- 兼容 `#EXTGRP` 分组标签与「名称,地址」的简易 TXT 格式
- 自动去重、按源中顺序生成分组，支持分组筛选、关键字搜索、自定义排序
- 收藏、播放历史（记录时长与最后观看位置）

### 电子节目单（EPG）
- 导入 XMLTV 格式 EPG（`.xml` / `.xml.gz`）
- 流式解析（`XmlPullParser`），支持 `20261130120000 +0800`、无时区、`Z` 等多种时间写法，统一转 UTC 毫秒入库、按本地时区展示
- 导入 XMLTV 后按 `tvg-id` / `channelId` / 频道名称三级自动匹配，节目单直接显示，无需手工关联
- 播放页底部展示当前节目与进度、下一个节目，可查看全天节目单

### 播放器（Media3 ExoPlayer）
- 真实播放 HLS（m3u8）、TS（MPEG-TS）等直播流，基于 OkHttp 数据源
- 播放信息面板：分辨率、帧率、码率、视频/音频编码、采样率、声道数
- HDR 类型识别：Dolby Vision / HDR10 / HLG / SDR（基于 `Format.codecs` 与 `ColorInfo.colorTransfer`），并读取设备 `Display.getHdrCapabilities()` 展示本机支持情况
- 音轨切换、内嵌字幕切换、外部 SRT/VTT 字幕导入（SAF 选取后复制到应用私有目录）
- 字幕样式：字号、文字颜色、描边、背景不透明度、垂直位置
- 画面比例：适应 / 填充 / 裁剪（对应 `RESIZE_MODE_FIT/FILL/ZOOM`）
- 手势：单击显示/隐藏控制栏、双击播放暂停、左右半屏上下滑动调节亮度 / 音量
- 控制栏锁定、横屏自动沉浸式、上一频道 / 下一频道、频道列表抽屉

### 设置
- 解码模式：优先硬件 / 优先软件（软件解码通过自定义 `MediaCodecSelector` 把 `c2.android.*`、`OMX.google.*` 软解器排在前面；若设备无软解能力则该选项不可用并给出提示）
- 缓冲时长、网络超时、自动播放上次频道、默认画面比例
- 主题：浅色（默认）/ 深色 / 跟随系统
- 应用语言：跟随系统 / 简体中文 / English（基于 `AppCompatDelegate#setApplicationLocales` 与 `localeConfig`）

---

## 2. 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 / UI | Kotlin 2.0.21 · Jetpack Compose（Material 3） |
| 架构 | MVVM + Repository，单向数据流（`StateFlow`） |
| 播放 | Media3 ExoPlayer 1.4.1（exoplayer / exoplayer-hls / ui / datasource-okhttp） |
| 本地存储 | Room 2.6.1（KSP）· DataStore Preferences 1.1.1 |
| 网络 | OkHttp 4.12.0 |
| 图片 | Coil 2.7.0 |
| 导航 | Navigation-Compose 2.8.4 |
| 构建 | AGP 8.7.3 · Gradle 8.9 · JDK 17 · compileSdk/targetSdk 35 · minSdk 26 |

---

## 3. 目录结构

```
app/src/main/java/com/iptv/player/
├── IptvApplication.kt / MainActivity.kt      # 入口，主题与语言应用
├── core/
│   ├── designsystem/theme/                    # 颜色 / 字体 / 形状 / 间距（统一设计令牌）
│   ├── media/                                 # HdrDetection、DecoderCapabilities
│   └── util/                                  # AppLanguage
├── data/
│   ├── local/                                 # Room 实体、DAO、数据库、SettingsDataStore
│   ├── network/SourceDownloader.kt            # OkHttp 下载（超时、gzip、40MB 上限）
│   ├── parser/                                # M3uParser、XmltvParser
│   └── repository/                            # Source/Channel/Epg 仓库实现 + Mappers
├── domain/
│   ├── model/                                 # 领域模型（SourceType、ChannelSort、Preferences…）
│   └── repository/                            # 仓库接口（ImportResult 等）
├── di/                                        # AppContainer（手写 DI）+ AppViewModels 工厂
├── feature/
│   ├── channel/ source/ config/ epg/ profile/ # 各页面 ViewModel + Screen
│   └── player/                                # PlayerActivity、PlayerScreen、PlayerViewModel、PlayerSheets
└── ui/components, ui/navigation               # 通用组件、路由与底部导航
```

**为什么是单 module？** 这是一个规模可控的单端应用，把 `core / data / domain / feature` 做成包级分层已足够隔离边界；多 Gradle module 会显著拉长构建时间，对本项目收益有限。

**为什么不用 Hilt？** 首版用 `AppContainer`（Application 作用域）+ `AppViewModels` 工厂手写依赖注入，避免 KSP/Hilt 带来的构建复杂度。仓库接口与实现已分离，后续替换为 Hilt 只需替换 `di/` 层。

---

## 4. 数据库（Room，9 张表）

`live_source`、`channel`、`channel_group`、`epg_source`、`epg_channel`、`epg_program`、`favorite`、`playback_history`、`app_settings`。

- 外键均带级联删除，删除播放源会连带清理其频道、收藏与历史
- EPG 仅保留「近 1 天 ~ 未来 7 天」的节目，控制数据体积
- 直播源刷新采用「按 streamUrl 匹配更新、保留收藏与 EPG 映射、删除已消失频道」，不做整表重删

---

## 5. 构建

### 环境要求
- JDK 17（`JAVA_HOME` 指向 JDK 17）
- Android SDK Platform 35 + Build-Tools 35.0.0
- Gradle 8.9（仓库已包含 wrapper）

### 步骤
```bash
# 1. 指定 SDK 路径（local.properties 不入库）
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# 2. 编译 Debug 包
./gradlew assembleDebug --no-daemon
```
产物：`app/build/outputs/apk/debug/app-debug.apk`

安装：
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 6. 使用流程

1. **添加** → 导入 M3U 直播源（本地文件或 URL）
2. **配置** → 导入 XMLTV 节目单：导入成功后会自动按 tvg-id / 频道名匹配一次，播放时会再兜底匹配一次，节目单直接显示在播放页下方，不需要再手工做频道关联
3. **频道** → 浏览分组与频道，点选任意频道进入播放
4. 播放页右上角「信息」查看真实码流参数，「字幕/清晰度/音轨」切换轨道
5. 支持的源协议：`http/https`（HLS / DASH / MPEG-TS / MP4）、`rtsp://`、`udp://` 与 `rtp://`（组播 MPEG-TS，含 RTP 头剥离）

---

## 7. 已知限制

- **HDR10+ 无法判定**：Android 公开 API 不暴露 `ST 2094-40` 动态元数据，因此只能识别到 HDR10，HDR10+ 会被报告为 HDR10，本项目不做猜测性标注。
- **HDR 实际输出方式不可控**：HDR→SDR 的映射由系统与显示设备决定，应用无法读取当前是否真正以 HDR 输出，UI 中对此有明确说明。
- **UDP 组播依赖网络环境**：需设备与组播源在同一可路由网络（常见为运营商内网 / 组播 VLAN），跨公网不可达；Wi-Fi 下已申请 `MulticastLock`。
- **直播源的帧率/码率多为实测值**：`rtsp` / `udp` / 裸 TS 等源的 SDP 与 Format 通常不带帧率、码率，信息面板直接显示实测值（帧率取解码器每渲染一帧递增的帧数计数换算，码率取真实读取字节约 3 秒一档实时刷新），不是流内声明的静态值。
- **部分私有流协议不支持**：不包含自定义加密或私有 DRM 的源。
- **EPG 依赖源提供方**：XMLTV 缺失 `tvg-id` 或频道命名差异较大时，自动匹配可能落空，此时播放页节目单显示为空态提示。
- **应用语言**：Android 13 以下由系统决定，`localeConfig` 的语言列表仅在支持的版本上生效。

---

## 8. 许可

本项目代码可自由学习与二次开发；所有直播源与节目单内容版权归各自提供方所有。
