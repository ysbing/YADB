package com.ysbing.yadb.layout;

import android.content.Context;
import android.hardware.display.IDisplayManager;
import android.view.DisplayInfo;

import java.io.File;

public class Layout {
    private static final File LAYOUT_DEFAULT_FILE = new File("/data/local/tmp", "yadb_layout_dump.xml");

    public static void run(String path, int displayId) throws Exception {
        if (path == null) {
            write(LAYOUT_DEFAULT_FILE, displayId);
        } else {
            write(new File(path), displayId);
        }
    }

    /** 返回指定屏当前窗口的 XML 层级，display 不存在时返回 null */
    public static String dump(int displayId) throws Exception {
        DisplayInfo displayInfo = getDisplayInfo(displayId);
        if (displayInfo == null) {
            return null;
        }
        return LayoutShell.dump(displayInfo, displayId);
    }

    private static void write(File file, int displayId) throws Exception {
        DisplayInfo displayInfo = getDisplayInfo(displayId);
        if (displayInfo == null) {
            return;
        }
        LayoutShell.get(file, displayInfo, displayId);
    }

    private static DisplayInfo getDisplayInfo(int displayId) {
        IDisplayManager clipboard = IDisplayManager.Stub.asInterface(android.os.ServiceManager.getService(Context.DISPLAY_SERVICE));
        if (clipboard == null) {
            return null;
        }
        return clipboard.getDisplayInfo(displayId);
    }
}
