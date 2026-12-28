# LiteSearch

极简轻量级 Android MCP + 网页聚合搜索引擎。使用 Kotlin + Jetpack Compose + Material 3 开发，零第三方网络依赖，无广告、无冗余文字，Release 安装包约 1.5 MB。

## 支持引擎

- **MCP 引擎**（支持聚合去重与单选）：Exa MCP、Firecrawl、AnySearch、Keenable
- **网页引擎**（App 内浏览器直开）：百度、谷歌、必应

## 交互特点

- **极简界面**：首页下移至单手拇指舒适区，去除多余小字与外露标签；**长按搜索框左侧图标**即可随时切换引擎（聚合 / 4 个 MCP / 百度 / 谷歌 / 必应）。
- **内置浏览器**：
  - 顶部地址栏可直接输入网址或搜索词（网址自动补全 `https://`，搜索词沿用当前网页引擎，未选网页引擎时按语言使用百度/谷歌）
  - 底部导航：后退、前进、刷新/停止、下载管理（带活动任务角标）
  - 菜单：分享、复制链接、在外部浏览器打开、桌面版网站
  - 加载进度、主页面加载失败重试、`window.open` 弹窗接管、文件选择上传（`<input type=file>`）
- **内置多线程下载器**：
  - HTTP Range 多线程分片下载（按文件大小自动 1~6 线程），支持断点续传、暂停/恢复、取消与重试
  - 自动携带 WebView 的 Cookie、User-Agent、Referer，支持 `Content-Disposition` 文件名
  - 支持 `http/https`、`data:`、`blob:` 下载；文件保存到系统「下载」目录（Android 10+ 使用 MediaStore）
  - 前台服务常驻 + 通知栏进度（暂停/取消/重试），App 内下载列表支持进度、速度、打开、删除
  - 下载 APK 可直接调起系统安装器（未授权时引导开启未知来源安装权限）
- **Providers 管理**：右上角图标进入精简设置面板，支持开关、测速、API Key 与自定义 Endpoint。
- **系统集成**：支持划词搜索（`PROCESS_TEXT`）、分享搜索（`SEND`）、深浅色自动跟随。

## 开源致谢

多线程下载核心改编自 [SFDownloader](https://github.com/Verevka-Paganini/SFDownloader)（MIT License），详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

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
