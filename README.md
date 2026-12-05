# B站搜索身份改写

面向 `tv.danmaku.bili` 的经典 Xposed/LSPosed 模块，API 版本声明为 102。

## 分析结论

当前手机使用的哔哩哔哩为 `8.3.0`（`8030200`）。

- 国内版主搜索入口是
  `com.bilibili.search2.result.BiliMainSearchResultDataLoader`。
- 国内版使用
  `com.bapis.bilibili.polymer.app.search.v1.SearchAllRequest`。
- 国际版 `com.bstar.intl` 3.83.1 使用
  `com.bapis.bilibili.intl.app.interfaces.v1.SearchReq` 和
  `SearchTypeReq`，同样连接 `grpc.biliapi.net`。
- 对国内版 APK 全量搜索“药娘”没有命中，因此不是 APK 内写死的
  本地关键词黑名单。屏蔽发生在远程接口或服务端策略层。

模块据此只改变搜索请求的客户端身份，不修改搜索框文字，也不尝试过滤
客户端结果。

## Hook 路径

| 层 | 类/方法 | 处理 |
| --- | --- | --- |
| 搜索入口 | `com.bilibili.search2.result.BiliMainSearchResultDataLoader.f/g` | 建立搜索请求作用域 |
| gRPC 元数据 | `r51.a.n()` | 将 `Metadata.mobi_app` 改为 `bstar_a` |
| gRPC 设备信息 | `r51.a.k()` | 将 `Device.mobi_app` 改为 `bstar_a` |
| gRPC 调用包装 | `x51.a` / `x51.a$a.e` | 仅对 `SearchAll` 等搜索 RPC 打开作用域 |
| HTTP/1.1 | `l61.a.intercept` | 识别搜索 URL 并打开作用域 |
| REST 公共参数 | `DefaultRequestInterceptor.addCommonParam(Map)` | 搜索时改写 `mobi_app`、`channel` 和 `build` |

新版国际版 6.10.0 使用 `MOBI_APP=android_i` 和
`FAWKES_APP_KEY=android_i`，设备 AppId 为 `14`。旧白版
`com.bstar.intl` 3.83.1 才使用 `bstar_a`。

所有身份改写都有请求作用域限制，不修改播放、账号、心跳等无关请求。

## 构建

```powershell
.\gradlew.bat test assembleDebug
```

产物位于：

```text
app\build\outputs\apk\debug\app-debug.apk
```

## 使用

1. 安装 `app-debug.apk`。
2. 在 LSPosed 中启用模块。
3. 作用域勾选哔哩哔哩 `tv.danmaku.bili`。
4. 强制停止哔哩哔哩并重新打开。
5. 搜索后过滤 LSPosed 日志中的 `BiliSearchUnlock`。

日志中应能看到搜索作用域及 `rewrote n/k` 行。

模块应用内提供两个独立开关：

- **启用搜索增强**：默认开，控制国际版身份改写。
- **无结果时打开国际版**：默认关，仅在 `SearchAll` 返回 0 条时跳转到
  `com.bilibili.app.in`。

## 版本限制

本模块按哔哩哔哩 `8.3.0` 的混淆名校准。升级宿主后，如果日志只剩
“hooks installed”，没有再出现 `gRPC identity providers hooked` 或
`HTTP/1.1 search scope hooked`，说明类名已漂移，需要重新分析。

国内版和国际版的主搜索协议结构不同。模块先用 `bstar_a` 身份请求国内版
原接口；若 `SearchAll` 仍返回 0 条，则通过导出的
`android.intent.action.SEARCH` 入口把相同关键词优先交给
`com.bilibili.app.in`，其次才尝试 `com.bstar.intl`。

这条回退链复用国际版自己的请求、鉴权和结果解析，避免在国内版进程中
重新实现整套国际版 gRPC 模型。
