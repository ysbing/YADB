package com.ysbing.yadb.input;

import android.content.Context;
import android.content.IClipboard;
import android.hardware.input.IInputManager;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.util.logging.Logger;

public class Keyboard {
    private static final String FLAG_ENTER = "\\n";
    private static final Logger LOGGER = Logger.getLogger(Keyboard.class.getName());
    private static final int META_CTRL = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
    private static final IClipboard clipboard = IClipboard.
            Stub.asInterface(ServiceManager.getService(Context.CLIPBOARD_SERVICE));

    public static void clear(int displayId) {
        selectAll(displayId);
        deleteSelection(displayId);
    }

    public static void text(String text, int displayId) {
        text = text.replace(FLAG_ENTER, "\n");
        if (setClipboardText(text)) {
            pasteClipboard(displayId);
            LOGGER.info("Copy text:true");
        }
    }

    private static void selectAll(int displayId) {
        injectKeyCombo(KeyEvent.KEYCODE_A, displayId);
    }

    private static void deleteSelection(int displayId) {
        injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL, 0, displayId);
        injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL, 0, displayId);
    }

    private static void pasteClipboard(int displayId) {
        injectKeyCombo(KeyEvent.KEYCODE_V, displayId);
    }

    private static void injectKeyCombo(int keyCode, int displayId) {
        injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, META_CTRL, displayId);
        injectKeyEvent(KeyEvent.ACTION_DOWN, keyCode, META_CTRL, displayId);
        injectKeyEvent(KeyEvent.ACTION_UP, keyCode, META_CTRL, displayId);
        injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CTRL_LEFT, 0, displayId);
    }

    private static void injectKeyEvent(int action, int keyCode, int metaState, int displayId) {
        long now = SystemClock.uptimeMillis();
        KeyEvent event = new KeyEvent(now, now, action, keyCode, 0, metaState, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD);
        injectEvent(event, displayId);
    }

    public static void injectEvent(InputEvent inputEvent, int displayId) {
        if (displayId != 0) {
            try {
                inputEvent.getClass().getMethod("setDisplayId", int.class).invoke(inputEvent, displayId);
            } catch (Exception e) {
                throw new IllegalStateException("set displayId failed", e);
            }
        }
        injectEvent(inputEvent);
    }

    public static void injectEvent(InputEvent inputEvent) {
        IInputManager inputManager = IInputManager.Stub.asInterface(android.os.ServiceManager.getService(Context.INPUT_SERVICE));
        if (inputManager == null) {
            return;
        }
        inputManager.injectInputEvent(inputEvent, 0);
    }

    private static boolean setClipboardText(String text) {
        if (clipboard == null) return false;
        ClipboardManager manager = new ClipboardManager(clipboard);
        String current = getClipboardText();
        if (text.equals(current)) {
            return true;
        }
        return manager.setText(text);
    }

    private static String getClipboardText() {
        if (clipboard == null) return null;
        ClipboardManager manager = new ClipboardManager(clipboard);
        CharSequence text = manager.getText();
        return text != null ? text.toString() : null;
    }

    public static String readClipboardText() {
        return getClipboardText();
    }

    public static void readClipboard() {
        System.out.println(getClipboardText());
    }

    public static void writeClipboard(String text) {
        setClipboardText(text);
    }
}
