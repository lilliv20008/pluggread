# 0.12 — 去掉筛选，只留排行榜

按用户要求撤掉「筛选」这一整块功能，书库回到「排行榜 + 分类胶囊」：

- 工具行只剩「排行榜」一个胶囊；
- 删掉筛选弹层、状态/字数两组胶囊、本地过滤（`passFilter` / `charsOf` / `applyFilter`）、
  以及为此加的 `FlowRow`（`src/com/yg/lightread/FlowRow.java` 一并删除）；
- 列表回到「站点给什么就铺什么」，`setBooks()` 直接 `adapter.setData()`，
  不再有「筛出 M / N 本」的状态行和筛空空态。

保留的部分：0.9 的按行抓取（六个榜不再是同一批书）、0.10 的抓取诊断（含页面标题）、
0.11 的 `getItemId` 越界修复（搜索闪退的真因）。

版本号没有回退到 0.5：Android 不允许 versionCode 变小覆盖安装，回退会要求先卸载，
书架和登录态跟着一起没了。所以是「功能回退、版本前进」。

---

# 0.11 — 「一点搜索就闪退」的栈，找到了

用户回传的崩溃日志（v0.1 时期，问题一直在）：

```
java.lang.IndexOutOfBoundsException: Index 0 out of bounds for length 0
    at com.yg.lightread.BookAdapter.getItemId(Adapters.java:89)
    at android.widget.AbsListView.setSelectionFromTop(AbsListView.java:7873)
    at android.widget.ListView.setSelection(ListView.java:2202)
    at com.yg.lightread.StoreTab$10.ok(StoreTab.java:429)
```

`getItemId` 写的是 `return data.get(i).aid;`。`ListView.setSelection(0)` 在**空适配器**上
也会来问第 0 项的 id，于是 `ArrayList.get(0)` 直接越界——搜索结果为空（或筛选筛空）时
一滚到顶部就崩，这就是「一点搜索就闪退」的全部原因。

现在 `BookAdapter` 与书架的 `ShelfAdapter` 都做了边界检查：

```java
public long getItemId(int i) { return i >= 0 && i < data.size() ? data.get(i).aid : -1L; }
```

`getItem` 同样返回 null 而不是抛异常。ListView 问不存在的行时得到 -1，不会再有异常。

---

# 0.10 — 筛选筛空 / 空态是一张白卡片

真机（0.9）：点「连载中」→ 状态行写「筛出 0 / 20 本 · 连载中」，下面是一张**没有字的空白卡片**。

两个问题叠在一起：

1. `afterFilterChanged()` 先 `applyFilter()`（筛空时会立起空态），紧接着**无条件** `hideEmpty()`
   → 空态刚立起来就被按回去，列表空、卡片空，什么也没说。现在只在「筛选后还有书」时才收起空态。
2. 筛出 0 的时候界面没有任何线索说明站点到底标了什么。现在把这件事直接算出来：
   - 筛选弹层的状态胶囊带数量：「全部 20 / 连载中 12 / 已完结 8」；
   - 弹层里一行说明：「这批 20 本：连载中 12、已完结 8、未标注 0；字数标注 20 本。」；
   - 筛空时空态标题写「这 20 本里没有「连载中」」，副标题给同样的分布 + 清除筛选按钮。

抓取诊断也加了两样：**页面标题**（`页面：月点击排行榜 - 轻小说文库`，一眼能确认打开的不是登录页/首页）
和样本从 3 本扩到 5 本（带状态）。标题取的是抓取那一刻的 `document.title`，
回调有可能不来，所以挂 500ms 兜底直接收工。

---

# 0.9 — 榜单还是同一批书 / 连载状态筛不出来

0.8 的表格判据不够：站点整页是用表格排版的，**布局壳**本身就是一个 `<tr>`，
里面装着侧栏和正文。0.8 找到「书最多」的那张表后仍在这张布局表里按 DOM 顺序扫链接，
侧栏照样排在正文前，六个榜单于是还是同一批书。

