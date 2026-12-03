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
