<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" width="120" height="120" alt="17PLUS-WearOS">

# 17PLUS-WearOS

### 17PLUS 闵智作业平台增强插件 · Wear OS 远程控制端

[](https://developer.android.com/wear)
[](https://developer.android.com/jetpack/androidx/releases/wear-compose-m3)
[](https://www.apache.org/licenses/LICENSE-2.0)

</div>

## 简介

**17PLUS-WearOS** 是 [17PLUS](https://www.google.com/search?q=https://github.com/SatinAu-Zelynn/17PLUS) 浏览器扩展的配套独立 Wear OS 手表应用，通过 **缎金账号**（[account.satinau.cn](https://www.google.com/search?q=https://account.satinau.cn/)）实现电脑浏览器扩展与手表端之间的云端同步，支持在抬腕间快速远程开关名单修改、切换模式以及增删改班级学生名单。

## 核心特性

- **原生 Material 3 Expressive (MD3E) 设计**：基于 Google 官方最新 `androidx.wear.compose:compose-material3` 构建，完整适配 `AppScaffold`、`ScreenScaffold`、`TransformingLazyColumn` 与底部贴边 `EdgeButton`，专为圆形表盘交互优化。
- **动态粒子云扫码登录**：内置与缎金账号网页端 100% 光学协议一致的 4 帧 30-bit CRC-12 3D 流体粒子云渲染器，扫码期间自动保持最高亮度与屏幕常亮，手机打开账号中心「扫码登录」对准表盘即可无密码安全登录。
- **远程控台与名单管理**：
  - 一键远程开关「启用名单修改」
  - 快速切换「完全替换」与「增删改」模式
  - 查看电脑端自动同步的班级与学生原名单，支持点按快速隐藏/恢复学生、通过 Wear OS 原生语音/键盘输入添加新学生，以及一键重置本班名单
- **独立运行**：支持独立 Wear OS 模式，手表连网即可直接与云端同步，无需常驻手机配套 App。

## 系统与环境要求

- **手表系统**：Wear OS 5.0（Android 14 / API 34）及以上
- **配套扩展**：需在电脑端安装并登录 [17PLUS 扩展](https://www.google.com/search?q=https://microsoftedge.microsoft.com/addons/detail/17plus/knmblgbbkmgbeapohpoemnahfhbagcon%3Fhl%3Dzh-CN)（`v0.2.0` 及以上），并在扩展「账号」页开启「远程管理名单 (WearOS)」

## 快速使用

1. **登录手表端**：打开手表上的 **17PLUS 控台**，表盘将自动显示动态粒子云。
2. **手机扫码授权**：在手机浏览器登录 [缎金账号中心](https://www.google.com/search?q=https://account.satinau.cn/)，点击「扫码登录」对准手表屏幕完成授权确认。
3. **同步与远程控制**：
   - 在电脑浏览器打开作业平台后，17PLUS 扩展会自动捕获班级原始名单并同步至云端。
   - 在手表控台点击底部 **「立即同步」**，即可随时远程开关名单修改或调整各班学生名单。

## 安装方式

### 方式一：通过 ADB 安装 APK

1. 在手表 **设置 → 系统 → 关于 → 版本号** 连续点击 7 次开启开发者选项。
2. 进入 **开发者选项**，开启 **ADB 调试** 与 **无线调试**，配对并连接电脑：
   ```bash
   adb pair <手表IP>:<配对端口>
   adb connect <手表IP>:<调试端口>
   ```
3. 安装 APK：
   ```bash
   adb install -r app-release.apk
   ```

### 方式二：自行编译构建

1. 使用最新版 **Android Studio** 打开本仓库目录（需要 Android SDK Platform 35 与 JDK 17–24）。
2. 连接已开启无线调试的 Wear OS 5+ 手表，直接点击 **Run** 即可编译安装；或通过 **Build → Generate Signed App Bundle / APK...** 导出正式签名版 `app-release.apk`。

## 技术栈

| 模块 | 选型 |
| :--- | :--- |
| 语言与 UI | Kotlin + Jetpack Compose for Wear OS + Material 3 Expressive (`compose-material3`) |
| 架构模式 | 单 Activity + UDF（ViewModel + `StateFlow` + Repository） |
| 本地存储 | Jetpack DataStore (`datastore-preferences`) |
| 网络与序列化 | OkHttp + `kotlinx-serialization-json` |
| 认证与同步后端 | 缎金账号中心（Cloudflare Workers + D1 + KV） |

## 相关项目

- **17PLUS 浏览器扩展**：[GitHub](https://www.google.com/search?q=https://github.com/SatinAu-Zelynn/17PLUS) · [Edge 扩展商店](https://www.google.com/search?q=https://microsoftedge.microsoft.com/addons/detail/17plus/knmblgbbkmgbeapohpoemnahfhbagcon%3Fhl%3Dzh-CN)
- **缎金账号中心**：[account.satinau.cn](https://www.google.com/search?q=https://account.satinau.cn/)
- **作者主页**：[缎金SatinAuの小站](https://satinau.cn/)