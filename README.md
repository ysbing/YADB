Language: [English](https://github.com/ysbing/YADB/blob/master/README.md) | [中文简体](https://github.com/ysbing/YADB/blob/master/README_zh.md)

# YADB - ADB Function Enhancement Tool

**YADB** is a utility tool that extends the capabilities of native ADB (Android Debug Bridge). It addresses limitations in areas like text input, screenshot capturing, and UI layout extraction, providing more efficient and precise operations.

---

## Features

### Chinese Text Input

Fixes the issue where `adb shell input text` fails to input Chinese characters. Supports input of any text string.

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboard 'Hello, World'"
# Specify display (displayId, defaults to 0)
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboard 'Hello, World' 1"
```

### Clear Input Field

Select all text in the current input field and delete it.

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboardClear"
# Specify display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -keyboardClear 1"
```

---

### Read Clipboard

Reads the current clipboard content from the device.

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -readClipboard"
```

---

### Write Clipboard

Writes the specified text to the device clipboard.

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -writeClipboard TextContent"
```

---

### Forced Screenshot

Captures the current screen content, bypassing any application-level screenshot restrictions.

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot"
```

---

### Efficient Layout Dump

An alternative to `uiautomator dump`, enabling layout extraction even on pages where uiautomator fails to retrieve UI elements.

```bash
adb push yadb /data/local/tmp
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout"
```

Slider-like nodes (`SeekBar`, `ProgressBar`) also carry their position: `range-min`, `range-max` and `range-current`, plus `state-desc` on Android 11+ where the platform exposes a readable form such as `53%`. Nodes without a range are dumped exactly as before.

---

### Long Press Simulation

Simulates a long-press touch event on the screen, useful for automated testing scenarios. `duration` defaults to no wait (instant tap).

```bash
adb push yadb /data/local/tmp
# Long press 2000ms: x y duration
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -touch 500 500 2000"
# Specify display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -touch 500 500 2000 1"
```

---

### Long Press and Drag

Useful for scenarios where you need to long-press an element to select it, and then drag it to a new position.

```bash
# Args: startX startY endX endY pressDuration(ms) dragDuration(ms) [displayId]
adb push yadb /data/local/tmp 
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -longPressDrag 500 500 500 1000 2000 1000"
# Specify display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -longPressDrag 500 500 500 1000 2000 1000 1"

```

### Inertia-free Swipe

An alternative to native `input swipe`. It uses decelerate interpolation to eliminate list scrolling inertia, stopping exactly where your finger lifts.

```bash
# Args: startX startY endX endY duration(ms) [displayId]
adb push yadb /data/local/tmp 
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -swipe 100 1000 100 500 1000"
# Specify display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -swipe 100 1000 100 500 1000 1"
```

### Two-finger Pinch

Simulate two-finger pinch (zoom out) or spread (zoom in) operations.

```bash
# Args: centerX centerY startDistance(px) endDistance(px) duration(ms) [displayId]
# Zoom Out (Pinch In): Distance from 800px to 200px
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -pinch 540 960 800 200 500"

# Zoom In (Pinch Out): Distance from 200px to 800px
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -pinch 540 960 200 800 500"

# Specify display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -pinch 540 960 800 200 500 1"
```

### Three-finger Swipe

Swipes with three fingers moving together; the fingers are spread 120px apart on each side of the gesture line.

```bash
# Args: startX startY endX endY duration(ms) [displayId]
adb push yadb /data/local/tmp && adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -threeFingerSwipe 1900 1800 1900 500 300"
```

## License

This project is licensed under the [LGPLv3 License](https://opensource.org/licenses/LGPL-3.0).

---