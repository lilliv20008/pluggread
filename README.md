# pluggread

安卓轻小说阅读器：界面按 iOS 的设计语言自绘，数据来自轻小说文库（wenku8）。纯 framework Java + Canvas 自绘，**没有任何第三方依赖**，也不需要 Gradle。

![icon](app/res/mipmap-xxxhdpi/ic_launcher.png)

- 当前版本：**0.10**（versionCode 37），最低 Android 7.0 (API 24)，targetSdk 34
- 安装包：见 [Releases](../../releases)，文件名 `pluggread-<版本>.apk`
- 包名：`com.yg.lightread`（覆盖安装可保留书架、登录态与阅读进度）

## 功能

- **书架**：三列网格，封面圆角、进度条、"第 x/y 章 · 作者"副行；长按可移出
- **书库**：分类胶囊 + 搜索（书名/作者两种范围，直接输书号也能跳转）
- **排行榜**：站点六个榜（总点击 / 总推荐 / 月点击 / 周点击 / 日点击 / 最近更新），按钮上直接显示当前榜名
- **筛选**：连载状态（全部 / 连载中 / 已完结）+ 字数（不限 / 30 万 / 60 万 / 100 万以上），本地即时过滤，不重新请求，列表上方显示「筛出 M / N 本」
- **阅读**：段落级分页（每段一个 `StaticLayout`，行距只作用于行内）、衬线/无衬线/等宽三选、字号、行距、段距、四种阅读底色（跟随主题/白/米黄/墨/纯黑）、亮度跟随系统、音量键翻页、三种翻页动画（无 / 淡入 / 滑动）、页码
- **划词**：长按选词、拖手柄扩选、复制，选中/手柄/胶囊菜单都是自绘
- **登录**：内置浏览器内核走站点登录页（含验证码），登录态与 Cookie 双向回写
- **诊断**：我的 → 关于 → 搜索诊断 / 崩溃日志，出问题可以直接复制出来

## 站点请求被挡时怎么办

轻小说文库对非浏览器栈的请求会返回一个 42 字节的占位页（`<html><body><h1>Welcome</h1></body></html>`），换编码、换方法、带登录 Cookie 都一样——拦截发生在 TLS/指纹层，和请求参数无关。所以这个 App 把**浏览器内核当作搜索/分类/封面的后端**：

| 层 | 做法 |
|---|---|
| 搜索 | 普通请求判定为占位页后，自动起一个 2×2、全透明的 `WebView` 加载同一条搜索地址，轮询页面里的 `/book/N.htm` 链接，抓到就关掉并铺进列表（`WebSearchEngine`） |
| 分类 | 同一套内核，`runUrl` 直接加载 `articlelist.php` |
| 排行榜 | 同一套内核，加载 `/modules/article/toplist.php?t=<key>`；六种榜共用这条兜底 |
| 封面 | 搜索结果行里没有图片，封面只印在详情页：`CoverFetch` 按顺序在后台打开每本书的详情页，抠出最大的图（过滤 logo/图标/横幅），抓一张换一张 |
| 详情 | `/book/N.htm` 也被挡时，错误卡提供「在浏览器打开」，直接在内核里看原站页面 |
| Cookie | 内核抓完 `flush` 并回写 `Store`，内核里过的验证和登录态留给后续普通请求 |

## 构建

不需要 Gradle，一条命令：

```bash
SDK=/path/to/AndroidSdk VERSION_NAME=0.10 VERSION_CODE=37 bash build/build.sh
```

流水线：`aapt2 compile → aapt2 link → javac → d8 → build/pack.py（塞 dex + 4 字节对齐）→ zipalign + apksigner`。
`d8`/`apksigner` 会回落到 `lib/*.jar`，arm64 机器只要 aapt2 是 arm64 版即可。

版本号由脚本写进 `AndroidManifest.xml` 再打包（aapt2 以清单为准，只传 `--version-code` 不生效）。

## 目录

```
app/            清单、资源、mipmap 图标
src/com/yg/lightread/
  MainActivity  DetailActivity  ReaderActivity      三个主界面
  LibraryTab    StoreTab      MeTab                三个标签页
  ReaderView                                         阅读器：分页 / 翻页动画 / 划词
  WebSearchEngine  CoverFetch  WebSearchActivity    浏览器内核兜底
  Wenku  Net  Jobs  Store  Login  Models            网络 / 线程 / 偏好 / 账号 / 数据
  Ui  Widgets  Icons  Covers  Sheet  Segmented       设计系统与控件
build/          构建脚本
test/           loginflow（仿真站点跑网络层）、uiflow（Robolectric 界面用例）
```

## 测试

```bash
cd test/loginflow && bash run.sh     # 仿真站点：登录 / 搜索 / 分页 4 个场景
cd test/uiflow   && bash run.sh      # Robolectric：分页、界面、登录、书架、动画
```

## 已知限制

- 正文 GBK 解码按「响应头 → meta → 兜底」三级判断，个别镜像声明错误仍可能乱码。
- 目录一次解析全书，几千章的连载首次打开详情要一两秒。
- 隐藏`WebView` 抓取受设备 WebView 版本和站点风控影响；第一次搜索等 40 秒仍空时，界面上会给出失败原因。
- 部分镜像/图床被墙时，封面退回按书名分色的占位块。

> 本站资源版权归原作者与文库所有。这个 App 只提供阅读界面，请支持正版。
