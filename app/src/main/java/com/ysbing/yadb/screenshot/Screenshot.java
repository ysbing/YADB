package com.ysbing.yadb.screenshot;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.IDisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.IBinder;
import android.view.Display;
import android.view.DisplayInfo;
import android.view.Surface;
import android.view.SurfaceControl;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.TimeoutException;
import java.util.logging.Logger;

public class Screenshot {
    private static final File SCREENSHOT_DEFAULT_FILE = new File("/data/local/tmp", "yadb_screenshot.jpg");
    private static final int JPEG_QUALITY = 90;
    private static final String LIB_NAME = "libyadb_jpeg.so";
    private static final Object CAPTURE_LOCK = new Object();
    private static final Logger LOGGER = Logger.getLogger(Screenshot.class.getName());

    static {
        System.load(extractLib());
    }

    private static native byte[] compressJpeg(ByteBuffer rgba, int width, int height, int rowStride,
                                              int rotation, int quality);

    // yadb 是单个 zip，native 库打包在 zip 的 lib/<abi>/ 下，运行前释放到 /data/local/tmp 再加载
    private static String extractLib() {
        String abi = Build.SUPPORTED_ABIS[0];
        File so = new File("/data/local/tmp", "libyadb_jpeg_" + abi + ".so");
        try (InputStream in = Screenshot.class.getResourceAsStream("/lib/" + abi + "/" + LIB_NAME)) {
            if (in == null) {
                throw new IllegalStateException("native library not found: " + abi);
            }
            File tmp = new File(so.getParentFile(), so.getName() + "." + android.os.Process.myPid());
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
            if (!tmp.renameTo(so)) {
                so.delete();
                if (!tmp.renameTo(so)) {
                    throw new IOException("rename failed: " + so);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("extract native library failed", e);
        }
        return so.getAbsolutePath();
    }

    public static void run(String path, int displayId) throws Exception {
        byte[] jpeg = capture(displayId, JPEG_QUALITY);
        if (jpeg == null) {
            return;
        }
        File file;
        if (path == null) {
            file = SCREENSHOT_DEFAULT_FILE;
        } else {
            file = new File(path);
        }
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(jpeg);
        }
        LOGGER.info("screenshot success:" + file.getAbsolutePath());
    }

    /** 抓取指定屏的 JPEG 字节，display 不存在时返回 null */
    public static byte[] capture(int displayId, int quality) throws Exception {
        synchronized (CAPTURE_LOCK) {
            DisplayInfo displayInfo = getDisplayInfo(displayId);
            if (displayInfo == null) {
                return null;
            }
            Rect rect = new Rect(0, 0, displayInfo.logicalWidth, displayInfo.logicalHeight);
            int imageWidth, imageHeight;
            int rotation = displayInfo.rotation;
            //横屏
            if (rotation == 1 || rotation == 3) {
                imageWidth = displayInfo.logicalHeight;
                imageHeight = displayInfo.logicalWidth;
            } else {
                imageWidth = displayInfo.logicalWidth;
                imageHeight = displayInfo.logicalHeight;
            }
            ImageReader imageReader = ImageReader.newInstance(imageWidth, imageHeight, PixelFormat.RGBA_8888, 1);
            Surface surface = imageReader.getSurface();
            IBinder display = null;
            VirtualDisplay virtualDisplay = null;
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                boolean secure = Build.VERSION.SDK_INT < Build.VERSION_CODES.R
                        || (Build.VERSION.SDK_INT == Build.VERSION_CODES.R && !"S".equals(Build.VERSION.CODENAME));
                display = SurfaceControl.createDisplay("yadb", secure);
                SurfaceControl.openTransaction();
                try {
                    SurfaceControl.setDisplaySurface(display, surface);
                    SurfaceControl.setDisplayProjection(display, displayInfo.rotation, rect, rect);
                    SurfaceControl.setDisplayLayerStack(display, displayInfo.layerStack);
                } finally {
                    SurfaceControl.closeTransaction();
                }
            } else {
                virtualDisplay = DisplayManager.createVirtualDisplay("yadb", imageWidth, imageHeight, displayId, surface);
            }
            Image image;
            long startTime = System.currentTimeMillis();
            long timeout = 5000;
            do {
                if (System.currentTimeMillis() - startTime >= timeout) {
                    throw new TimeoutException();
                }
                image = imageReader.acquireLatestImage();
            } while (image == null);
            Image.Plane[] planes = image.getPlanes();
            ByteBuffer buffer = planes[0].getBuffer();
            int width = image.getWidth();
            int height = image.getHeight();
            int rowStride = planes[0].getRowStride();
            LOGGER.fine("image:" + image + ",width:" + width + ",height:" + height + ",rotation:" + rotation);
            byte[] jpeg = compressJpeg(buffer, width, height, rowStride, rotation, quality);
            image.close();
            if (display != null) {
                SurfaceControl.destroyDisplay(display);
            }
            if (virtualDisplay != null) {
                virtualDisplay.release();
            }
            surface.release();
            if (jpeg == null) {
                throw new IOException("libjpeg-turbo encode failed");
            }
            return jpeg;
        }
    }

    public static DisplayInfo getDisplayInfo(int displayId) {
        IDisplayManager clipboard = IDisplayManager.Stub.asInterface(android.os.ServiceManager.getService(Context.DISPLAY_SERVICE));
        if (clipboard == null) {
            return null;
        }
        return clipboard.getDisplayInfo(displayId);
    }
}