现在的判据换成「行」——可量化、可比较，也不用猜站点结构：

1. 只认**含有书目链接、且至少两个单元格**的行（`td >= 2`）；
2. 行内**自己不能再套表格**——套表格的行是整页布局壳，一行能装下全站内容，
   会抓出一条「标题＝侧栏第一本书、作者＝全页文字」的脏数据；
3. 行不够 3 条时才退回整页链接（首页、搜索结果等非常规结构）。

字段也按单元格取：状态取单元格里恰好等于「连载中/已完结/已完成」的那格，
字数取行内 `1234万字`，作者取含「作者：」的单元格并截掉后面的分类/状态文字。
分类列表页的 `parseList` 同样补了状态和字数——本地筛选靠这两个字段，缺了就等于筛不出来。

顺带加了一个自查入口：**我的 → 关于 → 抓取诊断**，写的是上次内核抓取的地址、
抓到几本、头三本书的标题和状态。榜单再抓错块，把这个复制出来就能直接定位。
（没有抓取记录时这一行不显示。）

---

# 0.8 — 榜单抓错块 / 筛选「没反应」

## 1. 六个榜单抓出来一模一样

真机截图：`排行 · 月点击 · 20 本` 和 `排行 · 最近更新 · 20 本` 列出的书完全相同。

原因是内核里的抓取 JS 扫的是**整页** `a[href]`，按 DOM 顺序取前若干个：

```js
var as = document.querySelectorAll('a[href]');   // 侧栏的「热门/推荐」排在正文表格前面
```

排行榜页的侧栏也全是 `/book/N.htm` 链接，而且每个榜单页的侧栏都一样，
于是不管 `t=` 传什么，抓到的都是同一批侧栏书目。

**现在**（`BookScrape.JS`）：

1. 先在所有 `<table>` 里找「包含书目链接最多」的那张，只在它里面扫；表格里少于 4 条时才退回整页——
   排行榜/分类页的正文表格是整页书最多的一块，侧栏不会赢；
2. 顺序用数组记下来，不再 `for (var k in seen)`——数字键会被 JS 引擎排成升序，
   榜单顺序因此会被打乱（排名第 1 的书跑到第 12 位）。

## 2. 筛选「选了不变」

两个原因叠在一起：

- 榜单/分类的列表里，站点没给「状态」和「字数」时，`passFilter()` 会保留它们——
  这是有意的（不能因为站点没写就把书删掉），但界面上完全看不出来，就像按钮坏了；
- 筛选弹层的主按钮原来叫**「重置」**。选完条件顺手一按，刚选的全被清空，回到原样。

**现在**：

- 主按钮改「完成」，只关窗；「清除筛选条件」降级成正文右下角的小字按钮；
- 打开弹层时先看当前列表有没有可筛信息（`Book.status` / `Book.chars` 是否有值），
  没有就把说明改成「这个列表站点没给状态和字数，选了可能看不出变化」，而不是让人对着不动的列表猜。

---

# 0.7 — 排行榜路径修正 / 筛选胶囊换行

真机截图暴露的两个问题：

## 1. 排行榜 404

`toplistUrl()` 原来拼的是根目录路径：

```java
base() + "/toplist.php?t=" + key        // → HTTP 404（页面不存在）
```

curl 实测（UA 为 Chrome mobile）：

```
https://www.wenku8.cc/toplist.php?t=allvisit                  404  4295B  <title>… - 轻小说文库</title>
https://www.wenku8.cc/modules/article/toplist.php?t=allvisit   302  Location: /login.php?jumpurl=…
```

站点真正的榜单地址在 `/modules/article/` 下，和 `articlelist.php` 同级；未登录时同样 302 回登录页。
**现在**：路径改成 `/modules/article/toplist.php`；另外 `loadTop()` 的 `err()` 里只要异常里带 404，就直接转内核重试一次，路径再变也不会把错误甩给用户。

