# YADB - ADB 功能增强工具

**YADB** 是一个基于原生 ADB (Android Debug Bridge) 进行扩展的实用工具，弥补了 ADB 在输入法、截屏、界面抓取等方面的不足，提供更加高效、精准的操作能力。

---

## 功能简介

### 中文输入

解决 `adb shell input text` 无法输入中文的问题，支持任意文本输入。

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboard 你好，世界"
# 指定屏幕（displayId，缺省 0）
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboard 你好，世界 1"
```

### 清除输入框

全选当前输入框内容并删除。

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboardClear"
# 指定屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboardClear 1"
```

---

### 读取剪贴板

直接读取设备当前剪贴板内容。

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -readClipboard"
```

---

### 写入剪贴板

将指定文本写入设备剪贴板。

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -writeClipboard 文本"
```

---

### 强制截屏

无需考虑应用禁截屏限制，直接获取当前屏幕截图。默认保存到 `/data/local/tmp/yadb_screenshot.jpg`。

```bash
adb push yadb /data/local/tmp
# 默认屏幕 0，保存到默认路径
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot"
# 指定保存路径
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot /sdcard/screen.jpg"
# 指定屏幕（纯数字参数视为 displayId）
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot 1"
# 同时指定路径和屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot /sdcard/screen.jpg 1"
```

---

### 高效布局抓取

替代 `uiautomator dump`，可获取某些特殊页面的完整界面布局。默认写入 `/data/local/tmp/yadb_layout_dump.xml`。

```bash
adb push yadb /data/local/tmp
# 默认屏幕 0，写入默认文件
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout"
# 写入文件
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout /sdcard/layout.xml"
# 指定屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout 1"
# 同时指定路径和屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout /sdcard/layout.xml 1"
```

滑块类节点（`SeekBar`、`ProgressBar`）会额外带上档位：`range-min`、`range-max`、`range-current`，Android 11+ 还会带 `state-desc`（如 `53%`）。没有档位的节点输出与之前完全一致。

---

### 屏幕长按操作

实现自动化测试中需要的长按功能。`duration` 缺省为不等待（瞬时点击）。

```bash
adb push yadb /data/local/tmp
# 长按 2000ms：x y duration
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -touch 500 500 2000"
# 指定屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -touch 500 500 2000 1"
```

---

### 长按拖拽

可用于需要先长按选中元素，然后再拖拽到新位置的场景。

```bash
# 参数: 起点X 起点Y 终点X 终点Y 长按时长(ms) 拖拽时长(ms) [displayId]
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -longPressDrag 500 500 500 1000 2000 1000"
# 指定屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -longPressDrag 500 500 500 1000 2000 1000 1"
```

### 无惯性滑动

替代原生 `input swipe`，采用减速插值，消除列表滑动的惯性，实现指哪停哪。

```bash
# 参数: 起点X 起点Y 终点X 终点Y 耗时(ms) [displayId]
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -swipe 100 1000 100 500 1000"
# 指定屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -swipe 100 1000 100 500 1000 1"
```

### 双指缩放 (Pinch)

模拟双指捏合（缩小）或张开（放大）操作。

```bash
# 参数: 中心点X 中心点Y 起始间距(px) 结束间距(px) 耗时(ms) [displayId]
# 缩小 (Pinch In): 间距由 800px 缩小至 200px
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -pinch 540 960 800 200 500"

# 放大 (Pinch Out): 间距由 200px 扩大至 800px
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -pinch 540 960 200 800 500"

# 指定屏幕
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -pinch 540 960 800 200 500 1"
```

### 三指滑动

三指同时沿同一方向滑动，手指沿滑动方向垂直两侧各偏移 120px 排开。

```bash
# 参数: 起点X 起点Y 终点X 终点Y 耗时(ms) [displayId]
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -threeFingerSwipe 1900 1800 1900 500 300"
```

---

## 服务器版 (Server)

