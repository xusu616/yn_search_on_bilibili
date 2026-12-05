# 在国内版B站搜到小药娘

面向 `tv.danmaku.bili` 的经典 Xposed/LSPosed 模块，API 版本声明为 102 

## 分析结论

当前手机使用的哔哩哔哩为 `8.3.0`（`8030200`） 

- 国内版主搜索入口是
  `com.bilibili.search2.result.BiliMainSearchResultDataLoader` 
- 国内版使用
  `com.bapis.bilibili.polymer.app.search.v1.SearchAllRequest` 
- 国际版 `com.bstar.intl` 3.83.1 使用
  `com.bapis.bilibili.intl.app.interfaces.v1.SearchReq` 和
  `SearchTypeReq`，同样连接 `grpc.biliapi.net` 
- 新版国际版 `com.bilibili.app.in` 6.10.0 已改回主站搜索体系，
  其搜索 Activity 同样是 `com.bilibili.search2.main.BiliMainSearchActivity` 
- 对国内版 APK 全量搜索“药娘”没有命中，因此不是 APK 内写死的
  本地关键词黑名单 屏蔽发生在远程接口或服务端策略层 

模块据此只改变搜索请求的客户端身份，不修改搜索框文字，也不尝试过滤
客户端结果 

## Hook 路径

| 层 | 类/方法 | 处理 |
| --- | --- | --- |
| 搜索入口 | `com.bilibili.search2.result.BiliMainSearchResultDataLoader.f/g` | 建立搜索请求作用域 |
| gRPC 元数据 | `r51.a.n()` | 改写为 `android_i`、`build=9220200`、`channel=google` |
| gRPC 设备信息 | `r51.a.k()` | 同步改写 `appId=14`、版本名 `6.10.0` |
| gRPC 调用包装 | `x51.a` / `x51.a$a.e` | 仅对 `SearchAll` 等搜索 RPC 打开作用域 |
| HTTP/1.1 | `l61.a.intercept` | 识别搜索 URL 并打开作用域 |
| REST 公共参数 | `DefaultRequestInterceptor.addCommonParam(Map)` | 搜索时改写 `mobi_app`、`channel` 和 `build` |

新版国际版 6.10.0 使用 `MOBI_APP=android_i` 和
`FAWKES_APP_KEY=android_i`，设备 AppId 为 `14` 旧白版
`com.bstar.intl` 3.83.1 才使用 `bstar_a` 

所有身份改写都有请求作用域限制，不修改播放、账号、心跳等无关请求 

在当前国内版 8.3.0 和新版国际版 6.10.0 的组合上实测，
`SearchAll` 可直接返回 20 条结果 国际版 App 回退因此不是默认路径 

## 构建

```powershell
.\gradlew.bat test assembleDebug
```

产物位于：

```text
app\build\outputs\apk\debug\app-debug.apk
```

## 使用

1. 安装 `app-debug.apk` 
2. 在 LSPosed 中启用模块 
3. 作用域勾选哔哩哔哩 `tv.danmaku.bili` 
4. 强制停止哔哩哔哩并重新打开 
5. 搜索后过滤 LSPosed 日志中的 `BiliSearchUnlock` 

日志中应能看到搜索作用域及 `rewrote n/k` 行 

模块应用内提供四个开关

- **启用搜索增强**：默认开，控制国际版身份改写 
- **无结果时打开国际版**：默认关，仅在 `SearchAll` 返回 0 条时跳转到
  `com.bilibili.app.in` 
- **保留热搜和搜索历史**默认开，搜索页请求沿用国内版身份，历史入口由
  国内版搜索页和本地记录管理。关闭后恢复搜索页身份改写。
- **默认展开搜索历史**默认关，开启后进入搜索页时展开历史，仍可手动收起。
  此开关独立于搜索增强，兼容当前 8.3.0 的两种历史布局。

## 版本限制

本模块按哔哩哔哩 `8.3.0` 的混淆名校准 升级宿主后，如果日志只剩
“hooks installed”，没有再出现 `gRPC identity providers hooked` 或
`HTTP/1.1 search scope hooked`，说明类名已漂移，需要重新分析 

旧版国际白版的 `SearchReq/SearchResp` 与国内版结构不同，直接复制其
gRPC 模型需要额外协议转换；网页端 `bilibili.tv` 也会按地区和风控策略
返回 `10003003` 或 `412` 这些替代路径都保留在问题和设置说明中，
但默认不依赖它们 

若 `SearchAll` 仍返回 0 条，可手动开启“无结果时打开国际版” 模块会
通过导出的 `android.intent.action.SEARCH` 入口把相同关键词优先交给
`com.bilibili.app.in`，其次才尝试旧的 `com.bstar.intl` 该回退默认关闭，
开启后失败时仍可恢复为纯国内搜索行为 