榜单和分类一样会被站点挡，所以 `MISS_LOGIN` 分两种情况：
- 本地**有**登录 Cookie（`Store.cookie()` 非空或 `Wenku.isLoggedIn()`）→ 说明是被 302 回来了，直接走 `browserTop()` 带会话取；
- 本地没有 Cookie → 才显示「站点要求先登录」+「去浏览器登录」。

## 2. 筛选胶囊挤出屏幕

`字数` 一行四个胶囊（不限 / 30 万字以上 / 60 万字以上 / 100 万字以上）在 360dp 级宽度的手机上是 4×约 96dp，
`LinearLayout(HORIZONTAL)` 不会换行，最后那个被裁成屏幕右边缘的一根白条。

**现在**：新增 `FlowRow`（`src/com/yg/lightread/FlowRow.java`）——按父宽测量子 View，放不下就换行，行内左对齐、行距与列距都是 8dp。
`StoreTab.chipRow()` 返回类型由 `LinearLayout` 改为 `FlowRow`，`paintChips()` 参数改为 `ViewGroup`，选中态逻辑不变。

---

# 0.6 — 排行榜 / 筛选

## 1. 排行榜

站点侧入口是 `toplist.php?t=<key>`，六种榜：

| key | 名称 |
|---|---|
| allvisit | 总点击 |
| allvote | 总推荐 |
| monthvisit | 月点击 |
| weekvisit | 周点击 |
| dayvisit | 日点击 |
| postdate | 最近更新 |

`Wenku.java` 新增常量与三个工具方法：

```java
public static final String[] TOP_KEYS  = { "allvisit", "allvote", "monthvisit", "weekvisit", "dayvisit", "postdate" };
public static final String[] TOP_NAMES = { "总点击", "总推荐", "月点击", "周点击", "日点击", "最近更新" };
public static String toplistUrl(String key);   // base() + "/toplist.php?t=" + key
public static List<Models.Book> toplist(String key) throws Exception;
```

界面上 `StoreTab` 把原来只做「分类浏览」的 `browse()` 拆成两层：

- `browse(int classId)` → 分发：`topKey != null` 走榜单，否则走分类；
- `browseClass(int classId)` → 原来的分类逻辑，未改一行；
- `loadCurrent()` → 刷新按钮、分类胶囊点击、清除搜索都走这里，保证「当前视角」不变。

按钮文案直接反映状态：`排行榜` / `排行 · 总点击`，选中态是实心强调色胶囊，未选中是描边胶囊。

榜单同样会被 42 字节占位页挡：`loadTop()` 里 `Wenku.lastMiss == MISS_BLOCK` 时交给 `browserTop()`，
用 `WebSearchEngine.runUrl(toplistUrl(key))` 在内核里加载同一个地址并轮询书目。
`MISS_LOGIN` 则给「去浏览器登录」，与分类浏览一致。

## 2. 筛选

两维、纯本地：

- 连载状态：全部 / 连载中 / 已完结（匹配 `Book.status` 里的「连载」「完结」）；
- 字数：不限 / 30 万 / 60 万 / 100 万以上（`charsOf()` 认 `1234567字`、`123.4万字`，含「万」乘 10000）。

**为什么本地筛**：站点列表页一次只有一页结果，参数化的筛选要重新请求、而且被占位页挡住时还要再走一次内核；
本地筛即时、可撤销，也不改变「找到 N 本」的语义。列表上方显示 `筛出 M / N 本 · 连载中 · 30 万字以上`。
字数未知（站点没标）的书**保留**，不静默丢弃。

```java
private void setBooks(List<Models.Book> books) { rawBooks = books; applyFilter(); }
private boolean passFilter(Models.Book b);
private long charsOf(String s);
```

筛到 0 本时不是空白页，而是「这些书都不符合筛选条件」+「清除筛选」。

## 3. 分类假数据

`Wenku.categories()` 原来在解析失败时编造 `校园/恋爱/…` 这类假分类和假 id，
点进去是错的书架。现在只保留「全部」，解析不出就不显示分类。

