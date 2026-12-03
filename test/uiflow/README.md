# 界面层测试（Robolectric 4.11.1 / SDK 34）

| 文件 | 覆盖 |
| --- | --- |
| `SmokeTest.java` | 三套主题 × 三个 Tab 全量构建 + `retheme()`；书架有书/空书架；点「文库账号」弹出登录层；详情、阅读器可创建 |
| `LoginUiTest.java` | 连 `../loginflow/mock_wenku8.py`，界面层走完整登录（填账号密码+图上校验码 → 点登录 → 拿到 `jieqiUserInfo`）；输错校验码时断言弹层不关、提示正确、换图后重试成功 |
| `ShelfTest.java` | 看书不进书架（`shelf().size()==0`）、点「加入书架」才进、不看书架也能按本地进度续读 |
| `AnimTest.java` | 三种翻页动画（无/淡入/滑动）都能翻过去也能翻回来；连点不会卡在动画中途 |
| `com/yg/lightread/PagingTest.java` | 分页逐页校验不超可视高、所有行都被分到页里、换字号页码不越界；`Wenku.coverUrl()` 封面地址规则 |

跑法：

```bash
# 1) 仿真站点（登录 + 书目 + 章节）
cd ../loginflow && PORT=8805 STALE=1 CODE_FILE=../../code.txt python3 mock_wenku8.py &

# 2) 跑测试（classpath 需要 robolectric + android-all-instrumented + junit + App 的 classes）
java -Drobolectric.offline=true -Drobolectric.dependency.dir=<android-all jar 目录> \
     -Dmock.base=http://127.0.0.1:8805 -cp "<测试 classpath>" \
     org.junit.runner.JUnitCore SmokeTest LoginUiTest ShelfTest AnimTest com.yg.lightread.PagingTest
```

本机结果：`OK (16 tests)`。
