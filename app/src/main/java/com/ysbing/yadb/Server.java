package com.ysbing.yadb;

import android.content.Context;
import android.hardware.display.IDisplayManager;
import android.os.Build;
import android.os.Looper;
import android.os.ServiceManager;
import android.util.Base64;
import android.view.DisplayInfo;

import com.ysbing.yadb.input.Keyboard;
import com.ysbing.yadb.input.LongPressDrag;
import com.ysbing.yadb.input.Pinch;
import com.ysbing.yadb.input.Swipe;
import com.ysbing.yadb.input.ThreeFingerSwipe;
import com.ysbing.yadb.input.Touch;
import com.ysbing.yadb.layout.Layout;
import com.ysbing.yadb.screenshot.Screenshot;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * yadb 服务器版：HTTP + JSON-RPC 2.0，复用 yadb 已有的输入/截屏/布局能力。
 * 参考 android-uiautomator-server-jar 的 /jsonrpc/0 协议，CLI（Main）保持不变。
 */
public class Server {
    private static final int DEFAULT_PORT = 9008;
    private static final int DEFAULT_SCREENSHOT_QUALITY = 90;
    private static final String TMP_DIR = "/data/local/tmp";
    private static final ExecutorService POOL = Executors.newCachedThreadPool();
    private static final Logger LOGGER = Logger.getLogger(Server.class.getName());

