package com.ysbing.yadb.input;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;

public class ThreeFingerSwipe {
    private static final float FINGER_GAP = 120f;

    public static void run(float x1, float y1, float x2, float y2, long duration, int displayId) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        // 手指沿滑动方向的垂直方向排开，横滑竖滑都适用
        float nx = len == 0 ? 0 : -dy / len;
        float ny = len == 0 ? 1 : dx / len;

        long downTime = SystemClock.uptimeMillis();
        long eventTime = downTime;

        injectEvent(MotionEvent.ACTION_DOWN, downTime, eventTime,
                x1, y1, 0, 0, 0, 0, 1, displayId);

        eventTime += 10;
        injectEvent(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                downTime, eventTime, x1, y1, x1 - nx * FINGER_GAP, y1 - ny * FINGER_GAP,
                0, 0, 2, displayId);

        eventTime += 10;
        injectEvent(MotionEvent.ACTION_POINTER_DOWN | (2 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                downTime, eventTime, x1, y1, x1 - nx * FINGER_GAP, y1 - ny * FINGER_GAP,
                x1 + nx * FINGER_GAP, y1 + ny * FINGER_GAP, 3, displayId);

        int steps = (int) (duration / 10);
        if (steps <= 0) steps = 1;
        for (int i = 1; i <= steps; i++) {
            float alpha = (float) i / steps;
            float cx = x1 + dx * alpha;
            float cy = y1 + dy * alpha;
            try {
                Thread.sleep(duration / steps);
            } catch (InterruptedException e) {
            }
            eventTime = SystemClock.uptimeMillis();
            injectEvent(MotionEvent.ACTION_MOVE, downTime, eventTime,
                    cx, cy, cx - nx * FINGER_GAP, cy - ny * FINGER_GAP,
                    cx + nx * FINGER_GAP, cy + ny * FINGER_GAP, 3, displayId);
        }

        eventTime = SystemClock.uptimeMillis();
        injectEvent(MotionEvent.ACTION_POINTER_UP | (2 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                downTime, eventTime, x2, y2, x2 - nx * FINGER_GAP, y2 - ny * FINGER_GAP,
                x2 + nx * FINGER_GAP, y2 + ny * FINGER_GAP, 3, displayId);

        eventTime += 10;
        injectEvent(MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                downTime, eventTime, x2, y2, x2 - nx * FINGER_GAP, y2 - ny * FINGER_GAP,
                0, 0, 2, displayId);

        eventTime += 10;
        injectEvent(MotionEvent.ACTION_UP, downTime, eventTime,
                x2, y2, 0, 0, 0, 0, 1, displayId);
    }

    private static void injectEvent(int action, long downTime, long eventTime,
                                    float x0, float y0, float x1, float y1, float x2, float y2,
                                    int pointerCount, int displayId) {
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[pointerCount];
        float[] xs = {x0, x1, x2};
        float[] ys = {y0, y1, y2};
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[pointerCount];
        for (int i = 0; i < pointerCount; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = i;
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = xs[i];
            coords[i].y = ys[i];
            coords[i].pressure = 1;
            coords[i].size = 1;
        }
        MotionEvent event = MotionEvent.obtain(
                downTime, eventTime, action,
                pointerCount, properties, coords,
                0, 0, 1.0f, 1.0f, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0);
        Keyboard.injectEvent(event, displayId);
        event.recycle();
    }
}
