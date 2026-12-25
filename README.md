# LiteSearch

极简轻量级 Android MCP 聚合搜索引擎，将四个远程 MCP 搜索服务直接转化为开箱即用的移动端搜索引擎。使用 Kotlin + Jetpack Compose + Material 3 开发，零第三方网络依赖，无广告、无多余功能，Release 安装包仅 ~1.4 MB。

## 支持的 MCP 搜索引擎

| 引擎 | 默认 MCP Endpoint | 工具 | Keyless 免费使用 |
| --- | --- | --- | --- |
| **Exa MCP** | `https://mcp.exa.ai/mcp` | `web_search_exa` | 支持（可选 API Key） |
| **Firecrawl** | `https://mcp.firecrawl.dev/v2/mcp` | `firecrawl_search` | 推荐填入免费 API Key |
| **AnySearch** | `https://api.anysearch.com/mcp` | `search` | 支持（可选 API Key） |
| **Keenable** | `https://api.keenable.ai/mcp` | `search_web_pages` | 支持（可选 API Key） |

## 主要功能

- **聚合 + 单引擎切换**：默认并行请求所有已启用引擎，结果流式呈现，并按规范化 URL 自动去重与 RRF 融合排序（多引擎共同命中的结果自动置顶并标注来源标签）；也可点击顶部标签一键切换至任意单一引擎（按需请求或即时筛选）。
- **轻量原生 MCP 协议客户端**：内置 MCP Streamable HTTP (`2025-03-26`) 客户端，完整支持 `initialize` / `mcp-session-id` 会话握手、`notifications/initialized`、`tools/list`、`tools/call` 以及 JSON / SSE (`text/event-stream`) 双格式解析。
- **Search Providers 管理面板**：支持开关每个引擎、查看实时连接状态与延迟测试、配置可选 API Key 及自定义 MCP Endpoint。
- **系统级搜索集成**：支持通过系统文本划选菜单（`PROCESS_TEXT`）、系统分享（`SEND`）以及 `WEB_SEARCH` 直接拉起 LiteSearch 搜索；点击结果跳转系统浏览器，长按复制链接；本地保留最近 8 条搜索历史。
- **极简外观**：浅色 / 深色自动跟随系统，适配全面屏 Edge-to-Edge，兼容 Android 8.0+（`minSdk = 26`，`targetSdk = 36`，`compileSdk = 37`）。

## 构建与测试

```bash
export JAVA_HOME="D:/AAA-Tools/jdk21"
export ANDROID_HOME="D:/AAA-Tools/android-sdk"
export GRADLE_USER_HOME="D:/AAA-Tools/gradle/.gradle"

# 运行单元测试并构建 Debug / Release APK
gradle testDebugUnitTest assembleDebug assembleRelease
```

产物路径：
- Debug：`app/build/outputs/apk/debug/app-debug.apk`
- Release：`app/build/outputs/apk/release/app-release.apk`
