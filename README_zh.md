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

无需考虑应用禁截屏限制，直接获取当前屏幕截图。

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot"
```

---

### 高效布局抓取

替代 `uiautomator dump`，可获取某些特殊页面的完整界面布局。

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout"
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

## 许可证

本项目遵循 [LGPLv3 许可证](https://opensource.org/licenses/LGPL-3.0)。

---