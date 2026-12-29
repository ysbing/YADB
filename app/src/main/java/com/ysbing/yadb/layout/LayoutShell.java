package com.ysbing.yadb.layout;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.UiAutomation;
import android.app.UiAutomationConnection;
import android.graphics.Rect;
import android.os.Build;
import android.os.HandlerThread;
import android.util.SparseArray;
import android.view.DisplayInfo;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.logging.Logger;

public class LayoutShell {
    private static final String HANDLER_THREAD_NAME = "LayoutShellThread";
    private static final Logger LOGGER = Logger.getLogger(LayoutShell.class.getName());
    private final HandlerThread mHandlerThread = new HandlerThread(HANDLER_THREAD_NAME);
    private UiAutomation mUiAutomation = null;

    public static String dump(DisplayInfo displayInfo, int displayId) throws Exception {
        LayoutShell shell = new LayoutShell();
        try {
            shell.connect(displayId);
            List<AccessibilityNodeInfo> roots;
            long startTime = System.currentTimeMillis();
            do {
                if (System.currentTimeMillis() - startTime >= 5000) {
                    throw new TimeoutException();
                }
                roots = shell.getRoots(displayId);
                if (roots.isEmpty()) {
                    Thread.sleep(100);
                }
            } while (roots.isEmpty());
            String content = AccessibilityNodeInfoDumper.getWindowXMLHierarchy(roots, displayInfo);
            return XmlUtil.formatXml(content);
        } finally {
            shell.disconnect();
        }
    }

    public static void get(File file, DisplayInfo displayInfo, int displayId) throws Exception {
        String content = dump(displayInfo, displayId);
        FileWriter writer = new FileWriter(file);
        writer.write(content);
        writer.close();
        LOGGER.info("layout dumped to:" + file.getAbsolutePath());
    }

    public void connect(int displayId) {
        if (mHandlerThread.isAlive()) {
            throw new IllegalStateException("Already connected!");
        }
        mHandlerThread.start();
        mUiAutomation = new UiAutomation(mHandlerThread.getLooper(), new UiAutomationConnection());
        // The no-arg connect() uses flags 0, which makes AMS suppress (unbind) every
        // other accessibility service on the device until this process exits.
        // FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES (API 24+) keeps them running.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            mUiAutomation.connect(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
        } else {
            mUiAutomation.connect();
        }
        enableRetrieveInteractiveWindows();
    }

    // 节点树查询只能按窗口做，非默认屏要先打开交互窗口检索再从窗口列表取根节点
    private void enableRetrieveInteractiveWindows() {
        try {
            AccessibilityServiceInfo info = (AccessibilityServiceInfo) UiAutomation.class
                    .getMethod("getServiceInfo").invoke(mUiAutomation);
            info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            UiAutomation.class.getMethod("setServiceInfo", AccessibilityServiceInfo.class)
                    .invoke(mUiAutomation, info);
        } catch (Exception e) {
            throw new IllegalStateException("enable interactive windows failed", e);
        }
    }

    // 一个 display 上可能并排多个窗口（车机主屏分 driver/center/copilot 三区），按图层从下到上返回所有可见窗口的根节点
    private List<AccessibilityNodeInfo> getRoots(int displayId) {
        List<AccessibilityNodeInfo> roots = new ArrayList<>();
        try {
            Object all = UiAutomation.class.getMethod("getWindowsOnAllDisplays").invoke(mUiAutomation);
            @SuppressWarnings("unchecked")
            SparseArray<List<AccessibilityWindowInfo>> windows =
                    (SparseArray<List<AccessibilityWindowInfo>>) all;
            List<AccessibilityWindowInfo> list = windows == null ? null : windows.get(displayId);
            if (list != null) {
                List<AccessibilityWindowInfo> sorted = new ArrayList<>(list);
                sorted.sort(Comparator.comparingInt(AccessibilityWindowInfo::getLayer));
                List<WindowRoot> entries = new ArrayList<>();
                for (AccessibilityWindowInfo window : sorted) {
                    AccessibilityNodeInfo root = window.getRoot();
                    if (root == null) {
                        continue;
                    }
                    Rect bounds = new Rect();
                    root.getBoundsInScreen(bounds);
                    if (bounds.width() <= 1 || bounds.height() <= 1) {
                        continue;
                    }
                    entries.add(new WindowRoot(window, root, bounds));
                }
                // 被上层同 bounds 窗口遮住的非活动窗口（如被全屏桌面/应用盖住的桌面）跳过
                boolean[] keep = new boolean[entries.size()];
                for (int i = entries.size() - 1; i >= 0; i--) {
                    WindowRoot entry = entries.get(i);
                    boolean covered = false;
                    for (int j = i + 1; j < entries.size(); j++) {
                        if (keep[j] && entries.get(j).bounds.equals(entry.bounds)) {
                            covered = true;
                            break;
                        }
                    }
                    if (covered && !entry.window.isActive() && !entry.window.isFocused()) {
                        continue;
                    }
                    keep[i] = true;
                    roots.add(0, entry.root);
                }
            }
            if (roots.isEmpty() && displayId == 0) {
                AccessibilityNodeInfo root = mUiAutomation.getRootInActiveWindow();
                if (root != null) {
                    roots.add(root);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("getWindowsOnAllDisplays failed", e);
        }
        return roots;
    }

    private static final class WindowRoot {
        final AccessibilityWindowInfo window;
        final AccessibilityNodeInfo root;
        final Rect bounds;

        WindowRoot(AccessibilityWindowInfo window, AccessibilityNodeInfo root, Rect bounds) {
            this.window = window;
            this.root = root;
            this.bounds = bounds;
        }
    }

    public void disconnect() {
        if (!mHandlerThread.isAlive()) {
            throw new IllegalStateException("Already disconnected!");
        }
        mUiAutomation.disconnect();
        mHandlerThread.quit();
    }

    public UiAutomation getUiAutomation() {
        return mUiAutomation;
    }
}