---

# 1.3 — 翻页动画 / 书架逻辑

## 1. 看过的书自动进书架（用户要求：只有点了「加入书架」才进）

`ReaderActivity.loadDetail()` 里原来无条件：

```java
Models.ShelfItem it = new Models.ShelfItem();
it.aid = aidF; it.title = bookTitle; ...
st.upsert(it);          // ← 只要打开过阅读页，书就进书架了
```

**现在**：
- 阅读页只在 `st.shelfItem(aid) != null` 时同步已有条目的元信息（书名/作者/封面/总章数），不新建；
- 是否进书架只剩一个入口：详情页底部「加入书架」（`DetailActivity.toggleShelf()`）；
- 阅读进度另存一份 `Store.putProgress(aid, ci, page)`（原本就有这套 key，只是没用于续读），
  所以**不进书架也能记住读到哪**：
  - 详情页按钮按进度显示「继续阅读」，点它跳到上次的章/页（`openAtLastPosition()`）；
  - 目录里那一章标「在读」，头部显示「正在读第 N 章」；
  - 阅读器打开时先看书架条目、再看本地进度（`lastCi/lastPage`）。
- 书架上的书仍然走 `saveProgress`，书架页的进度条和「共 N 章」不受影响。

`ShelfTest` 断言：
```
shelf size after reading = 0
progress = {"ci":0,"page":0}
shelf after click = 星海旅人 total=3
resumed at chapter 2
OK (3 tests)
```

## 2. 淡入翻页闪烁

旧实现：

```java
drawPage(c, fadeFrom, 0f, (int)(255*(1f-fade)));
drawPage(c, page,     0f, (int)(255*fade));
```

两页文字按 alpha 叠加在同一层上：50% 时两份字互相压着 → 发虚/重影；而且中间存在两份都不满 255 的帧，
观感就是"闪一下"。另外 `turn()` 里先把 `page` 改成新页，再靠 `fade` 控制，第一帧可能先用旧值画新页。

**现在**：把旧页画进一张透明底 `Bitmap` 快照，新页正常画满，快照在上面按 `1-fade` 淡出：

```java
drawPage(c, page, 0f, 255);
fp.setAlpha((int) (255 * (1f - fade)));
c.drawBitmap(fadeBmp, 0, 0, fp);
```

没有重影、没有亮度跳变；220ms + `DecelerateInterpolator(1.4)`；动画结束/取消/`render()`/`onDetachedFromWindow()`
都会 `recycle()` 快照，不漏内存。

## 3. 翻页动画太僵硬

- 滑动：200ms 线性 → **280ms + AccelerateDecelerateInterpolator**；
- 交界处加 16dp 深色渐变阴影（`LinearGradient`），两张纸才有前后层次——之前纯平移、没有阴影，像整块画面在横移；
- 拖到首页/末页时位移乘 0.32 阻尼，松手回弹 180ms + Decelerate；
- 翻页判定阈值 28% → 24%，轻扫更容易翻。

## 4. 顺带修的

- **淡入/无动画模式下滑动不翻页**：`settle()` 原来 `if (animMode != ANIM_SLIDE) { offset=0; return; }`，
  直接吞掉了滑动。现在非滑动模式也会按 18% 阈值翻页。
- 站点字段名全角空格：`作　者：`（U+3000）用 `\s` 匹配不到，`author/status/chars/update/简介` 改成
  `[\\s\\u3000]*`，现在能解析出作者。
- `ShelfTest` 顺带验证：详情页打开**不**进书架。

## 验证

`OK (16 tests)` —— PagingTest 4 + SmokeTest 5 + LoginUiTest 2 + ShelfTest 3 + AnimTest 2，
全部 Robolectric 4.11.1 / SDK 34 上跑真实 App 代码；`AnimTest` 对三种动画各翻一次往返，并连点 5 次验证不卡死。
`test/loginflow` 的 4 个网络层场景同样全绿。