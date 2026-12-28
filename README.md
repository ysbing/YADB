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

Captures the current screen content, bypassing any application-level screenshot restrictions. Saves to `/data/local/tmp/yadb_screenshot.jpg` by default.

```bash
adb push yadb /data/local/tmp
# Default display 0, default path
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot"
# Custom save path
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot /sdcard/screen.jpg"
# Specify display (numeric arg is treated as displayId)
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot 1"
# Both path and display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -screenshot /sdcard/screen.jpg 1"
```

---

### Efficient Layout Dump

An alternative to `uiautomator dump`, enabling layout extraction even on pages where uiautomator fails to retrieve UI elements. Writes to `/data/local/tmp/yadb_layout_dump.xml` by default.

```bash
adb push yadb /data/local/tmp
# Default display 0, writes to default file
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout"
# Write to file
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout /sdcard/layout.xml"
# Specify display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout 1"
# Both path and display
adb shell "app_process -Djava.class.path=/data/local/tmp/yadb /data/local/tmp com.ysbing.yadb.Main -layout /sdcard/layout.xml 1"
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

---

## Server Edition

The CLI is unchanged; a HTTP + JSON-RPC 2.0 server is also available (protocol modeled on [android-uiautomator-server-jar](https://github.com/openatx/android-uiautomator-server-jar)), reusing yadb's input, screenshot and layout capabilities across displays.

```bash
adb push yadb /data/local/tmp
# Start in background on the device (default port 9008, override with -p)
adb shell "cd /data/local/tmp && setsid sh -c 'CLASSPATH=/data/local/tmp/yadb exec app_process /system/bin com.ysbing.yadb.Server -p 9008' > /data/local/tmp/yadb_server.log 2>&1 < /dev/null &"
adb forward tcp:9008 tcp:9008

curl -X POST -d '{"jsonrpc":"2.0","id":1,"method":"ping","params":[]}' http://127.0.0.1:9008/jsonrpc/0
curl http://127.0.0.1:9008/screenshot/0?quality=80 -o screen.jpg   # JPEG per display, supports ?quality=1-100
curl http://127.0.0.1:9008/ping                          # pong
curl http://127.0.0.1:9008/stop                          # stop the server
```

The server binds 127.0.0.1 on the device and is reached via `adb forward`.

Built-in UI viewer (uiautomator-viewer style): open `http://127.0.0.1:9008/` (or `/viewer`) in a browser. It overlays node bounds from `dumpWindowHierarchy` on the live `/screenshot/<displayId>` image; click a node on the screenshot to inspect its attributes, browse the hierarchy tree, switch displays, filter nodes, refresh manually or automatically, and tap the selected node's center.

Connections and batching:

- Keep-alive: HTTP/1.1 defaults to `Connection: keep-alive`; multiple requests can be sent over one TCP connection (requests on a connection are handled serially) until the client closes or 60s idle. Sending `Connection: close` closes it.
- Batch calls: POST a JSON-RPC array to `/jsonrpc/0`; items run serially in array order (good for click → swipe → screenshot → dumpWindowHierarchy sequences) and return a result array in the same order; a failing item does not stop the rest.

```bash
# Batch: click, screenshot, then dump layout
curl -X POST -d '[{"jsonrpc":"2.0","id":1,"method":"click","params":[100,100,50]},{"jsonrpc":"2.0","id":2,"method":"takeScreenshot","params":[1,80,0]},{"jsonrpc":"2.0","id":3,"method":"dumpWindowHierarchy","params":[false,10,false,0]}]' http://127.0.0.1:9008/jsonrpc/0
```

JSON-RPC methods (`params` is a positional array, `displayId` defaults to 0):

| Method | Params | Description |
| --- | --- | --- |
| `ping` | none | returns `pong` |
| `deviceInfo` | `[displayId]` | display size / rotation / density |
| `getDisplays` | none | JSON string of all displays |
| `click` | `[x, y, durationMs, displayId]` | tap or long press |
| `swipe` | `[x1, y1, x2, y2, durationMs, displayId]` | inertia-free swipe |
| `longPressDrag` | `[x1, y1, x2, y2, pressMs, dragMs, displayId]` | long-press drag |
| `pinch` | `[cx, cy, startDist, endDist, durationMs, displayId]` | two-finger pinch |
| `threeFingerSwipe` | `[x1, y1, x2, y2, durationMs, displayId]` | three-finger swipe |
| `keyboard` | `[text, displayId]` | paste text via clipboard |
| `keyboardClear` | `[displayId]` | select all and delete |
| `readClipboard` / `writeClipboard` | none / `[text]` | clipboard access |
| `takeScreenshot` | `[scale, quality, displayId]` | base64 JPEG; `[filename, scale, quality, displayId]` writes file and returns path |
| `dumpWindowHierarchy` | `[compressed, maxDepth, rootInActive, displayId]` | layout XML |

Known limits: `scale`, `compressed`, `maxDepth` and `rootInActive` are accepted for compatibility only and ignored; chunked request bodies are not supported. Self-test: `ADB_SERIAL=localhost:21000 python3 tests/test_server.py`.

## License

This project is licensed under the [LGPLv3 License](https://opensource.org/licenses/LGPL-3.0).

---