    static {
        Logging.init();
    }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if ("-h".equals(arg) || "--help".equals(arg)) {
                usage();
                return;
            } else if ("-p".equals(arg) || "--port".equals(arg)) {
                if (i + 1 >= args.length) {
                    usage();
                    System.exit(1);
                }
                try {
                    port = Integer.parseInt(args[++i]);
                } catch (NumberFormatException e) {
                    port = -1;
                }
                if (port < 1 || port > 65535) {
                    LOGGER.severe("Invalid port, must be 1-65535");
                    System.exit(1);
                }
            } else {
                usage();
                System.exit(1);
            }
        }
        try {
            Looper.prepareMainLooper();
            ServerSocket serverSocket = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
            LOGGER.info("yadb server listening on 127.0.0.1:" + port);
            while (true) {
                Socket socket = serverSocket.accept();
                POOL.execute(() -> handle(socket));
            }
        } catch (Throwable e) {
            LOGGER.log(Level.SEVERE, "Server error", e);
            System.exit(1);
        }
    }

    private static void usage() {
        LOGGER.info("Usage: com.ysbing.yadb.Server [-p port] [-h]\n"
                + "  -p, --port  Port to listen on (1-65535, default: " + DEFAULT_PORT + ")\n"
                + "  -h, --help  Print this help message");
    }

    private static void handle(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(60000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            // HTTP/1.1 默认长连接，同一连接上顺序处理多个请求，直到客户端关闭或超时
            while (true) {
                String requestLine;
                try {
                    requestLine = readLine(in);
                } catch (SocketTimeoutException e) {
                    return;
                }
                if (requestLine == null || requestLine.isEmpty()) {
                    return;
                }
                String[] parts = requestLine.split(" ");
                if (parts.length < 2) {
                    respond(out, 400, "text/plain", "Bad Request".getBytes(StandardCharsets.UTF_8), false);
                    return;
                }
                String method = parts[0];
                String target = parts[1];
                String httpVersion = parts.length >= 3 ? parts[2].trim() : "HTTP/1.0";
                Map<String, String> headers = new HashMap<>();
                String line;
                while ((line = readLine(in)) != null && !line.isEmpty()) {
                    int idx = line.indexOf(':');
                    if (idx > 0) {
                        headers.put(line.substring(0, idx).trim().toLowerCase(Locale.US),
                                line.substring(idx + 1).trim());
                    }
                }
                String connectionHeader = headers.get("connection");
                boolean keepAlive = "HTTP/1.1".equals(httpVersion)
                        ? !"close".equalsIgnoreCase(connectionHeader)
                        : "keep-alive".equalsIgnoreCase(connectionHeader);
                if (headers.containsKey("expect") && headers.get("expect").toLowerCase(Locale.US).contains("100-continue")) {
                    out.write("HTTP/1.1 100 Continue\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                }
                String transferEncoding = headers.get("transfer-encoding");
                if (transferEncoding != null && transferEncoding.toLowerCase(Locale.US).contains("chunked")) {
                    respond(out, 400, "text/plain", "chunked request body not supported".getBytes(StandardCharsets.UTF_8), false);
                    return;
                }
                int contentLength = 0;
                if (headers.containsKey("content-length")) {
                    try {
                        contentLength = Integer.parseInt(headers.get("content-length"));
                    } catch (NumberFormatException e) {
                        respond(out, 400, "text/plain", "Bad Content-Length".getBytes(StandardCharsets.UTF_8), false);
                        return;
                    }
                }
                if (contentLength < 0 || contentLength > 32 * 1024 * 1024) {
                    respond(out, 413, "text/plain", "Payload Too Large".getBytes(StandardCharsets.UTF_8), false);
                    return;
                }
                byte[] body = new byte[contentLength];
                readFully(in, body);

                String path = target;
                String query = null;
                int q = target.indexOf('?');
                if (q >= 0) {
                    path = target.substring(0, q);
                    query = target.substring(q + 1);
                }

                if ("/".equals(path) || "/viewer".equals(path) || "/viewer/".equals(path)) {
                    respond(out, 200, "text/html; charset=utf-8", Viewer.page(), keepAlive);
                } else if ("/ping".equals(path)) {
                    respond(out, 200, "text/plain", "pong".getBytes(StandardCharsets.UTF_8), keepAlive);
                } else if ("/stop".equals(path)) {
                    respond(out, 200, "text/plain", "Server stopped!!!".getBytes(StandardCharsets.UTF_8), false);
                    POOL.execute(() -> {
                        try {
                            Thread.sleep(200);
                        } catch (InterruptedException ignored) {
                        }
                        System.exit(0);
                    });
                    return;
                } else if (path.startsWith("/screenshot/")) {
                    HttpResponse response = httpScreenshot(path.substring("/screenshot/".length()), query);
                    respond(out, response.code, response.contentType, response.body, keepAlive);
                } else if ("/jsonrpc/0".equals(path)) {
                    String payload = body.length > 0 ? new String(body, StandardCharsets.UTF_8)
                            : (query != null ? query : "");
                    byte[] response = handleRpc(payload).getBytes(StandardCharsets.UTF_8);
                    respond(out, 200, "application/json", response, keepAlive);
                } else {
                    respond(out, 404, "text/plain", "Not Found!!!".getBytes(StandardCharsets.UTF_8), keepAlive);
                }
                if (!keepAlive) {
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "request error", e);
        }
    }

    private static class HttpResponse {
        final int code;
        final String contentType;
        final byte[] body;

        HttpResponse(int code, String contentType, byte[] body) {
            this.code = code;
            this.contentType = contentType;
            this.body = body;
        }
    }

    private static HttpResponse httpScreenshot(String idPart, String query) {
        int displayId;
        try {
            displayId = Integer.parseInt(idPart);
        } catch (NumberFormatException e) {
            return new HttpResponse(400, "text/plain", "Invalid displayId".getBytes(StandardCharsets.UTF_8));
        }
        int quality = DEFAULT_SCREENSHOT_QUALITY;
        if (query != null) {
            for (String pair : query.split("&")) {
                String[] kv = pair.split("=", 2);
                if (kv.length == 2 && "quality".equals(kv[0])) {
                    try {
                        quality = clampQuality(Integer.parseInt(kv[1]));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        try {
            byte[] jpeg = Screenshot.capture(displayId, quality);
            if (jpeg == null) {
                return new HttpResponse(404, "text/plain", "Display not found".getBytes(StandardCharsets.UTF_8));
            }
            return new HttpResponse(200, "image/jpeg", jpeg);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "screenshot error", e);
            return new HttpResponse(500, "text/plain", "Internal Server Error!!!".getBytes(StandardCharsets.UTF_8));
        }
    }

    // 支持单请求和 JSON-RPC 批量请求（body 为数组），批内按数组顺序串行执行
    private static String handleRpc(String payload) {
        String trimmed = payload.trim();
        if (trimmed.startsWith("[")) {
            JSONArray batch;
            try {
                batch = new JSONArray(trimmed);
            } catch (JSONException e) {
                return rpcError(JSONObject.NULL, -32700, "Parse error", e.getMessage()).toString();
            }
            JSONArray responses = new JSONArray();
            for (int i = 0; i < batch.length(); i++) {
                JSONObject item = batch.optJSONObject(i);
                if (item == null) {
                    responses.put(rpcError(JSONObject.NULL, -32600, "Invalid Request", null));
                } else {
                    responses.put(handleSingleRpc(item));
                }
            }
            return responses.toString();
        }
        JSONObject request;
        try {
            request = new JSONObject(trimmed);
        } catch (JSONException e) {
            return rpcError(JSONObject.NULL, -32700, "Parse error", e.getMessage()).toString();
        }
        return handleSingleRpc(request).toString();
    }

    private static JSONObject handleSingleRpc(JSONObject request) {
        Object id = request.has("id") ? request.opt("id") : JSONObject.NULL;
        String method = request.optString("method", "");
        Object paramsValue = request.opt("params");
        JSONArray params = paramsValue instanceof JSONArray ? (JSONArray) paramsValue : new JSONArray();
        try {
            Object result = dispatch(method, params);
            JSONObject response = new JSONObject();
            response.put("jsonrpc", "2.0");
            response.put("id", id);
            response.put("result", result == null ? JSONObject.NULL : result);
            return response;
        } catch (RpcException e) {
            return rpcError(id, e.code, e.getMessage(), e.detail);
        } catch (Throwable e) {
            return rpcError(id, -32001, e.getClass().getName(), stackTrace(e));
        }
    }

    private static JSONObject rpcError(Object id, int code, String message, String data) {
        JSONObject error = new JSONObject();
        try {
            error.put("code", code);
            error.put("message", message == null ? "" : message);
            if (data != null) {
                error.put("data", data);
            }
            JSONObject response = new JSONObject();
            response.put("jsonrpc", "2.0");
            response.put("id", id == null ? JSONObject.NULL : id);
            response.put("error", error);
            return response;
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static Object dispatch(String method, JSONArray p) throws Exception {
        switch (method) {
            case "ping":
                return "pong";
            case "deviceInfo":
                return deviceInfo(display(p, 0));
            case "getDisplays":
                return getDisplays();
            case "click": {
                float x = f(p, 0);
                float y = f(p, 1);
                long duration = p.length() > 2 ? (long) number(p, 2) : -1L;
                Touch.run(x, y, duration, display(p, 3));
                return true;
            }
            case "swipe": {
                float x1 = f(p, 0);
                float y1 = f(p, 1);
                float x2 = f(p, 2);
                float y2 = f(p, 3);
                long duration = (long) need(p, 4);
                Swipe.run(x1, y1, x2, y2, duration, display(p, 5));
                return true;
            }
            case "longPressDrag": {
                float x1 = f(p, 0);
                float y1 = f(p, 1);
                float x2 = f(p, 2);
                float y2 = f(p, 3);
                long press = (long) need(p, 4);
                long drag = (long) need(p, 5);
                LongPressDrag.run(x1, y1, x2, y2, press, drag, display(p, 6));
                return true;
            }
            case "pinch": {
                float cx = f(p, 0);
                float cy = f(p, 1);
                float startDist = f(p, 2);
                float endDist = f(p, 3);
                long duration = (long) need(p, 4);
                Pinch.run(cx, cy, startDist, endDist, duration, display(p, 5));
                return true;
            }
            case "threeFingerSwipe": {
                float x1 = f(p, 0);
                float y1 = f(p, 1);
                float x2 = f(p, 2);
                float y2 = f(p, 3);
                long duration = (long) need(p, 4);
                ThreeFingerSwipe.run(x1, y1, x2, y2, duration, display(p, 5));
                return true;
            }
            case "keyboard": {
                Keyboard.text(string(p, 0), display(p, 1));
                return true;
            }
            case "keyboardClear": {
                Keyboard.clear(display(p, 0));
                return true;
            }
            case "readClipboard":
                return Keyboard.readClipboardText();
            case "writeClipboard":
                Keyboard.writeClipboard(string(p, 0));
                return true;
            case "takeScreenshot":
                return takeScreenshot(p);
            case "dumpWindowHierarchy":
                return dumpWindowHierarchy(p);
            default:
                throw new RpcException(-32601, "Method not found: " + method, null);
        }
    }

    private static JSONObject deviceInfo(int displayId) throws Exception {
        DisplayInfo info = Screenshot.getDisplayInfo(displayId);
        if (info == null) {
            throw new RpcException(-32001, "display not found: " + displayId, null);
        }
        JSONObject o = new JSONObject();
        o.put("displayId", displayId);
        o.put("displayWidth", info.logicalWidth);
        o.put("displayHeight", info.logicalHeight);
        o.put("displayRotation", info.rotation);
        o.put("density", densityDpi(info));
        o.put("sdkInt", Build.VERSION.SDK_INT);
        o.put("productName", Build.PRODUCT == null ? "" : Build.PRODUCT);
        o.put("naturalOrientation", info.logicalWidth >= info.logicalHeight);
        return o;
    }

    private static String getDisplays() throws Exception {
        JSONArray arr = new JSONArray();
        for (int id : displayIds()) {
            DisplayInfo info = Screenshot.getDisplayInfo(id);
            if (info == null) {
                continue;
            }
            JSONObject o = new JSONObject();
            o.put("displayId", id);
            o.put("width", info.logicalWidth);
            o.put("height", info.logicalHeight);
            o.put("rotation", info.rotation);
            o.put("density", densityDpi(info));
            o.put("default", id == 0);
            arr.put(o);
        }
        return arr.toString();
    }

    // DisplayInfo.densityDpi 在不同版本字段/方法不一致，反射取，取不到返回 0
    private static int densityDpi(DisplayInfo info) {
        try {
            return info.getClass().getField("densityDpi").getInt(info);
        } catch (Throwable ignored) {
        }
        try {
            Object value = info.getClass().getMethod("getDensityDpi").invoke(info);
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    // IDisplayManager.getDisplayIds 是隐藏 API，反射调用；失败时退回扫描 0..15
    private static List<Integer> displayIds() {
        List<Integer> ids = new ArrayList<>();
        try {
            IDisplayManager dm = IDisplayManager.Stub.asInterface(
                    ServiceManager.getService(Context.DISPLAY_SERVICE));
            if (dm != null) {
                for (Method m : dm.getClass().getMethods()) {
                    if (!"getDisplayIds".equals(m.getName())) {
                        continue;
                    }
                    Object result;
                    if (m.getParameterCount() == 1) {
                        result = m.invoke(dm, false);
                    } else if (m.getParameterCount() == 0) {
                        result = m.invoke(dm);
                    } else {
                        continue;
                    }
                    if (result instanceof int[]) {
                        for (int id : (int[]) result) {
                            ids.add(id);
                        }
                        if (!ids.isEmpty()) {
                            return ids;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        for (int id = 0; id < 16; id++) {
            try {
                if (Screenshot.getDisplayInfo(id) != null) {
                    ids.add(id);
                }
            } catch (Throwable ignored) {
            }
        }
        return ids;
    }

    // 兼容参考实现：takeScreenshot(scale, quality[, displayId]) 返回 base64 JPEG；
    // takeScreenshot(filename, scale, quality[, displayId]) 写入文件并返回绝对路径。scale 参数忽略。
    private static String takeScreenshot(JSONArray p) throws Exception {
        boolean hasFilename = p.length() > 0 && p.opt(0) instanceof String;
        String filename = hasFilename ? p.optString(0) : null;
        int quality = DEFAULT_SCREENSHOT_QUALITY;
        int displayIndex;
        if (hasFilename) {
            quality = p.length() > 2 ? clampQuality((int) number(p, 2)) : DEFAULT_SCREENSHOT_QUALITY;
            displayIndex = 3;
        } else {
            quality = p.length() > 1 ? clampQuality((int) number(p, 1)) : DEFAULT_SCREENSHOT_QUALITY;
            displayIndex = 2;
        }
        byte[] jpeg = Screenshot.capture(display(p, displayIndex), quality);
        if (jpeg == null) {
            throw new RpcException(-32001, "display not found", null);
        }
        if (!hasFilename) {
            return Base64.encodeToString(jpeg, Base64.NO_WRAP);
        }
        File file = new File(filename);
        if (!file.isAbsolute()) {
            file = new File(TMP_DIR, filename);
        }
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(jpeg);
        }
        return file.getAbsolutePath();
    }

    // 兼容参考实现：dumpWindowHierarchy([compressed[, maxDepth[, rootInActive[, displayId]]]])
    // compressed/maxDepth/rootInActive 仅为参数占位，当前忽略；末尾传 displayId。
    private static String dumpWindowHierarchy(JSONArray p) throws Exception {
        int displayId = p.length() >= 4 ? p.optInt(3, 0) : 0;
        String xml = Layout.dump(displayId);
        if (xml == null) {
            throw new RpcException(-32001, "display not found: " + displayId, null);
        }
        return xml;
    }

    private static int clampQuality(int quality) {
        return Math.max(1, Math.min(quality, 100));
    }

    private static double need(JSONArray p, int i) {
        if (p == null || p.length() <= i || p.isNull(i)) {
            throw new RpcException(-32602, "Invalid params: missing param at index " + i, null);
        }
        Object value = p.opt(i);
        if (!(value instanceof Number)) {
            throw new RpcException(-32602, "Invalid params: param at index " + i + " must be a number", null);
        }
        return ((Number) value).doubleValue();
    }

    private static double number(JSONArray p, int i) {
        return need(p, i);
    }

    private static float f(JSONArray p, int i) {
        return (float) need(p, i);
    }

    private static int display(JSONArray p, int i) {
        if (p == null || p.length() <= i || p.isNull(i)) {
            return 0;
        }
        Object value = p.opt(i);
        if (!(value instanceof Number)) {
            throw new RpcException(-32602, "Invalid params: displayId at index " + i + " must be a number", null);
        }
        return ((Number) value).intValue();
    }

    private static String string(JSONArray p, int i) {
        if (p == null || p.length() <= i || p.isNull(i)) {
            throw new RpcException(-32602, "Invalid params: missing param at index " + i, null);
        }
        Object value = p.opt(i);
        if (!(value instanceof String)) {
            throw new RpcException(-32602, "Invalid params: param at index " + i + " must be a string", null);
        }
        return (String) value;
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                buf.write(b);
            }
        }
        if (b == -1 && buf.size() == 0) {
            return null;
        }
        return new String(buf.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void readFully(InputStream in, byte[] buf) throws IOException {
        int offset = 0;
        while (offset < buf.length) {
            int n = in.read(buf, offset, buf.length - offset);
            if (n < 0) {
                throw new IOException("unexpected EOF");
            }
            offset += n;
        }
    }

    private static void respond(OutputStream out, int code, String contentType, byte[] body, boolean keepAlive)
            throws IOException {
        String head = "HTTP/1.1 " + code + " " + reason(code)
                + "\r\nContent-Type: " + contentType
                + "\r\nContent-Length: " + body.length
                + "\r\nConnection: " + (keepAlive ? "keep-alive" : "close") + "\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private static String reason(int code) {
        switch (code) {
            case 200:
                return "OK";
            case 400:
                return "Bad Request";
            case 404:
                return "Not Found";
            case 413:
                return "Payload Too Large";
            default:
                return "Internal Server Error";
        }
    }

    private static String stackTrace(Throwable throwable) {
        StringWriter stringWriter = new StringWriter();
        try (PrintWriter printWriter = new PrintWriter(stringWriter)) {
            throwable.printStackTrace(printWriter);
        }
        return stringWriter.toString();
    }

    private static class RpcException extends RuntimeException {
        final int code;
        final String detail;

        RpcException(int code, String message, String detail) {
            super(message);
            this.code = code;
            this.detail = detail;
        }
    }
}
