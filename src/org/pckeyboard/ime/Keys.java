// PC Keyboard. GPL v3, see LICENSE.
package org.pckeyboard.ime;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;

/** From the key codes of Windows, which the page sends, to Android's. */
final class Keys {
    static final int SHIFT = 1, CTRL = 2, ALT = 4, WIN = 8;

    // The keys of a US keyboard that write a mark: code, key of Android, plain, with Shift.
    private static final int[] MARKS = {186, 187, 188, 189, 190, 191, 192, 219, 220, 221, 222};
    private static final int[] MARK_KEYS = {KeyEvent.KEYCODE_SEMICOLON, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_COMMA,
        KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_PERIOD, KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_GRAVE,
        KeyEvent.KEYCODE_LEFT_BRACKET, KeyEvent.KEYCODE_BACKSLASH, KeyEvent.KEYCODE_RIGHT_BRACKET, KeyEvent.KEYCODE_APOSTROPHE};
    private static final String PLAIN = ";=,-./`[\\]'", SHIFTED = ":+<_>?~{|}\"", DIGITS = ")!@#$%^&*(";

    private static final int[][] MODIFIERS = {
        {CTRL, KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON},
        {ALT, KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON},
        {SHIFT, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON},
        {WIN, KeyEvent.KEYCODE_META_LEFT, KeyEvent.META_META_ON | KeyEvent.META_META_LEFT_ON}};

    private Keys() { }

    /** What the key writes, or 0. */
    static char character(int vk, boolean shift) {
        if (vk >= 'A' && vk <= 'Z') return (char) (shift ? vk : vk + 32);
        if (vk >= '0' && vk <= '9') return shift ? DIGITS.charAt(vk - '0') : (char) vk;
        if (vk == 32) return ' ';
        for (int i = 0; i < MARKS.length; i++) if (MARKS[i] == vk) return (shift ? SHIFTED : PLAIN).charAt(i);
        return 0;
    }

    static int android(int vk) {
        if (vk >= 'A' && vk <= 'Z') return KeyEvent.KEYCODE_A + vk - 'A';
        if (vk >= '0' && vk <= '9') return KeyEvent.KEYCODE_0 + vk - '0';
        if (vk >= 0x70 && vk <= 0x7B) return KeyEvent.KEYCODE_F1 + vk - 0x70;
        for (int i = 0; i < MARKS.length; i++) if (MARKS[i] == vk) return MARK_KEYS[i];
        switch (vk) {
            case 8: return KeyEvent.KEYCODE_DEL;
            case 9: return KeyEvent.KEYCODE_TAB;
            case 13: return KeyEvent.KEYCODE_ENTER;
            case 27: return KeyEvent.KEYCODE_ESCAPE;
            case 32: return KeyEvent.KEYCODE_SPACE;
            case 33: return KeyEvent.KEYCODE_PAGE_UP;
            case 34: return KeyEvent.KEYCODE_PAGE_DOWN;
            case 35: return KeyEvent.KEYCODE_MOVE_END;
            case 36: return KeyEvent.KEYCODE_MOVE_HOME;
            case 37: return KeyEvent.KEYCODE_DPAD_LEFT;
            case 38: return KeyEvent.KEYCODE_DPAD_UP;
            case 39: return KeyEvent.KEYCODE_DPAD_RIGHT;
            case 40: return KeyEvent.KEYCODE_DPAD_DOWN;
            case 45: return KeyEvent.KEYCODE_INSERT;
            case 46: return KeyEvent.KEYCODE_FORWARD_DEL;
            case 91: return KeyEvent.KEYCODE_META_LEFT;
            default: return KeyEvent.KEYCODE_UNKNOWN;
        }
    }

    /** Presses and releases a key with its modifiers, each as a key of its own, like a real keyboard. */
    static void stroke(InputConnection to, int code, int mask) {
        long now = SystemClock.uptimeMillis();
        int meta = 0;
        for (int[] m : MODIFIERS) if ((mask & m[0]) != 0) send(to, now, KeyEvent.ACTION_DOWN, m[1], meta |= m[2]);
        send(to, now, KeyEvent.ACTION_DOWN, code, meta);
        send(to, now, KeyEvent.ACTION_UP, code, meta);
        for (int i = MODIFIERS.length - 1; i >= 0; i--) {
            int[] m = MODIFIERS[i];
            if ((mask & m[0]) != 0) send(to, now, KeyEvent.ACTION_UP, m[1], meta &= ~m[2]);
        }
    }

    private static void send(InputConnection to, long down, int action, int code, int meta) {
        to.sendKeyEvent(new KeyEvent(down, SystemClock.uptimeMillis(), action, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
            KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE, InputDevice.SOURCE_KEYBOARD));
    }
}
