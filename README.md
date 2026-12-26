# LiteSearch

极简轻量级 Android MCP + 网页聚合搜索引擎。使用 Kotlin + Jetpack Compose + Material 3 开发，零第三方网络依赖，无广告、无冗余文字，Release 安装包约 1.4 MB。

## 支持引擎

- **MCP 引擎**（支持聚合去重与单选）：Exa MCP、Firecrawl、AnySearch、Keenable
- **网页引擎**（App 内 WebView 直开）：百度、谷歌、必应

## 交互特点

- **极简界面**：首页下移至单手拇指舒适区，去除多余小字与外露标签；**长按搜索框左侧图标**即可随时切换引擎（聚合 / 4 个 MCP / 百度 / 谷歌 / 必应）。
- **App 内浏览**：点击搜索结果或使用网页引擎搜索时，直接通过内置 WebView 打开，不跳转外部浏览器。
- **Providers 管理**：右上角图标进入精简设置面板，支持开关、测速、API Key 与自定义 Endpoint。
- **系统集成**：支持划词搜索（`PROCESS_TEXT`）、分享搜索（`SEND`）、深浅色自动跟随。

## 构建

```bash
export JAVA_HOME="D:/AAA-Tools/jdk21"
export ANDROID_HOME="D:/AAA-Tools/android-sdk"
export GRADLE_USER_HOME="D:/AAA-Tools/gradle/.gradle"

gradle testDebugUnitTest assembleRelease
```

## License

[![License: MITNC-1.1](https://img.shields.io/badge/License-MITNC--1.1-red.svg)](https://github.com/the-shop/mitnc/blob/v1.1/LICENSE)

Licensed under the [MIT + No Capture License (MITNC-1.1)](LICENSE) (`LicenseRef-MITNC-1.1`).