保留原有 CLI 的同时提供 HTTP + JSON-RPC 2.0 服务（协议参考 [android-uiautomator-server-jar](https://github.com/openatx/android-uiautomator-server-jar)），复用 yadb 的输入、截屏、布局抓取等多屏能力。

```bash
adb push yadb /data/local/tmp
# 设备上后台启动，默认端口 9008，可用 -p 指定
adb shell "cd /data/local/tmp && setsid sh -c 'CLASSPATH=/data/local/tmp/yadb exec app_process /system/bin com.ysbing.yadb.Server -p 9008' > /data/local/tmp/yadb_server.log 2>&1 < /dev/null &"
adb forward tcp:9008 tcp:9008

curl -X POST -d '{"jsonrpc":"2.0","id":1,"method":"ping","params":[]}' http://127.0.0.1:9008/jsonrpc/0
curl http://127.0.0.1:9008/screenshot/0?quality=80 -o screen.jpg   # 按屏截 JPEG，支持 ?quality=1-100
curl http://127.0.0.1:9008/ping                          # pong
curl http://127.0.0.1:9008/stop                          # 停止服务
```

服务只监听设备 127.0.0.1，通过 adb forward 访问。

内置 UI 查看器（类似 uiautomator-viewer）：浏览器打开 `http://127.0.0.1:9008/`（或 `/viewer`），基于 `dumpWindowHierarchy` + `/screenshot/<displayId>` 实时叠加显示节点边框，左侧截图可点选节点，右侧显示层级树和属性面板，支持多屏切换、过滤、手动/自动刷新，以及对选中节点执行点击。

连接与批量：

- 长连接复用：HTTP/1.1 默认 `Connection: keep-alive`，同一 TCP 连接可连续发多个请求（单连接请求串行处理），空闲 60s 断开；客户端显式 `Connection: close` 时关闭。
- 批量连续调用：向 `/jsonrpc/0` POST 一个 JSON-RPC 请求数组，批内按数组顺序串行执行（适合 click → swipe → screenshot → dumpWindowHierarchy 这类有先后依赖的组合），返回同顺序的结果数组，单条失败不影响后续项。

```bash
# 批量：先点击再截图再抓布局
curl -X POST -d '[{"jsonrpc":"2.0","id":1,"method":"click","params":[100,100,50]},{"jsonrpc":"2.0","id":2,"method":"takeScreenshot","params":[1,80,0]},{"jsonrpc":"2.0","id":3,"method":"dumpWindowHierarchy","params":[false,10,false,0]}]' http://127.0.0.1:9008/jsonrpc/0
```

JSON-RPC 方法（`params` 为位置参数数组，`displayId` 缺省为 0）：

| 方法 | 参数 | 说明 |
| --- | --- | --- |
| `ping` | 无 | 返回 `pong` |
| `deviceInfo` | `[displayId]` | 屏幕宽高/旋转等 |
| `getDisplays` | 无 | 返回所有屏幕信息的 JSON 字符串 |
| `click` | `[x, y, durationMs, displayId]` | 点击/长按，`durationMs` 缺省不等待 |
| `swipe` | `[x1, y1, x2, y2, durationMs, displayId]` | 无惯性滑动 |
| `longPressDrag` | `[x1, y1, x2, y2, pressMs, dragMs, displayId]` | 长按拖拽 |
| `pinch` | `[cx, cy, startDist, endDist, durationMs, displayId]` | 双指缩放 |
| `threeFingerSwipe` | `[x1, y1, x2, y2, durationMs, displayId]` | 三指滑动 |
| `keyboard` | `[text, displayId]` | 通过剪贴板粘贴输入文本 |
| `keyboardClear` | `[displayId]` | 全选并删除 |
| `readClipboard` / `writeClipboard` | 无 / `[text]` | 读写剪贴板 |
| `takeScreenshot` | `[scale, quality, displayId]` | 返回 base64 JPEG；`[filename, scale, quality, displayId]` 写入文件并返回路径 |
| `dumpWindowHierarchy` | `[compressed, maxDepth, rootInActive, displayId]` | 返回布局 XML |

示例：`curl -X POST -d '{"jsonrpc":"2.0","id":1,"method":"dumpWindowHierarchy","params":[false,10,false,2]}' http://127.0.0.1:9008/jsonrpc/0`

已知限制：`scale`、`compressed`、`maxDepth`、`rootInActive` 仅为兼容参考实现保留的参数占位，当前忽略；请求体不支持 `Transfer-Encoding: chunked`。自测脚本：`ADB_SERIAL=localhost:21000 python3 tests/test_server.py`。

## 许可证

本项目遵循 [LGPLv3 许可证](https://opensource.org/licenses/LGPL-3.0)。

---